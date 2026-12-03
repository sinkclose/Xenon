"""Run the production edge gesture against reply, scroll and cancel sequences."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class TopicsSidebarGestureTest(unittest.TestCase):
    def test_only_right_edge_drag_opens_panel(self):
        source = (ROOT / "org/telegram/ui/ChatActivity.java").read_text()
        methods = "\n".join(method(source, signature) for signature in (
            "private boolean processTopicsPanelSwipe(", "private void clearTopicsPanelSwipeCandidate()",
            "private void endTopicsPanelSwipe("))
        run_java(self, "SidebarGestureHarness", r'''
public class SidebarGestureHarness {
    static void check(boolean ok) { if(!ok) throw new AssertionError("Sidebar stole another gesture"); }
    static float density=1;
    static int dp(float x) { return Math.round(x*density); }
    static class AndroidUtilities {
        static float getPixelsInCM(float cm,boolean x) { return dp(25); }
        static void hideKeyboard(Object v) {}
    }
    static class ViewConfiguration {
        static ViewConfiguration get(Object context) { return new ViewConfiguration(); }
        int getScaledTouchSlop() { return dp(8); }
    }
    static class MotionEvent {
        static int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_UP=6;
        int action,pointers=1; float x,y;
        MotionEvent(int a,float x,float y) { action=a;this.x=x;this.y=y; }
        int getActionMasked() { return action; } int getPointerCount() { return pointers; }
        float getX() { return x; } float getY() { return y; }
        static MotionEvent obtain(int a,int b,int action,int x,int y,int c) { return new MotionEvent(action,x,y); }
        void recycle() {}
    }
    static class VelocityTracker {
        static int live;
        static VelocityTracker obtain() { live++;return new VelocityTracker(); }
        void recycle() { live--; } void addMovement(MotionEvent e) {}
        void computeCurrentVelocity(int units) {} float getXVelocity() { return -100; }
    }
    static class Parent { void requestDisallowInterceptTouchEvent(boolean disallow) {} }
    static class Base { boolean onInterceptTouchEvent(MotionEvent e) { return false; } }
    static class Layout { boolean scroll=true; void setCanScrollVertically(boolean enabled) { scroll=enabled; } }
    static class Panel {
        float progress; int starts,settles;
        void cancelAnimation() { starts++; } int getContentWidth() { return dp(300); }
        void setProgress(float value) { progress=value; }
        void settle(float velocity) { settles++; }
    }
    static class List extends Base {
        static int SCROLL_STATE_IDLE=0;
        boolean topicsPanelMaybeSwipe,topicsPanelSwiping,inPreviewMode,selection;
        float topicsPanelSwipeX,topicsPanelSwipeY;
        VelocityTracker topicsPanelVelocityTracker;
        Layout chatLayoutManager=new Layout(); Panel topicsPanel=new Panel();Object contentView=new Object();
        int scrollState;
        int getMeasuredWidth() { return dp(400); } boolean hasTextSelection() { return selection; }
        int getScrollState() { return scrollState; } Panel ensureTopicsPanel() { return topicsPanel; }
        Parent getParent() { return new Parent(); } Object getContext() { return this; }
        METHODS
        boolean event(int action,float x,float y) { return processTopicsPanelSwipe(new MotionEvent(action,dp(x),dp(y))); }
    }
    public static void main(String[] args) {
        for(float scale:new float[]{1,1.5f,3,4}) {
            density=scale;
            // The body, including outgoing bubbles and the former 45% region,
            // must immediately fall through to the message reply recognizer.
            for(int x=0;x<376;x++) {
                List l=new List();check(!l.event(0,x,200));
                check(!l.event(2,x-80,200));check(!l.topicsPanelSwiping && l.topicsPanel.starts==0);
            }
            List l=new List();check(l.event(0,395,200));check(l.event(2,360,201));
            check(l.topicsPanelSwiping && !l.chatLayoutManager.scroll);
            l.event(2,260,201);check(l.topicsPanel.progress>0);l.event(1,260,201);
            check(!l.topicsPanelSwiping && l.chatLayoutManager.scroll && l.topicsPanel.settles==1);
            l=new List();l.event(0,395,200);check(!l.event(2,390,230));check(!l.event(2,300,230));
            check(l.topicsPanel.starts==0); // Vertical scrolling never becomes opening later.
            l=new List();l.event(0,380,200);check(!l.event(2,395,200));check(!l.event(2,290,200));
            check(l.topicsPanel.starts==0); // Reversing an initial rightward movement.
            l=new List();l.event(0,395,200);l.event(3,395,200);check(!l.event(2,300,200));
            l=new List();l.event(0,395,200);MotionEvent multi=new MotionEvent(2,dp(360),dp(200));multi.pointers=2;
            check(!l.processTopicsPanelSwipe(multi));check(!l.event(2,300,200));
            l=new List();l.selection=true;check(!l.event(0,395,200));
            l=new List();l.inPreviewMode=true;check(!l.event(0,395,200));
            l=new List();l.event(0,395,200);l.processTopicsPanelSwipe(null);check(!l.topicsPanelMaybeSwipe);
            check(VelocityTracker.live==0);
        }
    }
}
'''.replace("METHODS", methods))


if __name__ == "__main__":
    unittest.main()
