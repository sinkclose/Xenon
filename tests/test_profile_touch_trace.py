import unittest

from test_glass_blur import ROOT
from test_glass_chat_refresh import run_java


class ProfileTraceTest(unittest.TestCase):
    def test_trace_is_opt_in_bounded_and_expires(self):
        source = (ROOT / "org/telegram/ui/Components/ProfileTouchTrace.java").read_text(encoding="utf-8")
        source = source[source.index("import java.util.ArrayDeque;"):]
        run_java(self, "ProfileTouchTrace", source.replace("public final class ProfileTouchTrace {", """
class SystemClock {
    static long now = 100;
    static long uptimeMillis() { return now; }
    static long elapsedRealtime() { return now; }
}
class MotionEvent {
    static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;
    int action;
    long down;
    int getActionMasked() { return action; }
    long getDownTime() { return down; }
    long getEventTime() { return down + action; }
}
public final class ProfileTouchTrace {
    public static void main(String[] args) {
        MotionEvent e = new MotionEvent();
        begin(e);
        if (!report().isEmpty() || active()) throw new AssertionError();
        start();
        for (int i = 0; i < 20; i++) {
            e.action = 0;
            e.down = SystemClock.now - 5;
            begin(e);
            stage(e, "nav");
            begin(e);
            stage(e, "profile");
            stage(e, "tabs");
            if (i < 4) mark("discarded");
            layout();
            e.action = 3;
            stage(e, "tabs");
            e.action = 1;
            stage(e, "profile");
            SystemClock.now += 50;
        }
        String text = report();
        if (text.lines().count() != 16 || text.contains("discarded")) throw new AssertionError(text);
        if (!text.contains("lag=5 nav+ profile+ tabs+ tabs! profile- lagUp=4 duration=1 layouts=1"))
            throw new AssertionError(text);
        SystemClock.now = 300100;
        mark("expired");
        if (active() || !text.equals(report())) throw new AssertionError();
        start();
        if (!report().isEmpty()) throw new AssertionError();
        clear();
        if (active()) throw new AssertionError();
    }
"""))
