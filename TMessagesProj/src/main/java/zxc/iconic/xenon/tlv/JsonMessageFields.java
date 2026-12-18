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

    // Optional scalar parameters of message#7600b9d3. Object and vector
    // parameters need their own constructors, so never synthesize them from a bit.
    private record Scalar(String name, boolean second, int bit, JsonPrimitive zero) {}

    private static final Scalar[] SCALARS = {
            new Scalar("edit_date", false, 15, new JsonPrimitive(0)),
            new Scalar("post_author", false, 16, new JsonPrimitive("")),
            new Scalar("views", false, 10, new JsonPrimitive(0)),
            new Scalar("forwards", false, 10, new JsonPrimitive(0)),
            new Scalar("from_boosts_applied", false, 29, new JsonPrimitive(0)),
            new Scalar("from_rank", true, 12, new JsonPrimitive("")),
            new Scalar("via_bot_id", false, 11, new JsonPrimitive(0L)),
            new Scalar("via_business_bot_id", true, 0, new JsonPrimitive(0L)),
            new Scalar("grouped_id", false, 17, new JsonPrimitive(0L)),
            new Scalar("ttl_period", false, 25, new JsonPrimitive(0)),
            new Scalar("quick_reply_shortcut_id", false, 30, new JsonPrimitive(0)),
            new Scalar("effect", true, 2, new JsonPrimitive(0L)),
            new Scalar("report_delivery_until_date", true, 5, new JsonPrimitive(0)),
            new Scalar("paid_message_stars", true, 6, new JsonPrimitive(0L)),
            new Scalar("schedule_repeat_period", true, 10, new JsonPrimitive(0)),
            new Scalar("summary_from_language", true, 11, new JsonPrimitive(""))
    };

    static ArrayList<String> available(JsonObject message) {
        var result = new ArrayList<String>();
        if (!message.has("reply_to")) result.add(REPLY);
        for (Scalar field : SCALARS) {
            if (!message.has(field.name)) result.add("/" + field.name);
        }
        return result;
    }

    static JsonPrimitive template(String path) {
        if (REPLY.equals(path)) return new JsonPrimitive(0);
        for (Scalar field : SCALARS) if (path.equals("/" + field.name)) return field.zero;
        throw new IllegalArgumentException(path);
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
        for (Scalar field : SCALARS) {
            if (!edits.has("/" + field.name)) continue;
            if (field.second) flags2 |= 1 << field.bit;
            else flags |= 1 << field.bit;
            if (!message.has(field.name)) message.add(field.name, field.zero);
        }
        if (edits.has("/views") || edits.has("/forwards")) {
            if (!message.has("views")) message.addProperty("views", 0);
            if (!message.has("forwards")) message.addProperty("forwards", 0);
        }
        if (message.has("reply_to") || edits.number(REPLY, 0) > 0) flags |= 1 << 3;
        if (!message.has("reply_to") && edits.number(REPLY, 0) > 0) {
            var header = new JsonObject();
            header.addProperty("_", "messageReplyHeader");
            header.addProperty("flags", 1 << 4);
            header.addProperty("reply_to_msg_id", 0);
            message.add("reply_to", header);
        }
        if (message.has("reply_to") && message.get("reply_to").isJsonObject()
                && new JsonPrimitive("messageReplyHeader").equals(message.getAsJsonObject("reply_to").get("_"))) {
            var header = message.getAsJsonObject("reply_to");
            int bits = edits.number("/reply_to/flags", header.get("flags").getAsInt());
            if (header.has("reply_to_msg_id")) bits |= 1 << 4;
            String[] names = {"reply_to_scheduled", "forum_topic", "quote", "reply_to_ephemeral"};
            int[] shifts = {2, 3, 9, 13};
            for (int i = 0; i < names.length; i++) {
                int bit = 1 << shifts[i];
                boolean original = (bits & bit) != 0;
                header.addProperty(names[i], original);
                bits = edits.bool("/reply_to/" + names[i], original) ? bits | bit : bits & ~bit;
            }
            header.addProperty("flags", bits);
        }
        message.addProperty("flags", flags);
        message.addProperty("flags2", flags2);
    }
}
