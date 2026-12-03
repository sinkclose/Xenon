"""Deleted timestamps must keep their icon when copied into the measured layout."""
import unittest

from test_glass_blur import ROOT, method
from test_glass_chat_refresh import run_java


class DeletedMessageTimeTest(unittest.TestCase):
    def test_deleted_icon_precedes_edited_and_translated_timestamp(self):
        source = (ROOT / 'org/telegram/ui/Cells/ChatMessageCell.java').read_text()
        timestamp = method(source, 'public static CharSequence timeString(')
        run_java(self, 'DeletedTimeHarness', r'''
public class DeletedTimeHarness {
    static class MessageObject {
        boolean notime,scheduled,isRepostPreview,translated,isSaved,deleted;
        int realDate,currentAccount;
        Owner messageOwner=new Owner();
        boolean isSponsored(){return false;} boolean isQuickReply(){return false;} boolean isWelcomeMessage(){return false;}
        boolean isAyuDeleted(){return deleted;} boolean shouldBlockMessage(){return false;}boolean isEditing(){return false;}
        static Object getMedia(Owner owner){return null;}
    }
    static class Owner { int date=123; Forward fwd_from; }
    static class Forward {int date,saved_date;}
    static class TLRPC { static class TL_messageMediaWidget {} }
    static class MessageHelper {
        static CharSequence createDeletedString(MessageObject m){return "TRASH 12:00";}
        static CharSequence createBlockedString(MessageObject m){return "BLOCK";}
        static CharSequence createTranslateString(MessageObject m){return "TRANSLATED";}
        static CharSequence createEditedString(MessageObject m){return "EDITED";}
    }
    static class LocaleController {
        static LocaleController getInstance(){return new LocaleController();}
        LocaleController getFormatterDay(){return this;} String format(long date){return "12:00";}
        static String formatSmallDateChat(int d){return "DATE";}
        static String formatPmEditedDate(int d){return "EDITED";}static String formatSeenDate(int d){return "SEEN";}
    }
    static class AccConfig {static boolean showTranslatedLanguage=true;}
    static class AppGlobalConfig {
        AppGlobalConfig messagePrimaryEditedDate=this;
        static AppGlobalConfig getInstance(int a){return new AppGlobalConfig();}boolean get(){return false;}
    }
    static class ConnectionsManager {
        static ConnectionsManager getInstance(int a){return new ConnectionsManager();}int getCurrentTime(){return 0;}
    }
    METHOD
    public static void main(String[] args) {
        MessageObject m=new MessageObject();
        for(boolean edited:new boolean[]{false,true}) for(boolean translated:new boolean[]{false,true}) {
            m.deleted=true;m.translated=translated;
            if(!timeString(m,m,edited,100).toString().startsWith("TRASH"))throw new AssertionError("Deleted icon missing");
        }
        m.deleted=false;m.translated=false;
        if(!timeString(m,m,false,0).equals("12:00"))throw new AssertionError("Normal timestamp changed");
        m.notime=true;m.deleted=true;
        if(!timeString(m,m,false,0).equals(""))throw new AssertionError("Hidden timestamp became visible");
    }
}
'''.replace('METHOD', timestamp))
        measure = method(source, 'void measureTime(MessageObject messageObject)')
        self.assertNotIn('timeString = MessageHelper.createDeletedString', measure)


if __name__ == '__main__':
    unittest.main()
