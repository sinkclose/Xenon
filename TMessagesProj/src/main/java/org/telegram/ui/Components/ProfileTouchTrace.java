package org.telegram.ui.Components;

import android.os.SystemClock;
import android.view.MotionEvent;

import java.util.ArrayDeque;

/** Opt-in, main-thread-only diagnostics. Never keep events, coordinates or account data. */
public final class ProfileTouchTrace {
    private static final ArrayDeque<StringBuilder> gestures = new ArrayDeque<>();
    private static long deadline;
    private static long downTime = -1;
    private static boolean moved;
    private static int layouts;

    private ProfileTouchTrace() {}

    public static void start() {
        clear();
        deadline = SystemClock.elapsedRealtime() + 300_000L;
    }

    public static void clear() {
        deadline = 0;
        gestures.clear();
        downTime = -1;
    }

    public static boolean active() {
        if (deadline != 0 && SystemClock.elapsedRealtime() >= deadline) deadline = 0;
        return deadline != 0;
    }

    public static String report() {
        StringBuilder out = new StringBuilder();
        for (StringBuilder gesture : gestures) out.append(gesture).append('\n');
        return out.toString();
    }

    public static void begin(MotionEvent event) {
        if (!active() || event.getActionMasked() != MotionEvent.ACTION_DOWN
                || downTime == event.getDownTime()) return;
        downTime = event.getDownTime();
        moved = false;
        layouts = 0;
        if (gestures.size() == 16) gestures.removeFirst();
        gestures.addLast(new StringBuilder("lag=").append(SystemClock.uptimeMillis() - event.getEventTime()));
    }

    public static void stage(MotionEvent event, String layer) {
        if (!active() || event.getDownTime() != downTime) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) mark(layer + "+");
        else if (action == MotionEvent.ACTION_CANCEL) mark(layer + "!");
        else if (action == MotionEvent.ACTION_UP) {
            mark(layer + "-");
            if ("profile".equals(layer)) {
                mark("lagUp=" + (SystemClock.uptimeMillis() - event.getEventTime()));
                mark("duration=" + (event.getEventTime() - downTime));
                mark("layouts=" + layouts);
            }
        } else if (action == MotionEvent.ACTION_MOVE && !moved) {
            moved = true;
            mark("move");
        }
    }

    static void layout() {
        if (active()) layouts++;
    }

    public static void mark(String state) {
        if (!active() || gestures.isEmpty()) return;
        StringBuilder line = gestures.peekLast();
        if (line.length() < 180) line.append(' ').append(state);
    }
}
