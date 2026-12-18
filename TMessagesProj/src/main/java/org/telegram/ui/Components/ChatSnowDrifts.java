package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.LongSparseArray;
import android.view.View;
import android.view.ViewGroup;

import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.chat.ChatInputViewsContainer;

import java.util.ArrayList;
import java.util.Random;

import zxc.iconic.xenon.NekoConfig;

/** Chat-local simulation. Coordinates are in the fragment, depths and speeds in dp. */
public final class ChatSnowDrifts {
    private static final int CACHE_SIZE = 128;
    private final LongSparseArray<Bank> cache = new LongSparseArray<>();
    private final ArrayList<Bank> visible = new ArrayList<>();
    private final Flake[] debris = new Flake[64];
    private final Random random = new Random();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;
    private long frame, lastTime;
    private float offsetX, offsetY;

    public ChatSnowDrifts(float density) {
        dp = density;
        edge.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < debris.length; i++) debris[i] = new Flake();
    }

    private static final class Bank {
        // Deposits change mass immediately, but the visible contour settles over time.
        final float[] depth, profile;
        float left, top, width, radius, step, inset;
        boolean control;
        long seen;
        Bank(int samples) {
            depth = new float[samples];
            profile = new float[samples];
        }

        void settle(float dt) {
            float blend = 1f - (float) Math.exp(-5f * dt);
            int last = depth.length - 1;
            for (int i = 0; i <= last; i++) {
                float target = (depth[Math.max(0, i - 2)] + 4 * depth[Math.max(0, i - 1)]
                        + 6 * depth[i] + 4 * depth[Math.min(last, i + 1)] + depth[Math.min(last, i + 2)]) / 16f;
                float distance = Math.min(i, last - i) * step;
                float taper = Math.min(width * 0.25f, Math.max(step * 2f, radius * 0.62f));
                float t = Math.min(1f, distance / taper);
                target *= t * t * (3f - 2f * t);
                float change = (target - profile[i]) * blend;
                profile[i] += Math.min(dt * 2.4f, change);
            }
        }

        float base(int i) {
            float x = i * step;
            float dx = Math.max(0, radius - inset - Math.min(x, width - x));
            return top + radius - (float) Math.sqrt(Math.max(0, radius * radius - dx * dx));
        }
    }

    private static final class Flake {
        float x, y, vx, vy, size, life;
        Bank source;
    }

    // Only the animation callback advances time. Wallpaper and glass captures are read-only.
    public void advance(long nanos, float x, float y) {
        offsetX = x;
        offsetY = y;
        float dt = Math.min(0.05f, (nanos - lastTime) * 1e-9f);
        lastTime = nanos;
        for (int k = 0; k < visible.size(); k++) {
            Bank b = visible.get(k);
            float[] h = b.depth;
            for (int i = 0; i < h.length; i++) {
                h[i] = Math.max(0, Math.min(h[i], NekoConfig.snowDepth) - dt * NekoConfig.snowMelt * 0.002f);
                if (!NekoConfig.snowPhysics || h[i] <= 0) continue;
                int next = i < h.length / 2 ? i - 1 : i + 1;
                if (next < 0 || next >= h.length) {
                    if (h[i] > 0.5f) shed(b, i, 0);
                    continue;
                }
                float slope = (b.base(next) - b.base(i)) / b.step;
                if (slope > 0) {
                    float flow = Math.min(h[i], slope * dt * (b.control ? 9 : 5));
                    h[i] -= flow;
                    h[next] += flow;
                }
            }
            b.settle(dt);
        }
        for (Flake f : debris) {
            if (!NekoConfig.snowPhysics) f.life = 0;
            if (f.life <= 0) continue;
            f.life -= dt;
            float prev = f.y;
            f.vy += 420 * dt;
            f.x += f.vx * dp * dt;
            f.y += f.vy * dp * dt;
            if (f.y > prev && hit(f.x, prev, f.y, f.size, f.source)) f.life = 0;
        }
    }

    public boolean land(float x, float from, float to, float size) {
        return hit(x + offsetX, from + offsetY, to + offsetY, size, null);
    }

    private boolean hit(float x, float from, float to, float size, Bank skip) {
        Bank target = null;
        int index = 0;
        for (int k = 0; k < visible.size(); k++) {
            Bank b = visible.get(k);
            if (b == skip || x < b.left || x > b.left + b.width || to < b.top - dp * NekoConfig.snowDepth
                    || from > b.top + b.radius) continue;
            int i = Math.min(b.depth.length - 1, Math.round((x - b.left) / b.step));
            float surface = b.base(i) - b.profile[i] * dp;
            if (from <= surface && surface <= to) {
                target = b;
                index = i;
                to = surface;
            }
        }
        if (target == null) return false;
        float[] h = target.depth;
        // A broad, soft deposit instead of a spike at the nearest sample.
        float spread = (11f + size * 3f + random.nextFloat() * 5f) * dp;
        int reach = (int) Math.ceil(spread / target.step);
        float mass = Math.min(0.85f, size * 0.38f);
        boolean overflow = h[index] + mass > NekoConfig.snowDepth;
        for (int i = Math.max(0, index - reach); i <= Math.min(h.length - 1, index + reach); i++) {
            float distance = (target.left + i * target.step - x) / spread;
            float weight = Math.max(0, 1 - distance * distance);
            h[i] = Math.min(NekoConfig.snowDepth, h[i] + mass * weight * weight);
        }
        if (overflow && NekoConfig.snowPhysics) shed(target, index, 0);
        return true;
    }

    private void shed(Bank b, int i, float impulse) {
        float amount = Math.min(1.5f, b.depth[i]);
        b.depth[i] -= amount;
        for (Flake f : debris) {
            if (f.life > 0) continue;
            f.source = b;
            f.x = b.left + b.step * i;
            f.y = b.base(i) - b.profile[i] * dp;
            f.vx = (i < b.depth.length / 2 ? -1 : 1) * (12 + random.nextFloat() * 36);
            f.vy = Math.max(-180, Math.min(100, impulse)) - random.nextFloat() * 50;
            f.size = amount * 0.65f;
            f.life = 1.4f;
            if ((amount -= 1) <= 0) break;
        }
    }

    private final RectF bounds = new RectF();

    public void messages(Canvas canvas, ViewGroup list, long dialogId) {
        int save = canvas.save();
        canvas.clipRect(list.getX(), list.getY(), list.getX() + list.getWidth(), list.getY() + list.getHeight());
        for (int i = 0; i < list.getChildCount(); i++) {
            if (!(list.getChildAt(i) instanceof ChatMessageCell cell)
                    || cell.getVisibility() != View.VISIBLE || cell.getMessageObject() == null) continue;
            MessageObject msg = cell.getMessageObject();
            long key = ((long) msg.getId() << 2) | (msg.getDialogId() == dialogId ? 0 : 2);
            float alpha = list.getAlpha() * cell.getAlpha();
            if (cell.hasSnowSurface()) {
                float x = list.getX() + cell.getX();
                float y = list.getY() + cell.getY() + cell.getPaddingTop();
                surface(canvas, key, x + cell.getBackgroundDrawableLeft() + 3 * dp,
                        y + cell.getBackgroundDrawableTop(), x + cell.getBackgroundDrawableRight() - 3 * dp,
                        dp * SharedConfig.bubbleRadius, alpha, false);
            }
            ImageReceiver avatar = cell.getAvatarImage();
            if (avatar != null && avatar.getVisible()) {
                float x = list.getX() + avatar.getImageX();
                surface(canvas, key + 1, x, list.getY() + avatar.getImageY(),
                        x + avatar.getImageWidth(), avatar.getImageWidth() / 2, alpha, false);
            }
        }
        canvas.restoreToCount(save);
    }

    public void composer(Canvas canvas, ChatInputViewsContainer input) {
        if (input.getSnowFieldBounds(bounds)) {
            bounds.offset(input.getX(), input.getY());
            control(canvas, 1, bounds, input.getAlpha());
        }
    }

    public void control(Canvas canvas, int index, RectF rect, float alpha) {
        if (rect.isEmpty() || (rect.width() <= 56 * dp && Math.abs(rect.width() - rect.height()) <= 3 * dp)) return;
        surface(canvas, Long.MIN_VALUE + index, rect.left, rect.top, rect.right,
                Math.min(26 * dp, rect.height() / 2), alpha, true);
    }

    public void beginLayout() {
        frame++;
        visible.clear();
    }

    public void surface(Canvas canvas, long key, float left, float top, float right, float radius,
                        float alpha, boolean control) {
        float width = right - left;
        if (width < 8 * dp || alpha <= 0 || top + radius < 0 || top > canvas.getHeight() + dp * 14) return;
        // Restrict both collision and drawing to the flat span when sliding is off.
        // Avatars have no flat span, so keep only the shallow crown of the circle.
        radius = Math.max(0, Math.min(width / 2, radius));
        float inset = 0;
        if (!NekoConfig.snowPhysics) {
            boolean avatar = !control && (key & 1L) != 0;
            inset = avatar ? radius * 0.62f : radius;
            left += inset;
            width -= 2 * inset;
            if (width < 4 * dp) return;
        }
        Bank b = cache.get(key);
        if (b == null) {
            if (cache.size() >= CACHE_SIZE) {
                int oldest = 0;
                for (int i = 1; i < cache.size(); i++) {
                    if (cache.valueAt(i).seen < cache.valueAt(oldest).seen) oldest = i;
                }
                cache.removeAt(oldest);
            }
            b = new Bank(Math.max(5, Math.min(192, 1 + Math.round(width / (3 * dp)))));
            cache.put(key, b);
        }
        if (b.seen == frame) return;
        float dy = (top - b.top) / dp;
        boolean moved = b.seen == frame - 1 && b.seen > 0 && NekoConfig.snowPhysics
                && (Math.abs(dy) > (control ? 2 : 7) || Math.abs(width - b.width) > 4 * dp);
        b.seen = frame;
        b.left = left;
        b.top = top;
        b.width = width;
        b.radius = radius;
        b.inset = inset;
        b.step = width / (b.depth.length - 1);
        b.control = control;
        visible.add(b);
        if (moved) {
            for (int i = 0; i < b.depth.length; i++) {
                if (b.depth[i] > 0.6f && random.nextFloat() < 0.08f) shed(b, i, -dy * 10);
            }
        }
        drawBank(canvas, b, alpha);
    }

    private void drawBank(Canvas canvas, Bank b, float alpha) {
        float[] h = b.profile;
        fill.setColor(0xffe1eeff);
        edge.setColor(0xffffffff);
        int i = 1;
        while (i < h.length - 1) {
            if (h[i] < 0.02f) { i++; continue; }
            int start = i - 1;
            float peak = 0;
            path.rewind();
            path.moveTo(b.left + start * b.step, b.base(start));
            while (i < h.length - 1 && h[i] >= 0.02f) {
                peak = Math.max(peak, h[i]);
                float x = b.left + i * b.step;
                float y = b.base(i) - h[i] * dp;
                path.quadTo(x, y, x + b.step * 0.5f, (y + b.base(i + 1) - h[i + 1] * dp) * 0.5f);
                i++;
            }
            path.lineTo(b.left + i * b.step, b.base(i));
            float opacity = alpha * Math.min(1f, peak / 1.15f);
            edge.setAlpha((int) (185 * opacity));
            edge.setStrokeWidth(dp * Math.min(0.65f, peak));
            canvas.drawPath(path, edge);
            for (int j = i; j >= start; j--) {
                path.lineTo(b.left + j * b.step, b.base(j) + dp * Math.min(0.45f, h[j] * 0.3f));
            }
            path.close();
            fill.setAlpha((int) (238 * opacity));
            canvas.drawPath(path, fill);
        }
    }

    public void drawDebris(Canvas canvas) {
        if (!NekoConfig.snowPhysics) return;
        fill.setColor(0xffffffff);
        for (Flake f : debris) {
            if (f.life <= 0) continue;
            fill.setAlpha((int) (255 * Math.min(1, f.life * 3)));
            canvas.drawCircle(f.x, f.y, dp * f.size, fill);
        }
    }
}
