package zxc.iconic.xenon.tlv;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.function.IntFunction;

import static org.telegram.tgnet.TLObject.*;

/** Ephemeral cell model. Never insert into the chat history or the controller. */
public final class JsonMessageDisplay extends MessageObject {
    private final MessageObject source;

    private JsonMessageDisplay(MessageObject source, TLRPC.Message copy, MessageObject reply) {
        super(source.currentAccount, copy, reply, true, false);
        this.source = source;
        stableId = source.stableId;
        mediaExists = source.mediaExists;
        attachPathExists = source.attachPathExists;
    }

    public static MessageObject original(MessageObject message) {
        return message instanceof JsonMessageDisplay display ? display.source : message;
    }

    public static MessageObject apply(MessageObject source, IntFunction<MessageObject> lookup) {
        if (!(source.messageOwner instanceof TLRPC.TL_message owner) || owner.id <= 0 ||
                source.scheduled || source.eventId != 0 || source.isQuickReply() || source.isSponsored() ||
                source.isRestrictedMessage || !source.isSent()) return source;
        long user = UserConfig.getInstance(source.currentAccount).getClientUserId();
        String saved = JsonActivity.preferences().getString(user + "/message/" + source.getDialogId() + "/" + owner.id, null);
        if (saved == null || user == 0) return source;

        var edits = new JsonOverrides(saved);
        var copy = owner.copyForDisplay();
        if (edits.has("/message")) {
            copy.message = edits.string("/message", owner.message);
            // Entity offsets refer to the unedited string.
            copy.entities = new ArrayList<>();
            copy.flags &= ~FLAG_7;
        }
        copy.date = edits.number("/date", owner.date);
        copy.out = edits.bool("/out", owner.out);
        copy.silent = edits.bool("/silent", owner.silent);
        copy.mentioned = edits.bool("/mentioned", owner.mentioned);
        copy.pinned = edits.bool("/pinned", owner.pinned);
        copy.edit_hide = edits.bool("/edit_hide", owner.edit_hide);
        copy.invert_media = edits.bool("/invert_media", owner.invert_media);
        copy.flags = setFlag(copy.flags, FLAG_1, copy.out);
        copy.flags = setFlag(copy.flags, FLAG_13, copy.silent);
        copy.flags = setFlag(copy.flags, FLAG_4, copy.mentioned);
        copy.flags = setFlag(copy.flags, FLAG_24, copy.pinned);
        copy.flags = setFlag(copy.flags, FLAG_21, copy.edit_hide);
        copy.flags = setFlag(copy.flags, FLAG_27, copy.invert_media);
        if (edits.has("/edit_date")) {
            copy.edit_date = edits.number("/edit_date", owner.edit_date);
            copy.flags |= FLAG_15;
        }
        if (edits.has("/post_author")) {
            copy.post_author = edits.string("/post_author", owner.post_author);
            copy.flags |= FLAG_16;
        }
        if (edits.has("/views") || edits.has("/forwards")) {
            copy.views = edits.number("/views", owner.views);
            copy.forwards = edits.number("/forwards", owner.forwards);
            copy.flags |= FLAG_10;
        }
        MessageObject reply = source.replyMessageObject;
        int target = edits.number("/reply_to/reply_to_msg_id", 0);
        if (target > 0 && target != owner.id && (owner.reply_to == null ||
                owner.reply_to instanceof TLRPC.TL_messageReplyHeader && owner.reply_to.reply_to_peer_id == null)) {
            var header = new TLRPC.TL_messageReplyHeader();
            header.flags = FLAG_4;
            header.reply_to_msg_id = target;
            copy.reply_to = header;
            copy.flags |= FLAG_3;
            copy.replyMessage = null;
            reply = lookup.apply(target);
            if (reply != null && (reply.currentAccount != source.currentAccount ||
                    reply.getDialogId() != source.getDialogId() || reply.getId() != target)) reply = null;
        }
        return new JsonMessageDisplay(source, copy, reply);
    }
}
