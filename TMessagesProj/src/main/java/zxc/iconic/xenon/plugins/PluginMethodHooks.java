package zxc.iconic.xenon.plugins;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/** Host call sites that can be intercepted without modifying ART or decoding native references. */
public final class PluginMethodHooks {
    public static final Object UNCHANGED = new Object();
    public interface Callback {
        Object before(Object receiver, Object[] args);
        Object after(Object receiver, Object result);
    }
    private static final class Entry {
        final String owner;
        final Callback callback;
        Entry(String owner, Callback callback) { this.owner = owner; this.callback = callback; }
    }
    private static final ConcurrentHashMap<String, CopyOnWriteArrayList<Entry>> hooks = new ConcurrentHashMap<>();

    public static boolean supports(String className, String method) {
        if (className.equals("org.telegram.ui.ChatActivity")) {
            return method.equals("didReceivedNotification_messagesDidLoad") || method.equals("didReceivedNotification3")
                    || method.equals("fillMessageMenu") || method.equals("processSelectedOption");
        }
        return className.equals("org.telegram.ui.Components.ChatActivityEnterView") && method.equals("sendMessageInternal")
                || className.equals("org.telegram.ui.Cells.ChatMessageCell") && method.equals("updateButtonState");
    }

    public static Runnable add(String owner, String key, Callback callback) {
        Entry entry = new Entry(owner, callback);
        CopyOnWriteArrayList<Entry> entries = hooks.computeIfAbsent(key, ignored -> new CopyOnWriteArrayList<>());
        entries.add(entry);
        return () -> entries.remove(entry);
    }
    public static void removeOwner(String owner) {
        for (CopyOnWriteArrayList<Entry> entries : hooks.values()) entries.removeIf(entry -> entry.owner.equals(owner));
    }
    public static void clear() { hooks.clear(); }
    public static boolean hasHooks(String key) {
        CopyOnWriteArrayList<Entry> entries = hooks.get(key);
        return entries != null && !entries.isEmpty();
    }

    public static Object invoke(String key, Object receiver, Object[] args, Supplier<Object> original) {
        CopyOnWriteArrayList<Entry> entries = hooks.get(key);
        if (entries == null || entries.isEmpty()) return original.get();
        Entry[] snapshot = entries.toArray(new Entry[0]);
        int entered = 0;
        Object result = null;
        boolean skip = false;
        try {
            for (Entry entry : snapshot) {
                entered++;
                Object override = entry.callback.before(receiver, args);
                if (override != UNCHANGED) {
                    result = override;
                    skip = true;
                    break;
                }
            }
            if (!skip) result = original.get();
        } finally {
            // Restore scoped argument mutations even when the original throws.
            for (int i = entered - 1; i >= 0; i--) {
                Object override = snapshot[i].callback.after(receiver, result);
                if (override != UNCHANGED) result = override;
            }
        }
        return result;
    }
}
