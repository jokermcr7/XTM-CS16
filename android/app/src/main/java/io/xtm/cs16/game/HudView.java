package io.xtm.cs16.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import io.xtm.cs16.core.HudButton;
import io.xtm.cs16.core.HudProfile;
import io.xtm.cs16.core.TouchRouter;

/** Draws a profile. In play mode it feeds the TouchRouter, in edit mode it selects and drags buttons. */
public class HudView extends View {
    public interface EditListener {
        void onSelected(HudButton button);
        void onChanged();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Map<String, Bitmap> images = new HashMap<>();
    private HudProfile profile;
    private TouchRouter router;
    private EditListener editor;
    private HudButton selected;
    private int dragPointer = -1;
    private float dragDx, dragDy;

    public HudView(Context context, HudProfile profile) {
        super(context);
        this.profile = profile;
    }

    /** Play mode. */
    void setRouter(TouchRouter r) { router = r; }

    /** Edit mode. */
    void setEditor(EditListener l) { editor = l; }

    void setProfile(HudProfile p) {
        profile = p;
        selected = null;
        if (router != null) router.setProfile(p);
        invalidate();
    }

    HudButton selected() { return selected; }

    void select(HudButton b) {
        selected = b;
        if (editor != null) editor.onSelected(b);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        if (router != null) router.setSize(w, h);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private static int fade(int color, float alpha) {
        return (color & 0xFFFFFF) | (Math.round((color >>> 24) * Math.max(0, Math.min(1, alpha))) << 24);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (editor != null) {
            paint.reset();
            paint.setColor(0x1855DFFF);
            canvas.drawRect(0, h * .25f, w * profile.moveZone, h, paint);
            paint.setColor(0x12FF8738);
            canvas.drawRect(w * (1 - profile.lookZone), 0, w, h, paint);
        }
        for (HudButton b : profile.buttons) {
            if (!b.visible && editor == null) continue;
            boolean active = router != null && router.isActive(b);
            float alpha = b.alpha * (editor != null ? 1 : profile.opacity) * (b.visible ? 1 : .25f);
            float cx = b.x * w, cy = b.y * h, hw = b.w * h / 2, hh = b.h * h / 2;
            float corner = Math.min(hw, hh) * b.radius;
            canvas.save();
            canvas.rotate(b.rotation, cx, cy);
            rect.set(cx - hw, cy - hh, cx + hw, cy + hh);

            paint.reset();
            paint.setAntiAlias(true);
            if (b.glow > 0) paint.setShadowLayer(dp(b.glow), 0, 0, fade(b.color | 0xFF000000, b.glowIntensity));
            else if (b.shadow > 0) paint.setShadowLayer(dp(b.shadow), 0, dp(b.shadow) / 2, 0xB0000000);
            paint.setColor(fade(active ? b.color : b.bgColor, alpha));
            canvas.drawRoundRect(rect, corner, corner, paint);
            paint.clearShadowLayer();

            Bitmap image = image(b.image);
            if (image != null) {
                paint.setAlpha(Math.round(255 * alpha));
                float pad = Math.min(hw, hh) * b.padding * 2;
                rect.inset(pad, pad);
                canvas.drawBitmap(image, null, rect, paint);
                rect.inset(-pad, -pad);
            }
            if (b.borderWidth > 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(b.borderWidth));
                paint.setColor(fade(b.borderColor, alpha));
                canvas.drawRoundRect(rect, corner, corner, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            drawLabel(canvas, b, cx, cy, hw, hh, alpha);
            if (b == selected) {
                paint.reset();
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(Color.WHITE);
                paint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));
                rect.inset(-dp(4), -dp(4));
                canvas.drawRect(rect, paint);
            }
            canvas.restore();
        }
    }

    private void drawLabel(Canvas canvas, HudButton b, float cx, float cy, float hw, float hh, float alpha) {
        if (b.labelMode.equals("none")) return;
        String text = b.label, icon = b.icon;
        if (b.labelMode.equals("icon") && !icon.isEmpty()) text = icon;
        else if (b.labelMode.equals("both") && !icon.isEmpty()) text = icon + " " + text;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(Typeface.DEFAULT, b.fontWeight, false)
                : b.fontWeight >= 600 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        paint.setTextSize(Math.min(hw, hh) * 2 * b.fontSize);
        float maxWidth = hw * 2 * (1 - b.padding * 2);
        float measured = paint.measureText(text);
        if (measured > maxWidth && measured > 0) paint.setTextSize(paint.getTextSize() * maxWidth / measured);
        paint.setColor(fade(b.textColor, alpha));
        canvas.drawText(text, cx, cy - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private Bitmap image(String name) {
        if (name.isEmpty()) return null;
        if (!images.containsKey(name)) {
            File f = new File(new File(getContext().getFilesDir(), "hud_images"), name);
            images.put(name, BitmapFactory.decodeFile(f.getPath()));
        }
        return images.get(name);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (editor != null) return onEditTouch(e);
        if (router == null) return false;
        long time = SystemClock.uptimeMillis();
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                router.down(e.getPointerId(i), e.getX(i), e.getY(i), time);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int p = 0; p < e.getPointerCount(); p++)
                    router.move(e.getPointerId(p), e.getX(p), e.getY(p), time);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                router.up(e.getPointerId(i), time);
                break;
            case MotionEvent.ACTION_CANCEL:
                router.cancelAll();
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private boolean onEditTouch(MotionEvent e) {
        float w = getWidth(), h = getHeight();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return editDown(e);
            case MotionEvent.ACTION_MOVE: {
                int i = e.findPointerIndex(dragPointer);
                if (i >= 0 && selected != null && !selected.locked) {
                    selected.x = Math.max(0, Math.min(1, (e.getX(i) - dragDx) / w));
                    selected.y = Math.max(0, Math.min(1, (e.getY(i) - dragDy) / h));
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragPointer >= 0 && selected != null) {
                    dragPointer = -1;
                    editor.onChanged();
                    editor.onSelected(selected);
                }
                return true;
            default:
                return true;
        }
    }

    private boolean contains(HudButton b, float x, float y) {
        return TouchRouter.inside(b, x, y, 1f, getWidth(), getHeight());
    }

    private boolean editDown(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        // the current selection keeps priority so an overlapping neighbour is not grabbed by mistake
        HudButton hit = selected != null && contains(selected, x, y) ? selected : null;
        for (int i = profile.buttons.size() - 1; hit == null && i >= 0; i--) {
            if (contains(profile.buttons.get(i), x, y)) hit = profile.buttons.get(i);
        }
        dragPointer = -1;
        if (hit != null) {
            dragPointer = e.getPointerId(0);
            dragDx = x - hit.x * getWidth();
            dragDy = y - hit.y * getHeight();
        }
        if (hit != selected) select(hit);
        return true;
    }
}
