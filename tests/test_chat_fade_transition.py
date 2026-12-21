"""Exercise first-frame fade preparation across navigation and effect modes."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatFadeTransitionTest(unittest.TestCase):
    def test_first_frame_in_all_fade_modes_and_directions(self):
        source = (ROOT / "org/telegram/ui/ChatActivity.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "private void requestChatFadePreparation()", "private void prepareChatFadeForDraw()",
            "private boolean shouldUseChatFadeBlur()", "private boolean shouldUseProgressiveChatFade()",
            "private void syncFadeBlurEnabledState()"))
        # Both directions enter the same preparation path before any child draw.
        self.assertIn("requestChatFadePreparation();", method(source, "public void onTransitionAnimationStart("))
        resume = source[source.rindex("public void onResume()"):]
        self.assertIn("requestChatFadePreparation();", method(resume, "public void onResume()"))
        fragment = source[source.index("public class ChatActivityFragmentView"):]
        dispatch = method(fragment, "protected void dispatchDraw(Canvas canvas)")
        self.assertLess(dispatch.index("prepareChatFadeForDraw();"), dispatch.index("super.dispatchDraw(canvas)"))
        run_java(self, "FadeTransitionHarness", r'''
public class FadeTransitionHarness {
    static void check(boolean ok) { if(!ok) throw new AssertionError("Fade missing on transition frame"); }
    static class Build {
        static class VERSION { static int SDK_INT=33; }
        static class VERSION_CODES { static int TIRAMISU=33; }
    }
    static class NekoConfig {
        static boolean blur,progressive;
        static boolean blurredFadeViewEnabled() { return blur; }
        static boolean progressiveFadeBlurEnabled() { return progressive; }
    }
    static class View {
        int width=360,height=800,invalidations;
        int getWidth() { return width; } int getHeight() { return height; }
        void invalidate() { invalidations++; }
    }
    static class Chat {
        View contentView=new View(),chatActivityFadeView=new View(),actionBar=new View(),chatInputViewsContainer=new View();
        Object fadeBlurFactory=new Object();
        boolean chatFadePreparationPending,fadeBlurStockApplied=true,progressiveChatFadeApplied;
        boolean isInsideContainer,compact,paused,fadeWallpaperDirty;
        int glassSourceCaptureDepth,captures,top,bottom,visibility,clips,setups,starts,stops;
        long lastFadeBlurUpdateTime=999999;
        int fadeBlurSnapshotWidth,fadeBlurSnapshotHeight;
        boolean isCompactMode() { return compact; } boolean isPaused() { return paused; }
        void checkUi_topFade() { top++; } void checkUi_BlurHeight() { bottom++; }
        void checkUi_fadeViewVisible() { visibility++; }
        void invalidateClipRectForBackgroundAndChatList() { clips++; }
        void setupChatFade() { setups++; }
        void startFadeBlurContinuousUpdates() { starts++; }
        void stopFadeBlurContinuousUpdates() { stops++; }
        void invalidateFadeBlur() {} // Deferred work must not be required for the first frame.
        void invalidateFadeBlurImpl() {
            check(top>0 && bottom>0 && visibility>0 && clips>0 && fadeWallpaperDirty);
            captures++;
        }
        METHODS
    }
    public static void main(String[] args) {
        for(boolean blur:new boolean[]{false,true}) for(boolean progressive:new boolean[]{false,true})
        for(boolean compact:new boolean[]{false,true}) for(boolean inside:new boolean[]{false,true})
        for(boolean paused:new boolean[]{false,true}) for(int api:new int[]{30,31,33,36}) {
            Build.VERSION.SDK_INT=api;NekoConfig.blur=blur;NekoConfig.progressive=progressive;
            Chat c=new Chat(); c.compact=compact;c.isInsideContainer=inside;c.paused=paused;
            if(api<31) c.fadeBlurFactory=null;
            boolean blurred=blur && !compact && !inside && api>=31;
            for(int navigation=0;navigation<3;navigation++) {
                c.requestChatFadePreparation();
                check(c.lastFadeBlurUpdateTime==0);
                c.contentView.width=0;c.prepareChatFadeForDraw();
                check(c.chatFadePreparationPending);
                c.contentView.width=360;c.glassSourceCaptureDepth=1;c.prepareChatFadeForDraw();
                check(c.chatFadePreparationPending);
                c.glassSourceCaptureDepth=0;c.prepareChatFadeForDraw();
                check(!c.chatFadePreparationPending);
                check(c.top>=navigation+1 && c.bottom>=navigation+1 && c.visibility==navigation+1 && c.clips==navigation+1);
                check(c.captures==(blurred?navigation+1:0));
                check(c.fadeBlurStockApplied!=blurred);
                check(c.progressiveChatFadeApplied==(blurred && progressive && api>=33));
                int captures=c.captures;c.prepareChatFadeForDraw();check(c.captures==captures);
            }
        }
    }
}
'''.replace("METHODS", methods))

    def test_fade_callbacks_reach_view_after_replacement(self):
        source = (ROOT / "org/telegram/ui/Components/chat/layouts/ChatActivityFadeView.java").read_text()
        setup = method(source, "public void setup(BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundDrawableViewFactory dimFactory, BlurredBackgroundColorProvider colorProvider)")
        setup += method(source, "public void setup(BlurredBackgroundDrawableViewFactory factory, BlurredBackgroundDrawableViewFactory dimFactory,\n")
        verify = method(source, "protected boolean verifyDrawable(").replace("@NonNull ", "")
        run_java(self, "FadeCallbacksHarness", r'''
public class FadeCallbacksHarness {
    static void check(boolean ok) { if(!ok) throw new AssertionError("Fade invalidation lost"); }
    interface Callback { void invalidateDrawable(Drawable d); }
    static class Drawable {
        Callback callback;
        void setCallback(Callback c) { callback=c; }
        void invalidateSelf() { if(callback!=null) callback.invalidateDrawable(this); }
    }
    static class View implements Callback {
        int invalidations;
        void invalidate() { invalidations++; }
        protected boolean verifyDrawable(Drawable d) { return false; }
        public void invalidateDrawable(Drawable d) { if(verifyDrawable(d)) invalidate(); }
    }
    static class BlurredBackgroundDrawableViewFactory {}
    static class BlurredBackgroundColorProvider {}
    static class Fade extends View {
        Drawable fadeDrawableTop,fadeDrawableBottom;
        Drawable createEdgeDrawable(Object a,Object b,Object c,boolean top) { return new Drawable(); }
        void checkBounds() {}
        SETUP
        VERIFY
    }
    public static void main(String[] args) {
        Fade f=new Fade();f.setup(null,null,null);
        int count=f.invalidations;
        f.fadeDrawableTop.invalidateSelf();f.fadeDrawableBottom.invalidateSelf();check(f.invalidations==count+2);
        Drawable old=f.fadeDrawableTop;
        f.setup(null,null,null);count=f.invalidations;
        old.invalidateSelf();check(f.invalidations==count);
        f.fadeDrawableTop.invalidateSelf();check(f.invalidations==count+1);
    }
}
'''.replace("SETUP", setup).replace("VERIFY", verify))


if __name__ == "__main__":
    unittest.main()
