package zxc.iconic.xenon.tlv;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.OutputSerializedData;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.AlertsCreator;

public class TlViewer {

    // serialized message without attach path
    public static class CleanSerializedData extends SerializedData {
        public CleanSerializedData(int size) {
            super(size);
        }
    }

    public static void openTlViewer(BaseFragment fragment, TLObject... object) {
        open(fragment, object.length == 0 ? null : object[0], new TLObject() {
            @Override
            public void serializeToStream(OutputSerializedData stream) {
                stream.writeInt32(0x1cb5c415);
                stream.writeInt32(object.length);
                for (var obj : object) {
                    obj.serializeToStream(stream);
                }
            }
        });
    }

    public static void openTlViewer(BaseFragment fragment, TLObject object) {
        open(fragment, object, object);
    }

    private static String scope(TLObject identity, byte[] bytes) {
        if (identity instanceof TLRPC.Message message && message.id != 0) {
            return "message/" + MessageObject.getDialogId(message) + "/" + message.id;
        }
        if (identity instanceof TLRPC.User user) return "user/" + user.id;
        if (identity instanceof TLRPC.Chat chat) return "chat/" + chat.id;
        return "snapshot/" + Utilities.bytesToHex(Utilities.computeSHA256(bytes));
    }

    private static void open(BaseFragment fragment, TLObject identity, TLObject object) {
        try {
            var data = new CleanSerializedData(object.getObjectSize());
            object.serializeToStream(data);
            var bytes = data.toByteArray();
            var readData = new SerializedData(bytes);
            var jsonElement = TlBinaryReader.deserializeObject(TlReaders::read, readData);
            String key = fragment.getUserConfig().getClientUserId() + "/" + scope(identity, bytes);
            var jsonFragment = new JsonActivity(jsonElement, key);
            fragment.presentFragment(jsonFragment);
            readData.cleanup();
            data.cleanup();
        } catch (Exception e) {
            FileLog.e(e);
            AlertsCreator.showSimpleAlert(fragment,
                    LocaleController.getString(R.string.AppName),
                    LocaleController.getString(R.string.ErrorOccurred) + "\n" + e.getLocalizedMessage());
        }
    }
}
