"""Exercise production release selection, pagination and download opt-out in Java."""
import subprocess
import os
import shutil
import textwrap
import tempfile
import unittest
from pathlib import Path

from test_glass_blur import ROOT, method


class BetaUpdatesTest(unittest.TestCase):
    def test_workflow_beta_marker_and_notification_gate(self):
        workflow = (ROOT.parents[3] / ".github/workflows/build.yml").read_text(encoding="utf-8")
        section = workflow.split("      - name: Release channel parameters\n", 1)[1]
        script = textwrap.dedent(section.split("        run: |\n", 1)[1].split("\n      - name:", 1)[0])
        bash = "C:/Program Files/Git/bin/bash.exe" if os.name == "nt" else shutil.which("bash")
        for ref, message, beta, prefix, prerelease in (
            ("main", "Add updater\n\nbeta", "true", "beta-", "true"),
            ("main", "[BETA] test", "true", "beta-", "true"),
            ("main", "Stable update", "false", "", "false"),
            ("main", "Fix betamax", "false", "", "false"),
            ("ayu-features", "beta", "false", "posral-", "true"),
        ):
            with self.subTest(ref=ref, message=message), tempfile.TemporaryDirectory() as directory:
                output = Path(directory) / "outputs"
                env = dict(os.environ, GITHUB_REF="refs/heads/" + ref,
                           GITHUB_OUTPUT=output.as_posix(), TEST_MESSAGE=message)
                result = subprocess.run([bash, "--noprofile", "--norc", "-c",
                    'git() { printf "%s" "$TEST_MESSAGE"; };\n' + script], env=env, capture_output=True, text=True)
                self.assertEqual(result.returncode, 0, result.stderr)
                values = dict(line.split("=", 1) for line in output.read_text().splitlines())
                self.assertEqual((values["is_beta"], values["tag_prefix"], values["prerelease"]),
                                 (beta, prefix, prerelease))
        self.assertIn("needs.release.outputs.is_beta != 'true'", workflow.split("\n  telegram:\n", 1)[1])
        self.assertIn("prerelease: ${{ steps.channel.outputs.prerelease }}", workflow)
        self.assertIn("make_latest: ${{ steps.channel.outputs.prerelease == 'true' && 'false' || 'true' }}", workflow)

    def test_release_selection_and_download_guard(self):
        source = (ROOT / "zxc/iconic/xenon/helpers/remote/GitHubUpdateHelper.java").read_text()
        signatures = (
            "private static boolean isMainReleaseAllowed(",
            "private static long releaseDateMillis(",
            "private static GitHubRelease selectLatestRelease(",
            "private static GitHubRelease fetchLatestMatchingRelease(",
            "private static GitHubRelease fetchLatestMainRelease(",
            "private static long parseBodyBuildDateMillis(",
            "private static long parseDateMillis(",
            "private static boolean isNewerRelease(",
            "public static String getReleaseCommit(",
        )
        methods = "\n".join(method(source, signature) for signature in signatures)
        app = (ROOT.parents[3] / "TMessagesProj_App/src/main/java/org/telegram/messenger/ApplicationLoaderImpl.java").read_text()
        methods += "\n" + method(app, "private static boolean isDisabledBeta(").replace("GitHubUpdateHelper.", "")
        harness = r'''
import java.util.*;
public class BetaUpdatesHarness {
    static final String BETA_TAG_PREFIX = "beta-", POSRAL_TAG_PREFIX = "posral-";
    static class TextUtils { static boolean isEmpty(String s) { return s == null || s.isEmpty(); } }
    static class NekoConfig { static boolean installBetaVersions; }
    static class BuildConfig {
        static String GIT_COMMIT_SHORT = "current", GIT_COMMIT_DATE = "2026-11-20T12:00:00Z";
    }
    static class GitHubRelease {
        String tagName, body, publishedAt;
        boolean draft, prerelease;
        boolean hasApk = true;
    }
    static List<GitHubRelease[]> pages = new ArrayList<>();
    static int requests, stableRequests;
    static GitHubRelease stable;
    static GitHubRelease[] fetchReleasesPage(int page) {
        requests++;
        return page <= pages.size() ? pages.get(page - 1) : new GitHubRelease[0];
    }
    static GitHubRelease fetchLatestRelease() { stableRequests++; return stable; }
    static String findApkDownloadUrl(GitHubRelease r) { return r.hasApk ? "apk" : null; }
    METHODS
    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    static GitHubRelease release(String tag, boolean pre, int day) {
        GitHubRelease r = new GitHubRelease();
        r.tagName = tag; r.prerelease = pre;
        r.body = "- **Build Date:** 2026-11-" + day + "T12:00:00Z";
        r.publishedAt = "2026-11-30T12:00:00Z";
        return r;
    }
    public static void main(String[] args) throws Exception {
        stable = release("stable", false, 21);
        GitHubRelease beta = release("beta-abcdef0", true, 22);
        GitHubRelease posral = release("posral-1234567", true, 29);
        GitHubRelease unrelated = release("v-preview", true, 29);
        GitHubRelease draft = release("beta-draft", true, 29); draft.draft = true;
        check(!isMainReleaseAllowed(null, true));
        check(isMainReleaseAllowed(stable, false));
        check(!isMainReleaseAllowed(beta, false));
        check(isMainReleaseAllowed(beta, true));
        check(!isMainReleaseAllowed(posral, true));
        check(!isMainReleaseAllowed(unrelated, true));
        check(!isMainReleaseAllowed(draft, true));
        check(fetchLatestMainRelease(false) == stable && requests == 0 && stableRequests == 1);
        pages.add(new GitHubRelease[]{stable, beta, posral, unrelated, draft});
        check(fetchLatestMainRelease(true) == beta);
        stable.body = "Build Date: 2026-11-23T12:00:00Z";
        check(fetchLatestMainRelease(true) == stable);
        stable.body = beta.body;
        check(fetchLatestMainRelease(true) == stable); // Stable wins equal build dates.
        GitHubRelease[] firstPage = new GitHubRelease[100]; Arrays.fill(firstPage, posral);
        pages.clear(); pages.add(firstPage); pages.add(new GitHubRelease[]{stable, beta});
        requests = 0;
        check(fetchLatestMainRelease(true) == stable && requests == 2);
        check(fetchLatestMatchingRelease(POSRAL_TAG_PREFIX) == posral);
        check(isNewerRelease(beta));
        beta.body = "Build Date: 2026-11-19T12:00:00Z";
        check(!isNewerRelease(beta));
        beta.tagName = "beta-current";
        check(!isNewerRelease(beta));
        NekoConfig.installBetaVersions = false;
        check(isDisabledBeta(beta));
        check(isDisabledBeta(unrelated));
        check(!isDisabledBeta(stable));
        check(!isDisabledBeta(posral)); // Existing explicitly selected ayu stream stays separate.
        NekoConfig.installBetaVersions = true;
        check(!isDisabledBeta(beta));
        NekoConfig.installBetaVersions = false; // Opt out after selection.
        check(isDisabledBeta(beta));
    }
}
'''.replace("METHODS", methods)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "BetaUpdatesHarness.java"
            path.write_text(harness)
            compiled = subprocess.run(["javac", str(path)], capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run(["java", "-cp", directory, "BetaUpdatesHarness"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)


if __name__ == "__main__":
    unittest.main()
