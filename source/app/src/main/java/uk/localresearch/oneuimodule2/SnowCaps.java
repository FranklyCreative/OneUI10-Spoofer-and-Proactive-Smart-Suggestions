package uk.localresearch.oneuimodule2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import java.util.Random;

/**
 * Small independent patches of snow on visible surfaces. Coordinates are local to
 * the overlay. No changes to a control's layout, drawable, text or touch handling.
 * View references never go into the retained SnowField.
 */
final class SnowCaps implements SnowLandingTargets.Sink,
        ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnScrollChangedListener {
    interface Spill { void drop(float x, float y, float tilt); }

    private static final int MAX_SURFACES = 64;
    private static final int MAX_PATCHES = 26;
    private final SnowLandingTargets targets = new SnowLandingTargets();
    private final Shelf[] shelves = new Shelf[MAX_SURFACES];
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint powder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final ViewGroup root;
    private final View overlay;
    private final float dp;
    private final Rect allowed = new Rect();
    private int count, used;
    private long nextCheck;
    private boolean dirty = true;
    private ViewTreeObserver observer;

    SnowCaps(ViewGroup root, View overlay, int[] ids, boolean night) {
        this.root = root;
        this.overlay = overlay;
        dp = overlay.getResources().getDisplayMetrics().density;
        targets.include(ids);
        shadow.setColor(night ? 0x889da2a9 : 0x8f787b80);
        powder.setColor(night ? 0xf8f3faff : 0xfaffffff);
        for (int i = 0; i < shelves.length; i++) shelves[i] = new Shelf();
    }

    void attach() {
        if (observer != null) return;
        observer = root.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(this);
        observer.addOnScrollChangedListener(this);
        dirty = true;
    }

    void detach() {
        if (observer != null && observer.isAlive()) {
            observer.removeOnGlobalLayoutListener(this);
            observer.removeOnScrollChangedListener(this);
        }
        observer = null;
        clear();
    }

    private void clear() {
        for (int i = 0; i < used; i++) shelves[i].anchor = null;
        count = used = 0;
        dirty = true;
    }

    @Override public void onGlobalLayout() { dirty = true; }
    @Override public void onScrollChanged() { dirty = true; }

    void fit(Rect safe, int clipBottom) {
        if (allowed.left != safe.left || allowed.top != safe.top || allowed.right != safe.right
                || allowed.bottom != clipBottom) {
            allowed.set(safe.left, safe.top, safe.right, clipBottom);
            dirty = true;
        }
    }

    // Android dispatches layout/scroll changes before drawing. Periodically recheck
    // translations, fades and switch track bounds that don't require a new layout.
    void refresh(long now, boolean saver) {
        if (allowed.isEmpty() || (!dirty && now < nextCheck)) return;
        dirty = false;
        nextCheck = now + (saver ? 220 : 110);
        count = 0;
        targets.scan(root, overlay, this);
        for (int i = count; i < used; i++) shelves[i].anchor = null;
        used = count;
    }

    @Override public void target(View anchor, int slot, float left, float top, float right, float radius) {
        if (count >= shelves.length || right - left < 10f * dp || left < allowed.left - 1f
                || right > allowed.right + 1f || top < allowed.top + 5f * dp
                || top + 7f * dp > allowed.bottom) return;
        // A preference can wrap an inner card with exactly the same upper edge.
        for (int i = 0; i < count; i++) {
            Shelf other = shelves[i];
            if (Math.abs(other.top - top) < dp * 2f && Math.abs(other.left - left) < dp * 6f
                    && Math.abs(other.width - (right - left)) < dp * 12f) return;
        }
        int index = count;
        while (index < used && (shelves[index].anchor != anchor || shelves[index].slot != slot)) index++;
        boolean fresh = index == used;
        if (fresh) {
            if (used == shelves.length) index = count;
            else used++;
        }
        Shelf s = shelves[index];
        shelves[index] = shelves[count];
        shelves[count++] = s;
        s.anchor = anchor;
        s.slot = slot;
        s.top = top;
        s.left = left;
        s.width = right - left;
        s.radius = Math.min(radius, s.width * .5f);
        s.inset = Math.max(dp * 1.3f, Math.min(s.width * .31f, s.radius * .45f + dp));
        s.limit = Math.min(MAX_PATCHES, Math.max(1, Math.round(s.width / (dp * 31f))));
        if (fresh) {
            s.size = 0;
            // A little first dust, like the lower bank. Only seed on first binding.
            int seeds = Math.min(5, 1 + (int) (s.width / (dp * 94f)));
            for (int i = 0; i < seeds; i++) {
                float f = s.width <= 20 * dp ? .5f : (i + .21f + random.nextFloat() * .58f) / seeds;
                float u = s.inset + (s.width - s.inset * 2f) * f;
                s.add(u, (1.4f + random.nextFloat() * 1.25f) * dp);
            }
        } else {
            s.size = Math.min(s.size, s.limit);
        }
    }

    // Only downward crossings can settle. The depth layers also pass in front
    // of a proportion of the ledges so the bottom of a long list still gets snow.
    boolean catchFlake(float oldX, float oldY, float x, float y, float radius, int layer, int lottery) {
        if (count == 0 || y <= oldY || lottery >= (layer == 0 ? 74 : layer == 1 ? 210 : 345)) return false;
        if (Math.abs(x - oldX) > allowed.width() * .5f) oldX = x;
        float start = oldY + radius;
        float end = y + radius;
        float best = Float.POSITIVE_INFINITY, hit = 0;
        Shelf winner = null;
        for (int i = 0; i < count; i++) {
            Shelf s = shelves[i];
            if (end < s.top - 6f * dp || start > s.top + s.radius * .3f) continue;
            float t = Math.max(0, Math.min(1, (s.top - start) / (end - start)));
            float u = oldX + (x - oldX) * t - s.left;
            if (u < s.inset || u > s.width - s.inset) continue;
            float plane = s.base(u) - s.heightAt(u);
            if (plane >= start && plane <= end && plane < best && plane < allowed.bottom) {
                best = plane;
                hit = u;
                winner = s;
            }
        }
        return winner != null && winner.add(hit, dp * .92f + radius * .8f);
    }

    float brush(float x, float y, float radiusPx, float strength) {
        float volume = 0;
        for (int i = 0; i < count; i++) {
            Shelf s = shelves[i];
            if (Math.abs(y - s.top) > radiusPx + 7f * dp) continue;
            for (int j = s.size - 1; j >= 0; j--) {
                float u = s.x[j] * s.width;
                float dx = s.left + u - x, dy = s.base(u) - y;
                float distance = dx * dx + dy * dy;
                if (distance >= radiusPx * radiusPx) continue;
                float fraction = 1f - distance / (radiusPx * radiusPx);
                float amount = s.h[j] * Math.min(1f, strength * 2.25f * fraction);
                s.h[j] -= amount;
                volume += amount / dp;
                if (s.h[j] < dp * .85f) s.remove(j);
            }
        }
        return volume;
    }

    void slide(float tilt, Spill spill) {
        if (Math.abs(tilt) < .13f) return;
        for (int i = 0; i < count; i++) {
            Shelf s = shelves[i];
            for (int j = s.size - 1; j >= 0; j--) {
                float u = s.x[j] * s.width + tilt * (dp * .48f + s.h[j] * .25f);
                if (u < s.inset || u > s.width - s.inset) {
                    spill.drop(s.left + u, s.base(u) + dp, tilt);
                    s.remove(j);
                } else {
                    s.x[j] = u / s.width;
                }
            }
        }
    }

    void draw(Canvas canvas) {
        for (int i = 0; i < count; i++) {
            Shelf s = shelves[i];
            for (int j = 0; j < s.size; j++) {
                float u = s.x[j] * s.width, x = s.left + u;
                float y = s.base(u);
                float h = s.h[j], half = Math.min(s.half(h), Math.min(u, s.width - u));
                // Finite, rounded silhouettes. Never clip a long oval to a flat baseline.
                float lean = (j & 1) == 0 ? .18f : -.24f;
                mound(canvas, x, y, h, half, lean, 0f, shadow);
                mound(canvas, x, y, h, half, lean, Math.min(h * .26f, .46f * dp), powder);
            }
        }
    }

    private void mound(Canvas c, float x, float y, float h, float w, float lean, float rim, Paint paint) {
        float base = y + Math.min(h * .18f, dp * .60f) - rim * .58f;
        float peak = x + w * lean;
        c.drawOval(peak - w * .52f + rim, y - h + rim, peak + w * .52f - rim, base, paint);
        c.drawOval(x - w + rim, y - h * (.6f + lean) + rim, x + w * .2f - rim, base, paint);
        c.drawOval(x - w * .1f + rim, y - h * (.6f - lean) + rim, x + w - rim, base, paint);
    }

    int count() { return count; }
    Shelf shelf(int index) { return shelves[index]; }

    final class Shelf {
        View anchor;
        int slot, limit, size;
        float left, top, width, radius, inset;
        final float[] x = new float[MAX_PATCHES]; // relative to width
        final float[] h = new float[MAX_PATCHES]; // pixels

        float base(float u) {
            float offset = radius - Math.min(u, width - u);
            return offset <= 0f ? top : top + radius
                    - (float) Math.sqrt(Math.max(0f, radius * radius - offset * offset));
        }

        float half(float height) { return dp * .65f + height * 1.14f; }

        float heightAt(float u) {
            float result = 0;
            for (int j = 0; j < size; j++) {
                float t = Math.abs(u - x[j] * width) / half(h[j]);
                if (t < 1f) result = Math.max(result, h[j] * (1f - t * t));
            }
            return result;
        }

        boolean add(float u, float height) {
            float limitPx = dp * (width < 42f * dp ? 3.35f : 5.25f);
            // Thicken individual flurries without turning an entire top edge white.
            for (int j = 0; j < size; j++) {
                if (Math.abs(x[j] * width - u) > half(h[j]) + dp * 3.5f) continue;
                if (h[j] >= limitPx - .05f * dp) return false;
                h[j] = Math.min(limitPx, h[j] + height * .47f);
                return true;
            }
            if (size >= limit) return false;
            x[size] = u / width;
            h[size++] = Math.min(limitPx, height);
            return true;
        }

        void remove(int index) {
            size--;
            x[index] = x[size];
            h[index] = h[size];
        }
    }
}
