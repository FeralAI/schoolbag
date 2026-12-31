package io.github.seandettmann.schoolbag;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.HashMap;
import java.util.Map;

import io.github.seandettmann.schoolbag.core.Backdrops;
import io.github.seandettmann.schoolbag.core.Hud;
import io.github.seandettmann.schoolbag.core.Ui;

/**
 * The whole bottom screen: the HUD drawn at the mock-ups' 1240 x 1080 points,
 * scaled to fit the screen. What it shows and what touches do is HudPresenter's.
 * (Brightness and sleep are the player's, on the Thor.)
 */
final class HudView extends View {
    final HudPresenter presenter = new HudPresenter() {
        @Override void post(Runnable r) { HudView.this.post(r); }
        @Override void postDelayed(Runnable r, long ms) { HudView.this.postDelayed(r, ms); }
        @Override void removeCallbacks(Runnable r) { HudView.this.removeCallbacks(r); }
        @Override void invalidate() { HudView.this.invalidate(); }
        @Override long uptime() { return SystemClock.uptimeMillis(); }
        @Override void acted() { buzz(false); performClick(); }
        @Override void buzz(boolean strong) { performHapticFeedback(strong ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP); }
        @Override void keepScreenOn(boolean on) { setKeepScreenOn(on); }
        @Override void gammaChanged() { applyCurve(); }
    };
    final Ui ui = presenter.ui;
    final CanvasPainter painter;
    // the floor behind the page, one bitmap per look (only the showing one, the one fading out and the default are kept)
    private final Map<String, Bitmap> floors = new HashMap<>();
    private float floorScale = -1;
    private int floorWidth;
    private final Paint fadePaint = new Paint();

    HudView(Context c) {
        super(c);
        presenter.wordsIn = code -> App.words(c.getAssets(), code);
        painter = new CanvasPainter(c.getAssets());
        // the art decoded while the welcome page shows, not on a run's first frame
        Thread t = new Thread(painter::preload, "schoolbag-art");
        t.setPriority(Thread.MIN_PRIORITY);
        t.setDaemon(true);
        t.start();
    }

    // the game's gamma setting (state.options.gamma): when not 1.0 the finished frame goes through the curve as
    // a GPU RenderEffect on this view (T26, T26b); API 33+ only, below that the frame draws as at gamma 1.0

    /** Puts the game's gamma curve on this view as a GPU effect; below API 33 there is none. */
    private void applyCurve() {
        if (Build.VERSION.SDK_INT < 33) return;
        Curve33.set(this, presenter.gamma.active() ? 1f / presenter.gamma.value() : 0f);
    }

    /** Every API 33 type lives here, so HudView itself loads on API 29. */
    @android.annotation.TargetApi(33)
    private static final class Curve33 {
        private static android.graphics.RuntimeShader shader;

        static void set(View v, float invG) {
            if (invG <= 0f) {
                v.setRenderEffect(null);
                return;
            }
            if (shader == null) {
                shader = new android.graphics.RuntimeShader(
                        "uniform shader content;\n"
                        + "uniform float invG;\n"
                        + "half4 main(float2 xy) {\n"
                        + "    float4 c = float4(content.eval(xy));\n"
                        + "    if (c.a <= 0.0) return half4(c);\n"
                        + "    float3 rgb = pow(clamp(c.rgb / c.a, 0.0, 1.0), float3(invG));\n"
                        + "    return half4(float4(rgb * c.a, c.a));\n"
                        + "}\n");
            }
            shader.setFloatUniform("invG", invG);
            v.setRenderEffect(android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content"));
        }
    }

    // ---- drawing ----

    @Override protected void onDraw(Canvas canvas) {
        long t0 = System.nanoTime();
        long now = System.currentTimeMillis();
        int w = getWidth(), h = getHeight();
        presenter.beginFrame(w, h, now);
        float scale = presenter.scale, x = presenter.ox + presenter.shift[0] * scale, y = presenter.oy + presenter.shift[1] * scale;
        canvas.drawColor(Backdrops.fill(Backdrops.mode(ui)));
        drawFloor(canvas, x + (Hud.left - HudPresenter.MARGIN) * scale, y - HudPresenter.MARGIN * scale, now);
        readBattery(now);
        painter.begin(canvas);
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        Hud.draw(painter, presenter.state, ui, presenter.words, now, false);
        canvas.restore();
        presenter.endFrame(w, h, now, System.nanoTime() - t0, now);
    }

    /** The floor, fading from the last one (both layers at the same origin, never through black). */
    private void drawFloor(Canvas canvas, float fx, float fy, long now) {
        String look = presenter.fade.current(), under = presenter.fade.previous(now);
        if (under != null) {
            canvas.drawBitmap(floor(under), fx, fy, null);
            fadePaint.setAlpha(Math.round(255 * presenter.fade.alpha(now)));
            canvas.drawBitmap(floor(look), fx, fy, fadePaint);
        } else {
            canvas.drawBitmap(floor(look), fx, fy, null);
        }
        // let go of the floors no longer showing
        floors.keySet().removeIf(k -> !k.equals(look) && !k.equals(under));
    }

    /** A key's floor (Backdrops.key), drawn once at the screen's scale. */
    private Bitmap floor(String look) {
        int width = Hud.right - Hud.left;
        if (floorScale != presenter.scale || floorWidth != width) { floors.clear(); floorScale = presenter.scale; floorWidth = width; }
        Bitmap b = floors.get(look);
        if (b == null) {
            int fw = Math.max(1, Math.round((width + 2 * HudPresenter.MARGIN) * presenter.scale));
            int fh = Math.max(1, Math.round((1080 + 2 * HudPresenter.MARGIN) * presenter.scale));
            b = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(presenter.scale, presenter.scale);
            painter.begin(c);
            Backdrops.draw(painter, look, 0, 0, width + 2 * HudPresenter.MARGIN, 1080 + 2 * HudPresenter.MARGIN);
            floors.put(look, b);
        }
        return b;
    }

    private long batteryAt = -1;

    /**
     * T121: the battery on Performance and its Details. The sticky ACTION_BATTERY_CHANGED broadcast (no permission needed) is read
     * when either page opens and about every 10 s while it stays open; nothing is read while both are closed.
     */
    private void readBattery(long now) {
        if (!"perf".equals(ui.settings) && !"details".equals(ui.settings)) { batteryAt = -1; return; }
        if (batteryAt >= 0 && now - batteryAt < 10_000) return;
        batteryAt = now;
        android.content.Intent i = getContext().registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return;
        int level = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), scale = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1);
        ui.batteryPct = level >= 0 && scale > 0 ? Math.round(level * 100f / scale) : -1;
        ui.batteryTenthsC = i.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -1);
    }

    // ---- touch ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                presenter.newTouch();
                finger(HudPresenter.DOWN, e, i);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                finger(HudPresenter.DOWN, e, i);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int f = 0; f < e.getPointerCount(); f++) {
                    for (int k = 0; presenter.draws(e.getPointerId(f)) && k < e.getHistorySize(); k++)
                        presenter.finger(HudPresenter.MOVE, e.getPointerId(f), e.getHistoricalX(f, k), e.getHistoricalY(f, k), e.getHistoricalEventTime(k));
                    finger(HudPresenter.MOVE, e, f);
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
                finger(HudPresenter.UP, e, i);
                break;
            case MotionEvent.ACTION_CANCEL:
                finger(HudPresenter.CANCEL, e, i);
                break;
        }
        return true;
    }

    // T155: by finger, not by place in the event
    private void finger(int type, MotionEvent e, int i) { presenter.finger(type, e.getPointerId(i), e.getX(i), e.getY(i), e.getEventTime()); }

    @Override public boolean performClick() { return super.performClick(); }
}
