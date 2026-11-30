import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java
class TabRippleInvalidationTest(unittest.TestCase):
 def test_repeated_draws_only_update_changed_colors(self):
  source=(ROOT/'org/telegram/ui/Components/FilterTabsView.java').read_text()
  body=method(source,'private void updateMd3Ripple(')
  harness=r'''
public class RippleHarness {
 static class ColorStateList { static ColorStateList valueOf(int c){return new ColorStateList();} }
 static class ColorUtils { static int setAlphaComponent(int c,int a){return (c & 0xffffff) | (a<<24);} }
 static class ColorDrawable { ColorDrawable(int c){} }
 static class RippleDrawable {
  static int creations, colorChanges;
  RippleDrawable(Object a,Object b,Object c){creations++;}
  void setCallback(Object o){} void setColor(Object c){colorChanges++;}
  void setBounds(int a,int b,int c,int d){} void setState(int[] s){}
 }
 static class android { static class R { static class attr { static int state_enabled=1,state_pressed=2;} } }
 static class Tab {
  RippleDrawable md3Ripple; int md3RippleColor; boolean isEditing;
  boolean isPressed(){return false;} int dp(int v){return v;}
  int getMeasuredWidth(){return 100;} int getMeasuredHeight(){return 40;}
  BODY
 }
 public static void main(String[] a){
  Tab t=new Tab();
  for(int i=0;i<100;i++)t.updateMd3Ripple(0xff123456);
  if(RippleDrawable.creations!=1 || RippleDrawable.colorChanges!=0)throw new AssertionError();
  t.updateMd3Ripple(0xff654321);
  t.updateMd3Ripple(0xff654321);
  if(RippleDrawable.colorChanges!=1)throw new AssertionError();
 }
}
'''.replace('BODY',body)
  run_java(self,'RippleHarness',harness)
if __name__=='__main__':unittest.main()
