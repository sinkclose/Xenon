import unittest

from test_glass_blur import ROOT
from test_glass_chat_refresh import run_java


class ProfileReleaseTest(unittest.TestCase):
    def test_native_and_missing_releases(self):
        source = (ROOT / "org/telegram/ui/Components/ProfileMediaTouch.java").read_text(encoding="utf-8")
        run_java(self, "ProfileRelease", source[source.index("public final class"):].replace(
            "public final class ProfileMediaTouch", "final class ProfileMediaTouch") + """
class ProfileTouchTrace { static void mark(String state) {} }
class ViewConfiguration { static int getLongPressTimeout() { return 500; } }
class MotionEvent {
    static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;
    int action, pointers = 1;
    long down = 10, time = 10;
    float x = 20, y = 12, rawX = 220, rawY = 312;
    boolean recycled;
    int getActionMasked() { return action; }
    int getPointerCount() { return pointers; }
    long getDownTime() { return down; }
    long getEventTime() { return time; }
    float getX() { return x; }
    float getY() { return y; }
    float getRawX() { return rawX; }
    float getRawY() { return rawY; }
    void setLocation(float x, float y) { this.x = x; this.y = y; }
    static MotionEvent obtain(MotionEvent e) {
        MotionEvent copy = new MotionEvent();
        copy.action = e.action;
        copy.time = e.time;
        return copy;
    }
    void recycle() { recycled = true; }
}
class View {
    int top = 300, scroll, calls;
    boolean visible = true, enabled = true, attached = true;
    MotionEvent sent;
    void getLocationOnScreen(int[] xy) { xy[0] = 200; xy[1] = top; }
    int getWidth() { return 180; }
    int getHeight() { return 48; }
    int getScrollX() { return scroll; }
    int getScrollY() { return 0; }
    boolean isEnabled() { return enabled; }
    boolean isShown() { return visible; }
    boolean isAttachedToWindow() { return attached; }
    float getAlpha() { return 1f; }
    boolean dispatchTouchEvent(MotionEvent e) { calls++; sent = e; return true; }
}
public class ProfileRelease {
    public static void main(String[] args) {
        ProfileMediaTouch touch = new ProfileMediaTouch(8);
        View tab = new View();
        // The 14 tab touches in the API 33 trace, including four normal completions.
        int[] durations = {95,74,99,78,65,53,61,74,66,82,91,78,90,90};
        for (int i = 0; i < durations.length; i++) {
            MotionEvent e = new MotionEvent();
            touch.observeRoot(e);
            touch.observeReceiver(tab, e, true);
            e.action = 1;
            e.time += durations[i];
            e.rawX += 2;
            e.setLocation(222, 312);
            touch.observeRoot(e);
            boolean normal = i >= 5 && i <= 8;
            if (normal) touch.observeReceiver(tab, e, false);
            if (touch.finishRoot(e) == normal || touch.finishRoot(e)) throw new AssertionError(i);
            if (!normal && (tab.sent.x != 22 || tab.sent.y != 12 || tab.sent.action != 1
                    || !tab.sent.recycled || tab.sent.time != e.time)) throw new AssertionError();
            if (e.recycled || e.x != 222) throw new AssertionError();
        }
        if (tab.calls != 10) throw new AssertionError();
        for (int i = 0; i < 13; i++) {
            View v = new View();
            MotionEvent e = new MotionEvent();
            touch.observeRoot(e);
            touch.observeReceiver(v, e, i != 0);
            switch (i) {
                case 1: e.action = 3; touch.observeReceiver(v, e, true); break;
                case 2: e.action = 2; e.rawY += 20; touch.observeRoot(e); e.rawY -= 20; break;
                case 3: e.action = 5; e.pointers = 2; touch.observeRoot(e); e.pointers = 1; break;
                case 4: e.time += 500; break;
                case 5: v.top++; break;
                case 6: v.scroll++; break;
                case 7: v.visible = false; break;
                case 8: v.enabled = false; break;
                case 9: v.attached = false; break;
                case 10: e.down++; break;
                case 11: e.action = 3; touch.observeRoot(e); break;
                case 12: e.rawX += 40; break;
            }
            e.action = 1;
            touch.observeRoot(e);
            if (touch.finishRoot(e) || v.calls != 0) throw new AssertionError(i);
        }
    }
}
""")
