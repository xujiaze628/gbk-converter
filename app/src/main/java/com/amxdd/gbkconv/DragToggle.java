package com.amxdd.gbkconv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;

public class DragToggle extends View {
    public boolean checked = false;
    public Runnable onChange;
    private float knobX = -1;
    private float phase = 0;
    private final Handler handler = new Handler();
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            phase += 0.04f;
            if (phase > 1) phase = 0;
            invalidate();
            handler.postDelayed(this, 50);
        }
    };

    public DragToggle(Context c) {
        super(c);
        handler.post(tick);
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(190, 104);
    }

    @Override protected void onDraw(Canvas canvas) {
        float W = getWidth(), H = getHeight();
        float target = checked ? W - H / 2 - 8 : H / 2 + 8;
        if (knobX < 0) knobX = target;
        knobX += (target - knobX) * 0.25f;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // flowing light outline (ColorOS style)
        LinearGradient g = new LinearGradient(
                W * phase, 0, W * phase + W, H,
                new int[]{0xFF38BDF8, 0xFF818CF8, 0xFFF472B6, 0xFF38BDF8},
                new float[]{0f, 0.4f, 0.7f, 1f}, Shader.TileMode.CLAMP);
        p.setShader(g);
        canvas.drawRoundRect(new RectF(0, 0, W, H), H / 2, H / 2, p);
        p.setShader(null);
        p.setColor(checked ? 0xFF2563EB : 0xFFCBD5E1);
        canvas.drawRoundRect(new RectF(5, 5, W - 5, H - 5), H / 2, H / 2, p);
        // knob
        p.setColor(Color.WHITE);
        p.setShadowLayer(10, 0, 4, 0x55000000);
        canvas.drawCircle(knobX, H / 2, H / 2 - 14, p);
        p.clearShadowLayer();
        if (Math.abs(target - knobX) > 1) invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float W = getWidth(), H = getHeight();
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                knobX = Math.max(H / 2 + 8, Math.min(W - H / 2 - 8, e.getX()));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean now = e.getX() > W / 2;
                if (now != checked) {
                    checked = now;
                    if (onChange != null) onChange.run();
                }
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }
}
