package zxc.iconic.xenon.tlv;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.telegram.tgnet.TLRPC;

/** Run with java -ea on the debug classpath. No Android process or network required. */
public class JsonMessageTest {
    public static void main(String[] args) {
        var owner = new TLRPC.TL_message();
        owner.id = 42;
        owner.message = "original";
        var changes = new JsonOverrides(null);
        changes.put("/message", new JsonPrimitive(owner.message), new JsonPrimitive("local"));
        changes.put("/out", new JsonPrimitive(false), new JsonPrimitive(true));
        changes.put(JsonMessageFields.REPLY, null, new JsonPrimitive(37));
        changes.put("/views", null, new JsonPrimitive(0));
        changes = new JsonOverrides(changes.serialize());
        var copy = JsonMessagePatch.copy(owner, changes);
        assert copy.message.equals("local") && copy.out;
        assert copy.flags == (2 | 8 | 1024);
        assert copy.reply_to instanceof TLRPC.TL_messageReplyHeader;
        assert copy.reply_to.flags == 16 && copy.reply_to.reply_to_msg_id == 37;
        assert owner.message.equals("original") && !owner.out && owner.flags == 0 && owner.reply_to == null;

        var source = new JsonObject();
        source.addProperty("flags", 0);
        source.addProperty("flags2", 0);
        source.addProperty("out", false);
        var tree = source.deepCopy();
        JsonMessageFields.prepare(tree, changes);
        assert tree.get("flags").getAsInt() == copy.flags;
        assert tree.has("views") && tree.has("forwards");
        assert tree.getAsJsonObject("reply_to").get("flags").getAsInt() == 16;

        changes.removeChildren("/reply_to");
        changes.put("/views", null, null);
        tree = source.deepCopy();
        JsonMessageFields.prepare(tree, changes);
        assert !tree.has("views") && !tree.has("forwards") && !tree.has("reply_to");
        assert tree.get("flags").getAsInt() == 2;
        assert JsonMessagePatch.copy(owner, changes).message.equals("local");
        changes = new JsonOverrides(null);
        copy = JsonMessagePatch.copy(owner, changes);
        assert !copy.out && copy.reply_to == null && copy.message.equals("original");
        for (int id : new int[]{0, -3, 42}) {
            try {
                JsonMessageFields.validate(JsonMessageFields.REPLY, new JsonPrimitive(id), 42);
                throw new AssertionError("Invalid reply ID accepted");
            } catch (NumberFormatException expected) {}
        }
        assert JsonMessageFields.available(source).contains("/via_business_bot_id");
        changes.put("/via_business_bot_id", null, JsonOverrides.parse(
                JsonMessageFields.template("/via_business_bot_id"), "5000000000"));
        changes.put("/offline", null, new JsonPrimitive(true));
        source.addProperty("offline", false);
        source.addProperty("out", true);
        source.addProperty("flags", 2);
        changes.put("/out", source.get("out"), new JsonPrimitive(false));
        tree = source.deepCopy();
        JsonMessageFields.prepare(tree, changes);
        assert tree.get("flags").getAsInt() == 0;
        assert tree.get("flags2").getAsInt() == 3;
        assert changes.get("/via_business_bot_id", tree.get("via_business_bot_id")).getAsLong() == 5000000000L;
        assert !JsonMessageFields.available(tree).contains("/via_business_bot_id");
        System.out.println("JSON message tests passed");
    }
}
