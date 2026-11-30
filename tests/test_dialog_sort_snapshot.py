import unittest
from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class DialogSortSnapshotTest(unittest.TestCase):
    def test_snapshot_is_scoped_and_preserves_order(self):
        source = (ROOT / 'org/telegram/messenger/MessagesController.java').read_text(encoding='utf-8')
        methods = '\n'.join(method(source, signature) for signature in (
            'private void sortDialogsWithUnreadSnapshot(',
            'private boolean hasImportantUnread(',
            'private boolean resolveImportantUnread(',
        ))
        run_java(self, 'DialogSortSnapshotHarness', r'''
import java.util.*;
public class DialogSortSnapshotHarness {
 static class TLRPC {static class Dialog {
  int id,unread_mentions_count,unread;boolean unread_mark,muted;
  Dialog(int id){this.id=id;}
 }}
 static class NekoConfig {static boolean keepUnreadChatsOnTop=true;}
 final ThreadLocal<IdentityHashMap<TLRPC.Dialog,Boolean>> sortingUnreadSnapshot=new ThreadLocal<>();
 int resolutions;Map<Integer,TLRPC.Dialog> byId=new HashMap<>();
 int getDialogUnreadCount(TLRPC.Dialog dialog){resolutions++;return dialog.unread;}
 boolean isDialogMuted(long id,long topic){return byId.get((int)id).muted;}
 METHODS
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  DialogSortSnapshotHarness c=new DialogSortSnapshotHarness();
  List<TLRPC.Dialog> dialogs=new ArrayList<>();
  for(int i=0;i<100;i++){TLRPC.Dialog d=new TLRPC.Dialog(i);d.unread=i%2;
   dialogs.add(d);c.byId.put(i,d);}
  Comparator<TLRPC.Dialog> order=(a,b)->{
   // Repeat the preference lookup just like comparisons revisiting a dialog.
   boolean x=c.hasImportantUnread(a),y=c.hasImportantUnread(b);
   check(x==c.hasImportantUnread(a));check(y==c.hasImportantUnread(b));
   return x==y?Integer.compare(a.id,b.id):x?-1:1;
  };
  c.sortDialogsWithUnreadSnapshot(dialogs,order);
  check(c.resolutions==100 && dialogs.get(0).id==1 && c.sortingUnreadSnapshot.get()==null);
  c.byId.get(0).unread=1;
  c.sortDialogsWithUnreadSnapshot(dialogs,order);
  check(c.resolutions==200 && dialogs.get(0).id==0);
  c.byId.get(0).muted=true;
  check(!c.hasImportantUnread(c.byId.get(0)));
  IdentityHashMap<TLRPC.Dialog,Boolean> outer=new IdentityHashMap<>();
  c.sortingUnreadSnapshot.set(outer);
  try {c.sortDialogsWithUnreadSnapshot(dialogs,(a,b)->{throw new IllegalStateException();});}
  catch(IllegalStateException expected){}
  check(c.sortingUnreadSnapshot.get()==outer);
  c.sortingUnreadSnapshot.remove();
  try {c.sortDialogsWithUnreadSnapshot(dialogs,(a,b)->{throw new IllegalStateException();});}
  catch(IllegalStateException expected){}
  check(c.sortingUnreadSnapshot.get()==null);
 }
}
'''.replace('METHODS', methods))


if __name__ == '__main__':
    unittest.main()
