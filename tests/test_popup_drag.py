"""Exercise the menu button's lazy first drag and shared drag-release selection."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class PopupDragTest(unittest.TestCase):
    def test_lazy_first_drag(self):
        source = (ROOT / "org/telegram/ui/ActionBar/ActionBarMenuItem.java").read_text(encoding="utf-8")
        methods = "\n".join(method(source, signature) for signature in (
            "private boolean crossedMenuEdge(", "public void setShowedFromBottom(",
            "private void openSubMenuByGesture("))
        run_java(self, "LazyMenu", """
class LazyMenu {
    static class Layout {
        boolean shownFromBottom;
        void setShownFromBottom(boolean value) { shownFromBottom = value; }
    }
    Layout popupLayout;
    boolean lazyShownFromBottom, subMenuOpenedByGesture, open, enabled = true, attached = true;
    int clicks, holds;
    boolean menuOnLongClick;
    void performLongClick() { holds++; open = true; }
    int getHeight() { return 48; }
    void cancelLongPress() {}
    void cancelShowMenuByLongPress() {}
    boolean isEnabled() { return enabled; }
    boolean isAttachedToWindow() { return attached; }
    boolean isSubMenuShowing() { return open; }
    LazyMenu getParent() { return this; }
    void requestDisallowInterceptTouchEvent(boolean value) {}
    boolean hasOnClickListeners() { return true; }
    void performClick() { clicks++; open = true; }
    void toggleSubMenu() { throw new AssertionError("bypassed click handler"); }
    METHODS
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        LazyMenu m = new LazyMenu();
        check(m.crossedMenuEdge(49) && !m.crossedMenuEdge(-1) && !m.crossedMenuEdge(20));
        m.setShowedFromBottom(true);
        check(m.popupLayout == null && m.crossedMenuEdge(-1) && !m.crossedMenuEdge(49));
        m.popupLayout = new Layout();
        check(m.crossedMenuEdge(49));
        m.setShowedFromBottom(true);
        check(m.crossedMenuEdge(-1));
        m.enabled = false;
        m.openSubMenuByGesture();
        m.enabled = true;
        m.attached = false;
        m.openSubMenuByGesture();
        check(m.clicks == 0);
        m.attached = true;
        m.openSubMenuByGesture();
        m.openSubMenuByGesture();
        check(m.clicks == 1 && m.subMenuOpenedByGesture);
        m.open = false;
        m.menuOnLongClick = true;
        m.openSubMenuByGesture();
        check(m.holds == 1 && m.clicks == 1);
    }
}
""".replace("METHODS", methods))

    def test_release_and_cancel(self):
        source = (ROOT / "org/telegram/ui/Components/IosPopupInteraction.java").read_text(encoding="utf-8")
        run_java(self, "PopupRelease", """
class PopupRelease {
    static class Row {
        int clicks;
        boolean enabled = true, attached = true;
        boolean isEnabled() { return enabled; }
        boolean isAttachedToWindow() { return attached; }
        void performClick() { clicks++; }
        void removeCallbacks(Runnable r) {}
    }
    static class View extends Row {}
    static class SpringAnimation { void animateToFinalPosition(float value) {} }
    SpringAnimation deformation = new SpringAnimation();
    SpringAnimation[] flex = {new SpringAnimation()};
    View root = new View(), selected, lastFeedbackItem;
    boolean tracking;
    Runnable scrollFrame;
    void select(View view) { selected = view; }
    FINISH
    public static void main(String[] args) {
        PopupRelease m = new PopupRelease();
        View row = new View();
        m.selected = row;
        m.finish(false);
        m.selected = row;
        row.enabled = false;
        m.finish(true);
        row.enabled = true;
        row.attached = false;
        m.selected = row;
        m.finish(true);
        if (row.clicks != 0) throw new AssertionError();
        row.attached = true;
        m.selected = row;
        m.finish(true);
        m.finish(true);
        if (row.clicks != 1) throw new AssertionError();
    }
}
""".replace("FINISH", method(source, "private void finish(boolean click)")))
