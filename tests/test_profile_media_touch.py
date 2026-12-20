import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ProfileMediaTouchTest(unittest.TestCase):
    def test_new_down_after_child_scroll_and_player_shift(self):
        ui = ROOT / "org/telegram/ui"
        media = (ui / "Components/SharedMediaLayout.java").read_text(encoding="utf-8")
        profile = (ui / "ProfileActivity.java").read_text(encoding="utf-8")
        overlay = profile[profile.index("avatarContainer2 = new FrameLayout"):]
        run_java(self, "ProfileTouch", """
class Layer {
    float y;
    Object parent;
    Object getParent() { return parent; }
    float getY() { return y; }
    int getHeight() { return 50; }
    public boolean dispatchTouchEvent(ProfileTouch.MotionEvent event) { return true; }
}
public class ProfileTouch extends Layer {
    static class MotionEvent {
        static final int ACTION_DOWN = 0;
        int action;
        float x, y;
        int getActionMasked() { return action; }
        int getPointerId(int index) { return 3; }
        float getX() { return x; }
        float getY() { return y; }
    }
    Layer scrollSlidingTextTabStrip = new Layer(), listView = new Layer(), sharedMediaLayout = new Layer();
    boolean mediaHeaderVisible, maybeStartTracking;
    int pagesTabsTop, startedTrackingX, startedTrackingY, startedTrackingPointerId;
    java.util.List<Integer> velocityTracker = new java.util.ArrayList<>();
    int dp(int value) { return value; }
    METHODS
    void test() {
        MotionEvent e = new MotionEvent();
        scrollSlidingTextTabStrip.parent = this;
        scrollSlidingTextTabStrip.y = 63.5f;
        e.y = 260;
        beginMediaSwipe(e);
        if (!maybeStartTracking) throw new AssertionError();
        velocityTracker.add(1);
        e.x = 170;
        e.y = 103;
        beginMediaSwipe(e);
        if (maybeStartTracking || !velocityTracker.isEmpty() || startedTrackingX != 170
                || startedTrackingY != 103 || startedTrackingPointerId != 3) throw new AssertionError();
        if (!isBelowMediaTabs(113.5f)) throw new AssertionError();
        scrollSlidingTextTabStrip.y = 14;
        beginMediaSwipe(e);
        if (!maybeStartTracking) throw new AssertionError();
        sharedMediaLayout.parent = listView;
        listView.y = 80;
        if (!dispatchTouchEvent(e)) throw new AssertionError();
        mediaHeaderVisible = true;
        if (dispatchTouchEvent(e)) throw new AssertionError();
        e.action = 2;
        if (!dispatchTouchEvent(e)) throw new AssertionError();
        e.action = 0;
        e.y = 40;
        if (!dispatchTouchEvent(e)) throw new AssertionError();
    }
    public static void main(String[] args) { new ProfileTouch().test(); }
}
""".replace("METHODS", "\n".join((
            method(media, "private boolean isBelowMediaTabs("),
            method(media, "private void beginMediaSwipe("),
            method(overlay, "public boolean dispatchTouchEvent("),
        ))))
