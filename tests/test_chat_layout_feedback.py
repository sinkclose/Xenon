import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class ChatLayoutFeedbackTest(unittest.TestCase):
    def test_unchanged_size_notification_does_not_schedule_another_layout(self):
        source = (ROOT / 'org/telegram/ui/Components/ChatActivityEnterView.java').read_text(encoding='utf-8')
        body = method(source, 'public void onSizeChanged(int height, boolean isWidthGreater)')
        # Exercise the production callback entry, before popup/keyboard side effects.
        entry = body[body.index('{') + 1:body.index('        if (searchingType != 0)')]
        harness = r'''
public class ChatLayoutFeedbackHarness {
 static class Input {
  boolean iosInputLayout=true,lastSizeChangeValue2;
  int lastSizeChangeValue1,requests;Boolean iosInputKeyboardTarget;
  void requestLayout(){requests++;}
  void notifySize(int height,boolean isWidthGreater){
   ENTRY
   lastSizeChangeValue1=height;lastSizeChangeValue2=isWidthGreater;
  }
 }
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  Input input=new Input();
  for(int frame=0;frame<600;frame++)input.notifySize(0,false);
  check(input.requests==0);
  input.iosInputKeyboardTarget=true;input.notifySize(900,false);
  check(input.requests==1 && input.iosInputKeyboardTarget==null);
  for(int frame=0;frame<600;frame++)input.notifySize(900,false);
  check(input.requests==1);
  input.notifySize(600,true);check(input.requests==2);
  input.notifySize(0,true);check(input.requests==3);
  input.notifySize(0,true);check(input.requests==3);
  input.iosInputLayout=false;input.notifySize(900,true);check(input.requests==3);
 }
}
'''.replace('ENTRY', entry)
        run_java(self, 'ChatLayoutFeedbackHarness', harness)
        # No later unconditional iOS request may bypass the dimension check.
        self.assertEqual(body.count('if (iosInputLayout'), 1)

    def test_header_width_cache_stores_pixels_not_measure_spec_flags(self):
        source = (ROOT / 'org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
        start = source.index('            if (lastWidth != widthSize)')
        body = source[start:source.index('                if (!inPreviewMode', start)]
        harness = r'''
public class ChatHeaderWidthHarness {
 int lastWidth, updates;boolean globalIgnoreLayout;
 void measure(int widthSize){int widthMeasureSpec=widthSize | 0x40000000;
  BODY
   updates++;
  }
 }
 public static void main(String[] args){
  ChatHeaderWidthHarness view=new ChatHeaderWidthHarness();
  for(int i=0;i<600;i++)view.measure(1264);
  if(view.updates!=1)throw new AssertionError();
  view.measure(2780);view.measure(2780);
  if(view.updates!=2)throw new AssertionError();
 }
}
'''.replace('BODY', body)
        run_java(self, 'ChatHeaderWidthHarness', harness)


if __name__ == '__main__':
    unittest.main()
