package zxc.iconic.xenon.tlv;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.regex.Pattern;

/** Only scalar replacements are stored. Paths use JSON Pointer escaping. */
final class JsonOverrides {
    private static final Pattern INTEGER = Pattern.compile("-?[0-9]+");
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]+(?:[.][0-9]+)?(?:[eE][+-]?[0-9]+)?");
    private final JsonObject values;

    JsonOverrides(String saved) {
        values = saved == null ? new JsonObject() : JsonParser.parseString(saved).getAsJsonObject();
    }

    static String child(String parent, String key) {
        return parent + "/" + key.replace("~", "~0").replace("/", "~1");
    }

    static boolean integer(JsonElement original) {
        if (!original.isJsonPrimitive() || !original.getAsJsonPrimitive().isNumber()) return false;
        Number n = original.getAsNumber();
        return n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte;
    }

    static JsonPrimitive parse(JsonElement original, String text) {
        if (original.isJsonNull()) {
            if ("true".equals(text) || "false".equals(text)) return new JsonPrimitive(Boolean.parseBoolean(text));
            if (!NUMBER.matcher(text).matches()) return new JsonPrimitive(text);
            if (INTEGER.matcher(text).matches()) return new JsonPrimitive(Long.parseLong(text));
        } else {
            var p = original.getAsJsonPrimitive();
            if (p.isString()) return new JsonPrimitive(text);
            if (p.isBoolean()) {
                if (!"true".equals(text) && !"false".equals(text)) throw new IllegalArgumentException();
                return new JsonPrimitive(Boolean.parseBoolean(text));
            }
            if (integer(original)) {
                if (!INTEGER.matcher(text).matches()) throw new NumberFormatException();
                if (p.getAsNumber() instanceof Long) return new JsonPrimitive(Long.parseLong(text));
                return new JsonPrimitive(Integer.parseInt(text));
            }
        }
        if (!NUMBER.matcher(text).matches()) throw new NumberFormatException();
        double value = Double.parseDouble(text);
        if (!Double.isFinite(value)) throw new NumberFormatException();
        return new JsonPrimitive(value);
    }

    JsonElement get(String path, JsonElement original) {
        var value = values.get(path);
        if (value == null || !value.isJsonPrimitive()) return original;
        if (original.isJsonNull()) return value;
        var p = original.getAsJsonPrimitive();
        var replacement = value.getAsJsonPrimitive();
        if (p.isBoolean() != replacement.isBoolean() || p.isString() != replacement.isString()) return original;
        try {
            return parse(original, replacement.getAsString());
        } catch (IllegalArgumentException ignored) {
            return original;
        }
    }

    void put(String path, JsonElement original, JsonElement replacement) {
        if (replacement == null || original != null && original.equals(replacement)) values.remove(path);
        else values.add(path, replacement);
    }

    void removeChildren(String path) {
        values.entrySet().removeIf(entry -> entry.getKey().startsWith(path + "/"));
    }

    boolean has(String path) {
        return values.has(path);
    }

    String string(String path, String fallback) {
        return get(path, new JsonPrimitive(fallback == null ? "" : fallback)).getAsString();
    }

    int number(String path, int fallback) {
        return get(path, new JsonPrimitive(fallback)).getAsInt();
    }

    boolean bool(String path, boolean fallback) {
        return get(path, new JsonPrimitive(fallback)).getAsBoolean();
    }

    String serialize() {
        return values.size() == 0 ? null : values.toString();
    }
}
