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

    def test_interrupted_scroll_and_timed_tab_switch(self):
        components = ROOT / "org/telegram/ui/Components"
        media = (components / "SharedMediaLayout.java").read_text(encoding="utf-8")
        strip = (components / "ScrollSlidingTextTabStrip.java").read_text(encoding="utf-8")
        recycler = (components / "RecyclerListView.java").read_text(encoding="utf-8")
        run_java(self, "ProfileSwitch", """
class RecyclerListView {
    class Adapter {}
    class FastScrollAdapter extends Adapter {
        int finishes;
        void onFinishFastScroll(RecyclerListView list) { finishes++; }
    }
    FastScrollAdapter adapter = new FastScrollAdapter();
    Adapter getAdapter() { return adapter; }
    class FastScroll {
        boolean pressed, isMoving;
        long lastUpdateTime;
        boolean isPressed() { return pressed; }
        void invalidate() {}
        void showFloatingDate() {}
        FINISH
    }
    FastScroll handle = new FastScroll();
    FastScroll getFastScroll() { return handle; }
}
public class ProfileSwitch {
    static class SystemClock { static long now; static long uptimeMillis() { return now; } }
    static class MotionEvent { static final int ACTION_DOWN = 0; int action; int getActionMasked() { return action; } }
    static class Page { RecyclerListView listView = new RecyclerListView(); }
    Page[] mediaPages = {new Page()};
    boolean animatingIndicator, enabled;
    long indicatorStartTime, animationDuration = 320;
    Runnable animationRunnable = this::advanceIndicator, pending;
    int commits;
    float progress;
    ProfileSwitch interpolator = this;
    float getInterpolation(float x) { return x; }
    void setEnabled(boolean value) { enabled = value; }
    void setAnimationIdicatorProgress(float value) { progress = value; if (value == 1) commits++; }
    void removeCallbacks(Runnable r) { pending = null; }
    void postOnAnimation(Runnable r) { pending = r; }
    METHODS
    void test() {
        MotionEvent e = new MotionEvent();
        RecyclerListView list = mediaPages[0].listView;
        list.handle.pressed = list.handle.isMoving = true;
        e.action = 2;
        if (!isInFastScroll(e)) throw new AssertionError();
        e.action = 0;
        if (isInFastScroll(e) || list.handle.isMoving || list.handle.isPressed()) throw new AssertionError();
        if (isInFastScroll(e) || list.adapter.finishes != 1) throw new AssertionError();
        for (int i = 0; i < 1000; i++) {
            indicatorStartTime = SystemClock.now;
            enabled = false;
            animatingIndicator = true;
            SystemClock.now += 80;
            advanceIndicator();
            if (progress != .25f || pending == null) throw new AssertionError();
            if (i % 2 == 0) finishIndicatorAnimation();
            else { SystemClock.now += 500; pending.run(); }
            advanceIndicator();
            if (pending != null || !enabled || animatingIndicator || commits != i + 1) throw new AssertionError();
        }
    }
    public static void main(String[] args) { new ProfileSwitch().test(); }
}
""".replace("FINISH", method(recycler, "void finishFastScroll(")).replace("METHODS", "\n".join((
            method(strip, "private void advanceIndicator("),
            method(strip, "void finishIndicatorAnimation("),
            method(media, "public boolean isInFastScroll("),
        ))))

    def test_refresh_and_insets_before_layout(self):
        media = (ROOT / "org/telegram/ui/Components/SharedMediaLayout.java").read_text(encoding="utf-8")
        start = media.index("final boolean posts =", media.index("public void updateTabs("))
        end = media.index("if (hasEditBotPreviews !=", start)
        run_java(self, "ProfileRefresh", """
public class ProfileRefresh {
    boolean search, archived, stories;
    boolean isSearchingStories() { return search; }
    boolean isArchivedOnlyStoriesView() { return archived; }
    boolean isStoriesView() { return stories; }
    int TAB_STORIES = 8, TAB_ARCHIVED_STORIES = 9;
    ProfileRefresh scrollSlidingTextTabStrip = this;
    java.util.Set<Integer> ids = new java.util.HashSet<>();
    boolean hasTab(int id) { return ids.contains(id); }
    int changes(boolean hasStories, boolean hasBotPreviews) {
        int changed = 0;
        CHECK
        return changed;
    }
    static class RecyclerView { static final int NO_POSITION = -1; }
    static class View {}
    static class InternalListView {
        int top = 100, hintPaddingTop, hintPaddingBottom;
        int getPaddingTop() { return top; }
        int getPaddingLeft() { return 0; }
        int getPaddingRight() { return 0; }
        int getPaddingBottom() { return 0; }
        int getChildCount() { return 2; }
        boolean hasPendingAdapterUpdates() { return false; }
        void setPadding(int l, int t, int r, int b) { top = t; }
    }
    static class MediaPage {
        InternalListView listView = new InternalListView();
        MediaPage layoutManager = this;
        boolean insetAnchorPending;
        int selectedType, anchors, offset;
        int findFirstVisibleItemPosition() { return 0; }
        View findViewByPosition(int p) { return new View(); }
        int getDecoratedTop(View v) { return 100; }
        void scrollToPositionWithOffset(int p, int dy) { anchors++; offset = dy; }
    }
    static class NonIslandHelper { static boolean tabBars() { return false; } }
    int dp(int value) { return value; }
    int pagesTabsTop = 42, pagesOverscanTop, topLayoutPadding, height = 55;
    int getStoriesTabsPadding(int type) { return 0; }
    ProfileRefresh getParent() { return this; }
    ProfileRefresh getLayoutParams() { return this; }
    float getTranslationY() { return -3f; }
    PADDING
    int getPagePaddingBottom(boolean stories) { return 0; }
    INSETS
    void test() {
        if (changes(false, false) != 0 || changes(true, false) != 1) throw new AssertionError();
        ids.add(TAB_STORIES);
        for (int i = 0; i < 1000; i++) {
            if (changes(true, false) != 0 || changes(false, true) != 0) throw new AssertionError();
        }
        search = true;
        if (changes(false, false) != 0) throw new AssertionError();
        search = false;
        archived = true;
        ids.clear();
        ids.add(TAB_ARCHIVED_STORIES);
        if (changes(true, false) != 0) throw new AssertionError();
        MediaPage page = new MediaPage();
        if (getPagePaddingTop(0) != 100) throw new AssertionError();
        height = 50;
        if (getPagePaddingTop(0) != 96) throw new AssertionError();
        height = 55;
        for (int shift : new int[]{0, 40, 80, 20, 0}) {
            topLayoutPadding = shift;
            updatePageInsets(page);
        }
        if (page.anchors != 1 || page.offset != 0 || page.listView.top != 100) throw new AssertionError();
    }
    public static void main(String[] args) { new ProfileRefresh().test(); }
}
""".replace("CHECK", media[start:end])
            .replace("PADDING", method(media, "private int getPagePaddingTop("))
            .replace("INSETS", method(media, "private void updatePageInsets(")))
