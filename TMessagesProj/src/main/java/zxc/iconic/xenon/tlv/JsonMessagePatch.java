package zxc.iconic.xenon.tlv;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

import static org.telegram.tgnet.TLObject.*;

/** Allow only presentation fields. Never apply arbitrary paths, identity or permissions. */
final class JsonMessagePatch {
    static TLRPC.TL_message copy(TLRPC.TL_message owner, JsonOverrides edits) {
        var copy = owner.copyForDisplay();
        if (edits.has("/message")) {
            copy.message = edits.string("/message", owner.message);
            // Entity offsets refer to the unedited string.
            copy.entities = new ArrayList<>();
            copy.flags &= ~FLAG_7;
        }
        copy.date = edits.number("/date", owner.date);
        int flags = edits.number("/flags", owner.flags);
        copy.out = edits.bool("/out", edits.has("/flags") ? (flags & FLAG_1) != 0 : owner.out);
        copy.silent = edits.bool("/silent", edits.has("/flags") ? (flags & FLAG_13) != 0 : owner.silent);
        copy.mentioned = edits.bool("/mentioned", edits.has("/flags") ? (flags & FLAG_4) != 0 : owner.mentioned);
        copy.pinned = edits.bool("/pinned", edits.has("/flags") ? (flags & FLAG_24) != 0 : owner.pinned);
        copy.edit_hide = edits.bool("/edit_hide", edits.has("/flags") ? (flags & FLAG_21) != 0 : owner.edit_hide);
        copy.invert_media = edits.bool("/invert_media", edits.has("/flags") ? (flags & FLAG_27) != 0 : owner.invert_media);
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
        int target = edits.number(JsonMessageFields.REPLY, 0);
        if (target > 0 && target != owner.id && (owner.reply_to == null ||
                owner.reply_to instanceof TLRPC.TL_messageReplyHeader && owner.reply_to.reply_to_peer_id == null)) {
            var header = new TLRPC.TL_messageReplyHeader();
            header.flags = FLAG_4;
            header.reply_to_msg_id = target;
            copy.reply_to = header;
            copy.flags |= FLAG_3;
            copy.replyMessage = null;
        }
        return copy;
    }
}
