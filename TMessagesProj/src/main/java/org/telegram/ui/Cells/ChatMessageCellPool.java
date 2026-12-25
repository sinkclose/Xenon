package org.telegram.ui.Cells;

import android.content.Context;
import android.os.Trace;

import org.telegram.messenger.ChatMessageSharedResources;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayDeque;

/**
 * Activity-scoped stock of never-bound message cells. Constructing a screenful
 * during RecyclerView's first layout is expensive even when history is cached.
 */
public final class ChatMessageCellPool {
    private static final int CAPACITY = 20;

    private final Context context;
    private final ArrayDeque<ChatMessageCell> cells = new ArrayDeque<>(CAPACITY);
    private int account = -1;
    private int themeGeneration;
    private ChatMessageSharedResources sharedResources;

    public ChatMessageCellPool(Context context) {
        this.context = context;
    }

    // Called one cell at a time by the idle dialogs screen, on the UI thread.
    public boolean prewarmOne(int currentAccount) {
        prepare(currentAccount);
        if (cells.size() >= CAPACITY) {
            return false;
        }
        Trace.beginSection("Chat.prewarmMessageCell");
        try {
            cells.addLast(new ChatMessageCell(context, currentAccount, true, sharedResources, null));
        } finally {
            Trace.endSection();
        }
        return cells.size() < CAPACITY;
    }

    public ChatMessageCell obtain(Context viewContext, int currentAccount,
            ChatMessageSharedResources resources, Theme.ResourcesProvider provider) {
        if (viewContext == context && account == currentAccount
                && themeGeneration == Theme.getThemeGenerationId()) {
            ChatMessageCell cell = cells.pollFirst();
            if (cell != null) {
                cell.setSharedResources(resources);
                cell.setResourcesProvider(provider);
                return cell;
            }
        }
        return new ChatMessageCell(viewContext, currentAccount, true, resources, provider);
    }

    private void prepare(int currentAccount) {
        int generation = Theme.getThemeGenerationId();
        if (account != currentAccount || themeGeneration != generation || sharedResources == null) {
            clear();
            account = currentAccount;
            themeGeneration = generation;
            sharedResources = new ChatMessageSharedResources(context);
        }
    }

    public void clear() {
        cells.clear();
        account = -1;
        sharedResources = null;
    }
}
