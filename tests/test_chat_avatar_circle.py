import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatAvatarCircleTest(unittest.TestCase):
    def test_wide_avatar_touch_target_keeps_circular_centered_glass(self):
        source = (ROOT / 'org/telegram/ui/ActionBar/ActionBar.java').read_text(encoding='utf-8')
        bounds = method(source, 'private void setMenuGlassBounds(')
        run_java(self, 'AvatarCircleHarness', r'''
import java.util.ArrayList;
public class AvatarCircleHarness {
 static final int VISIBLE=0,GONE=8;
 static class View {int visibility=VISIBLE,width;float x;int getVisibility(){return visibility;}int getWidth(){return width;}float getX(){return x;}}
 static class Menu extends View {ArrayList<View> children=new ArrayList<>();int getChildCount(){return children.size();}View getChildAt(int i){return children.get(i);}}
 static class Drawable {int l,t,r,b;void setBounds(int l,int t,int r,int b){this.l=l;this.t=t;this.r=r;this.b=b;}}
 boolean actionModeVisible;float searchFactor;Menu menu=new Menu();View avatar;
 Drawable glassDrawableMenu=new Drawable();
 int dp(int d){return d;}int getWidth(){return 460;}float getSearchFactor(){return searchFactor;}
 boolean isChatNavigationAvatar(View v){return v==avatar;}
 BOUNDS
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  AvatarCircleHarness h=new AvatarCircleHarness();h.menu.x=390;
  View avatar=new View();avatar.width=56;avatar.x=4;h.avatar=avatar;h.menu.children.add(avatar);
  h.setMenuGlassBounds(54,0,58);
  check(h.glassDrawableMenu.r-h.glassDrawableMenu.l==58);
  check((h.glassDrawableMenu.r+h.glassDrawableMenu.l)/2f==422);
  check(avatar.width==56); // The wider click target stays intact.
  View hidden=new View();hidden.visibility=GONE;h.menu.children.add(hidden);
  h.setMenuGlassBounds(54,0,58);check(h.glassDrawableMenu.r-h.glassDrawableMenu.l==58);
  hidden.visibility=VISIBLE;h.setMenuGlassBounds(106,0,58);
  check(h.glassDrawableMenu.r-h.glassDrawableMenu.l==118);
  hidden.visibility=GONE;h.actionModeVisible=true;h.setMenuGlassBounds(54,0,58);
  check(h.glassDrawableMenu.r-h.glassDrawableMenu.l==66);
  h.actionModeVisible=false;h.searchFactor=.5f;h.setMenuGlassBounds(54,0,58);
  check(h.glassDrawableMenu.r-h.glassDrawableMenu.l==66);
 }
}
'''.replace('BOUNDS', bounds))
        self.assertIn('setMenuGlassBounds(menuWidth, t, b);', method(source, 'private void prepareLiquidGlassSurfaces('))
        self.assertIn('setMenuGlassBounds(menuWidth, t, b);', method(source[source.index('private void prepareLiquidGlassSurfaces('):], 'protected void dispatchDraw('))


if __name__ == '__main__':
    unittest.main()
