package zxc.iconic.xenon.tlv;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;

/** Optional fields of message#7600b9d3 and messageReplyHeader#ddb5ab75. */
final class JsonMessageFields {
    static final String REPLY = "/reply_to/reply_to_msg_id";
    static final String[] FLAGS = {"out", "mentioned", "media_unread", "silent", "post",
            "from_scheduled", "legacy", "edit_hide", "pinned", "noforwards", "invert_media",
            "offline", "video_processing_pending", "paid_suggested_post_stars", "paid_suggested_post_ton"};
    private static final int[] BITS = {1, 4, 5, 13, 14, 18, 19, 21, 24, 26, 27, 1, 4, 8, 9};
    private static final int SECOND = 11;

    static ArrayList<String> available(JsonObject message) {
        var result = new ArrayList<String>();
        if (!message.has("reply_to")) result.add(REPLY);
        for (String name : new String[]{"edit_date", "post_author", "views", "forwards"}) {
            if (!message.has(name)) result.add("/" + name);
        }
        for (String name : FLAGS) {
            if (message.has(name) && !message.get(name).getAsBoolean()) result.add("/" + name);
        }
        return result;
    }

    static JsonPrimitive template(String path) {
        if (path.equals("/post_author")) return new JsonPrimitive("");
        for (String name : FLAGS) if (path.equals("/" + name)) return new JsonPrimitive(false);
        return new JsonPrimitive(0);
    }

    static void validate(String path, JsonPrimitive value, int id) {
        if (REPLY.equals(path) && (value.getAsInt() <= 0 || value.getAsInt() == id)) throw new NumberFormatException();
        if (("/views".equals(path) || "/forwards".equals(path) || "/edit_date".equals(path))
                && value.getAsInt() < 0) throw new NumberFormatException();
    }

    // Insert typed placeholders before visiting leaves. The normal override pass
    // supplies values, so individual resets also remove newly added fields.
    static void prepare(JsonObject message, JsonOverrides edits) {
        int flags = edits.number("/flags", message.get("flags").getAsInt());
        int flags2 = edits.number("/flags2", message.get("flags2").getAsInt());
        for (int i = 0; i < FLAGS.length; i++) {
            String path = "/" + FLAGS[i];
            int mask = 1 << BITS[i];
            if (edits.has(i < SECOND ? "/flags" : "/flags2")) {
                message.addProperty(FLAGS[i], ((i < SECOND ? flags : flags2) & mask) != 0);
            }
            if (!edits.has(path)) continue;
            boolean enabled = edits.bool(path, message.get(FLAGS[i]).getAsBoolean());
            if (i < SECOND) flags = enabled ? flags | mask : flags & ~mask;
            else flags2 = enabled ? flags2 | mask : flags2 & ~mask;
        }
        if (edits.has("/edit_date")) {
            flags |= 1 << 15;
            if (!message.has("edit_date")) message.addProperty("edit_date", 0);
        }
        if (edits.has("/post_author")) {
            flags |= 1 << 16;
            if (!message.has("post_author")) message.addProperty("post_author", "");
        }
        if (edits.has("/views") || edits.has("/forwards")) {
            flags |= 1 << 10;
            if (!message.has("views")) message.addProperty("views", 0);
            if (!message.has("forwards")) message.addProperty("forwards", 0);
        }
        if (!message.has("reply_to") && edits.number(REPLY, 0) > 0) {
            flags |= 1 << 3;
            var header = new JsonObject();
            header.addProperty("_", "messageReplyHeader");
            int bits = edits.number("/reply_to/flags", 0) | (1 << 4);
            String[] names = {"reply_to_scheduled", "forum_topic", "quote", "reply_to_ephemeral"};
            int[] shifts = {2, 3, 9, 13};
            for (int i = 0; i < names.length; i++) {
                int bit = 1 << shifts[i];
                boolean original = (bits & bit) != 0;
                header.addProperty(names[i], original);
                bits = edits.bool("/reply_to/" + names[i], original) ? bits | bit : bits & ~bit;
            }
            header.addProperty("flags", bits);
            header.addProperty("reply_to_msg_id", 0);
            message.add("reply_to", header);
        }
        message.addProperty("flags", flags);
        message.addProperty("flags2", flags2);
    }
}
