package zxc.iconic.xenon.tlv;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import java.util.function.IntFunction;
import java.util.concurrent.atomic.AtomicBoolean;

/** Ephemeral cell model. Never insert into the chat history or the controller. */
public final class JsonMessageDisplay extends MessageObject {
    private static final AtomicBoolean preferencesPreloaded = new AtomicBoolean();
    private final MessageObject source;

    public static void preloadPreferences() {
        if (preferencesPreloaded.compareAndSet(false, true)) {
            Utilities.globalQueue.postRunnable(() -> JsonActivity.preferences().contains(""));
        }
    }

    private JsonMessageDisplay(MessageObject source, TLRPC.Message copy, MessageObject reply) {
        super(source.currentAccount, copy, reply, true, false);
        this.source = source;
        stableId = source.stableId;
        mediaExists = source.mediaExists;
        attachPathExists = source.attachPathExists;
    }

    public boolean hasLocalReply() {
        return messageOwner.reply_to != source.messageOwner.reply_to;
    }

    public static MessageObject original(MessageObject message) {
        return message instanceof JsonMessageDisplay display ? display.source : message;
    }

    public static MessageObject apply(MessageObject source, IntFunction<MessageObject> lookup) {
        android.os.Trace.beginSection("JsonMessageDisplay.apply");
        try {
            if (!(source.messageOwner instanceof TLRPC.TL_message owner) || owner.id <= 0 ||
                    source.scheduled || source.eventId != 0 || source.isQuickReply() || source.isSponsored() ||
                    source.isRestrictedMessage || !source.isSent()) return source;
            long user = UserConfig.getInstance(source.currentAccount).getClientUserId();
            if (user == 0) return source;
            String saved = JsonActivity.preferences().getString(user + "/message/" + source.getDialogId() + "/" + owner.id, null);
            if (saved == null) return source;

            var edits = new JsonOverrides(saved);
            var copy = JsonMessagePatch.copy(owner, edits);
            MessageObject reply = source.replyMessageObject;
            if (copy.reply_to != owner.reply_to) {
                int target = copy.reply_to.reply_to_msg_id;
                reply = lookup.apply(target);
                if (reply != null && (reply.currentAccount != source.currentAccount ||
                        reply.getDialogId() != source.getDialogId() || reply.getId() != target)) reply = null;
            }
            return new JsonMessageDisplay(source, copy, reply);
        } finally {
            android.os.Trace.endSection();
        }
    }
}
