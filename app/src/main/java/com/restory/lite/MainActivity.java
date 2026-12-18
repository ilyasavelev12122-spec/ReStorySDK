package com.restory.lite;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(new GameView(this));
    }
}

class GameView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final int ST_BACK_COVER_DRAG = 0;
    private static final int ST_BOARD_DRAG = 1;
    private static final int ST_BOARD_SCREW = 2;
    private static final int ST_SOLDER = 3;
    private static final int ST_FLASH = 4;
    private static final int ST_BATTERY_DRAG = 5;
    private static final int ST_WIRES = 6;
    private static final int ST_SCREEN_DRAG = 7;
    private static final int ST_SCREEN_CABLE = 8;
    private static final int ST_BUTTONS = 9;
    private static final int ST_TOP_COVER_DRAG = 10;
    private static final int ST_TOP_COVER_LATCH = 11;
    private static final int ST_DONE = 12;

    static class DragPart {
        String id, name;
        float x, y, w, h;
        boolean placed;
        DragPart(String id, String name, float w, float h) {
            this.id = id; this.name = name; this.w = w; this.h = h;
        }
    }

    static class WirePair {
        float ax, ay, bx, by;
        int color;
        boolean done;
        WirePair(float ax, float ay, float bx, float by, int color) {
            this.ax = ax; this.ay = ay; this.bx = bx; this.by = by; this.color = color;
        }
    }

    private int stage = ST_BACK_COVER_DRAG;
    private final List<DragPart> parts = new ArrayList<>();
    private int dragIndex = -1;
    private float dragDx, dragDy;

    private int screwsDone = 0;
    private final int screwCount = 4;
    private int solderDone = 0;
    private final int solderCount = 4;
    private int flashProgress = 0;
    private final int flashNeed = 8;
    private final List<Character> flashSymbols = new ArrayList<>();
    private int flashTargetIndex = -1;
    private int wireDone = 0;
    private final int wireCount = 3;
    private final List<WirePair> wires = new ArrayList<>();
    private int activeWire = -1;
    private float curX, curY;
    private boolean cableConnected = false;
    private int latchesDone = 0;
    private final int latchCount = 2;
    private final Random rnd = new Random();

    private final RectF caseRect = new RectF();
    private final RectF panelRect = new RectF();
    private final RectF tableRect = new RectF();
    private final List<float[]> screwPoints = new ArrayList<>();
    private final List<float[]> solderPoints = new ArrayList<>();
    private final List<float[]> latchPoints = new ArrayList<>();

    private float camToMonitor = 0f;

    public GameView(Context ctx) {
        super(ctx);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(5f);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        shadow.setStyle(Paint.Style.FILL);

        parts.add(new DragPart("back", "ЗАДНЯЯ КРЫШКА", 150f, 80f));
        parts.add(new DragPart("board", "ПЛАТА", 140f, 80f));
        parts.add(new DragPart("battery", "БАТАРЕЯ", 100f, 44f));
        parts.add(new DragPart("screen", "ЭКРАН", 140f, 80f));
        parts.add(new DragPart("cross", "D-PAD", 56f, 56f));
        parts.add(new DragPart("stick", "СТИК", 46f, 46f));
        parts.add(new DragPart("trigger1", "L", 54f, 30f));
        parts.add(new DragPart("trigger2", "R", 54f, 30f));
        parts.add(new DragPart("cross2", "КНОПКИ", 56f, 56f));
        parts.add(new DragPart("top", "КРЫШКА", 170f, 76f));
    }

    private boolean isDragStage(int s) {
        return s == ST_BACK_COVER_DRAG || s == ST_BOARD_DRAG || s == ST_BATTERY_DRAG
                || s == ST_SCREEN_DRAG || s == ST_BUTTONS || s == ST_TOP_COVER_DRAG;
    }

    private List<String> currentDragIds(int s) {
        List<String> r = new ArrayList<>();
        if (s == ST_BACK_COVER_DRAG) r.add("back");
        else if (s == ST_BOARD_DRAG) r.add("board");
        else if (s == ST_BATTERY_DRAG) r.add("battery");
        else if (s == ST_SCREEN_DRAG) r.add("screen");
        else if (s == ST_BUTTONS) {
            r.add("cross"); r.add("stick"); r.add("trigger1"); r.add("trigger2"); r.add("cross2");
        } else if (s == ST_TOP_COVER_DRAG) r.add("top");
        return r;
    }

    private String hintText() {
        if (stage == ST_BACK_COVER_DRAG) return "1. Перетащи ЗАДНЮЮ КРЫШКУ на консоль";
        if (stage == ST_BOARD_DRAG) return "2. Установи ПЛАТУ в корпус";
        if (stage == ST_BOARD_SCREW) return "2. Прикрути плату: тапай винты (" + screwsDone + "/" + screwCount + ")";
        if (stage == ST_SOLDER) return "3. Паяй: веди пальцем по контактам (" + solderDone + "/" + solderCount + ")";
        if (stage == ST_FLASH) return "4. Прошивка: жми подсвеченные символы (" + flashProgress + "/" + flashNeed + ")";
        if (stage == ST_BATTERY_DRAG) return "5. Поставь БАТАРЕЮ";
        if (stage == ST_WIRES) return "6. Соедини провода (" + wireDone + "/" + wireCount + ")";
        if (stage == ST_SCREEN_DRAG) return "7. Установи ЭКРАН";
        if (stage == ST_SCREEN_CABLE) return "7. Соедини шлейф экрана с платой";
        if (stage == ST_BUTTONS) return "8. Установи кнопки (D-pad, стик, L/R, кнопки)";
        if (stage == ST_TOP_COVER_DRAG) return "9. Поставь верхнюю КРЫШКУ";
        if (stage == ST_TOP_COVER_LATCH) return "9. Закрепи крышку: тапни защёлки (" + latchesDone + "/" + latchCount + ")";
        return "Готово! PortableStation собрана";
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelRect.set(w * 0.70f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.66f, w, h);
        caseRect.set(w * 0.05f, h * 0.14f, w * 0.68f, h * 0.60f);
        layoutParts();
        layoutMinis();
    }

    private void layoutParts() {
        float w = getWidth(), h = getHeight();
        List<String> ids = currentDragIds(stage);
        float startY = h * 0.17f, gap = h * 0.11f;
        int idx = 0;
        for (DragPart p : parts) {
            if (!p.placed && ids.contains(p.id)) {
                p.x = w * 0.72f;
                p.y = startY + idx * gap;
                idx++;
            }
        }
    }

    private void layoutMinis() {
        screwPoints.clear(); solderPoints.clear(); latchPoints.clear(); wires.clear();
        RectF c = caseRect;
        float bw = c.width() * 0.55f, bh = c.height() * 0.40f;
        float bx = c.centerX() - bw / 2f, by = c.centerY() - bh / 2f;

        screwPoints.add(new float[]{bx + 20f, by + 20f});
        screwPoints.add(new float[]{bx + bw - 20f, by + 20f});
        screwPoints.add(new float[]{bx + 20f, by + bh - 20f});
        screwPoints.add(new float[]{bx + bw - 20f, by + bh - 20f});

        float step = (bw - 80f) / (float)(solderCount - 1);
        for (int i = 0; i < solderCount; i++) {
            solderPoints.add(new float[]{bx + 40f + i * step, by + bh * 0.7f});
        }

        latchPoints.add(new float[]{c.left + c.width() * 0.2f, c.top + c.height() * 0.35f});
        latchPoints.add(new float[]{c.left + c.width() * 0.8f, c.top + c.height() * 0.35f});

        int[] colors = {Color.rgb(220,70,70), Color.rgb(70,170,220), Color.rgb(230,200,70)};
        for (int i = 0; i < wireCount; i++) {
            float ax = c.left + c.width() * (0.25f + rnd.nextFloat() * 0.5f);
            float ay = c.top + c.height() * (0.55f + rnd.nextFloat() * 0.3f);
            float bx2 = c.left + c.width() * (0.25f + rnd.nextFloat() * 0.5f);
            float by2 = c.top + c.height() * (0.55f + rnd.nextFloat() * 0.3f);
            wires.add(new WirePair(ax, ay, bx2, by2, colors[i]));
        }
        generateFlashGrid();
    }

    private void generateFlashGrid() {
        flashSymbols.clear();
        String chars = "ABCDEF0123456789";
        for (int i = 0; i < 12; i++) {
            flashSymbols.add(chars.charAt(rnd.nextInt(chars.length())));
        }
        flashTargetIndex = rnd.nextInt(flashSymbols.size());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();

        if (stage == ST_FLASH && camToMonitor < 1f) {
            camToMonitor += 0.04f;
            if (camToMonitor > 1f) camToMonitor = 1f;
            postInvalidateOnAnimation();
        } else if (stage != ST_FLASH && camToMonitor > 0f) {
            camToMonitor -= 0.04f;
            if (camToMonitor < 0f) camToMonitor = 0f;
            postInvalidateOnAnimation();
        }

        canvas.drawColor(Color.rgb(14, 16, 22));

        paint.setColor(Color.rgb(52, 42, 32));
        canvas.drawRect(tableRect, paint);
        paint.setColor(Color.rgb(70, 56, 42));
        canvas.drawRect(0f, h * 0.66f, w, h * 0.68f, paint);
        shadow.setColor(Color.argb(70, 0, 0, 0));
        canvas.drawRect(0f, h * 0.68f, w, h * 0.70f, shadow);

        paint.setColor(Color.rgb(24, 27, 35));
        canvas.drawRect(0f, 0f, w * 0.69f, h * 0.66f, paint);

        paint.setColor(Color.rgb(32, 36, 48));
        canvas.drawRect(panelRect, paint);
        paint.setColor(Color.rgb(50, 56, 74));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 4f, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.055f);
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.07f, paint);
        canvas.drawText("СТОЛ", 18f, h * 0.95f, paint);

        paint.setColor(Color.argb(35, 120, 180, 255));
        canvas.drawRect(10f, h * 0.045f, w * 0.68f, h * 0.10f, paint);
        paint.setColor(Color.rgb(190, 200, 220));
        paint.setTextSize(h * 0.038f);
        canvas.drawText(hintText(), 18f, h * 0.08f, paint);

        drawConsoleBody(canvas, caseRect);

        for (DragPart p : parts) if (p.placed) drawPlaced(canvas, p);

        if (stage == ST_BOARD_SCREW) drawScrews(canvas);
        else if (stage == ST_SOLDER) drawSolder(canvas);
        else if (stage == ST_WIRES) drawWires(canvas);
        else if (stage == ST_SCREEN_CABLE) drawCable(canvas);
        else if (stage == ST_TOP_COVER_LATCH) drawLatches(canvas);

        List<String> ids = currentDragIds(stage);
        for (DragPart p : parts) if (!p.placed && ids.contains(p.id)) drawDraggable(canvas, p);

        if (camToMonitor > 0.01f) drawFlashOverlay(canvas, w, h, camToMonitor);
    }

    private void drawConsoleBody(Canvas canvas, RectF r) {
        shadow.setColor(Color.argb(100, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 8f, r.top + 10f, r.right + 8f, r.bottom + 10f), 30f, 30f, shadow);

        Path p = new Path();
        p.addRoundRect(new RectF(r.left + r.width() * 0.10f, r.top + r.height() * 0.08f, r.right - r.width() * 0.10f, r.bottom - r.height() * 0.08f), 40f, 40f, Path.Direction.CW);
        p.addRoundRect(new RectF(r.left, r.top + r.height() * 0.15f, r.left + r.width() * 0.18f, r.bottom - r.height() * 0.15f), 30f, 30f, Path.Direction.CW);
        p.addRoundRect(new RectF(r.right - r.width() * 0.18f, r.top + r.height() * 0.15f, r.right, r.bottom - r.height() * 0.15f), 30f, 30f, Path.Direction.CW);
        paint.setColor(Color.rgb(28, 30, 36));
        canvas.drawPath(p, paint);

        RectF inner = new RectF(r.left + r.width() * 0.05f, r.top + r.height() * 0.10f, r.right - r.width() * 0.05f, r.bottom - r.height() * 0.10f);
        paint.setColor(Color.rgb(42, 45, 53));
        canvas.drawRoundRect(inner, 30f, 30f, paint);

        paint.setColor(Color.rgb(70, 74, 86));
        canvas.drawRoundRect(new RectF(inner.left + 10f, inner.top + 6f, inner.right - 10f, inner.top + 16f), 6f, 6f, paint);
        paint.setColor(Color.argb(40, 255, 255, 255));
        canvas.drawRoundRect(new RectF(inner.left + 20f, inner.top + 18f, inner.right - 20f, inner.top + 24f), 4f, 4f, paint);
    }

    private void drawPlaced(Canvas canvas, DragPart p) {
        RectF c = caseRect;
        float cx = c.centerX(), cy = c.centerY();
        float bw = c.width() * 0.55f, bh = c.height() * 0.40f;

        if (p.id.equals("back")) {
            paint.setColor(Color.rgb(38, 41, 49));
            canvas.drawRoundRect(new RectF(cx - bw/2, cy - bh/2, cx + bw/2, cy + bh/2), 10f, 10f, paint);
            paint.setColor(Color.rgb(70, 74, 86));
            canvas.drawRoundRect(new RectF(cx - bw/2 + 8f, cy - bh/2 + 8f, cx + bw/2 - 8f, cy + bh/2 - 8f), 8f, 8f, stroke);
        } else if (p.id.equals("board")) {
            RectF br = new RectF(cx - bw*0.42f, cy - bh*0.30f, cx + bw*0.42f, cy + bh*0.30f);
            paint.setColor(Color.rgb(22, 90, 45));
            canvas.drawRoundRect(br, 6f, 6f, paint);
            paint.setColor(Color.rgb(190, 190, 80));
            canvas.drawRect(br.left + 12f, br.top + 10f, br.left + 36f, br.top + 34f, paint);
            canvas.drawRect(br.right - 36f, br.top + 10f, br.right - 12f, br.top + 34f, paint);
            paint.setColor(Color.rgb(80, 80, 90));
            canvas.drawCircle(br.centerX(), br.bottom - 12f, 8f, paint);
        } else if (p.id.equals("battery")) {
            RectF br = new RectF(cx - bw*0.35f, cy + bh*0.35f, cx + bw*0.35f, cy + bh*0.55f);
            paint.setColor(Color.rgb(36, 36, 110));
            canvas.drawRoundRect(br, 6f, 6f, paint);
            paint.setColor(Color.rgb(210, 210, 210));
            canvas.drawRect(br.right, br.centerY() - 6f, br.right + 8f, br.centerY() + 6f, paint);
        } else if (p.id.equals("screen")) {
            RectF sr = new RectF(cx - bw*0.55f, cy - bh*0.50f, cx + bw*0.55f, cy + bh*0.50f);
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(sr, 8f, 8f, paint);
            paint.setColor(Color.rgb(70, 100, 130));
            canvas.drawRoundRect(new RectF(sr.left + 6f, sr.top + 6f, sr.right - 6f, sr.bottom - 6f), 6f, 6f, stroke);
        } else if (p.id.equals("cross")) {
            drawDpad(canvas, cx - bw*0.55f, cy - bh*0.10f);
        } else if (p.id.equals("cross2")) {
            drawFaceButtons(canvas, cx + bw*0.55f, cy - bh*0.10f);
        } else if (p.id.equals("stick")) {
            float x = cx - bw*0.55f, y = cy + bh*0.55f;
            paint.setColor(Color.rgb(28, 28, 34));
            canvas.drawCircle(x, y, 18f, paint);
            paint.setColor(Color.rgb(80, 80, 95));
            canvas.drawCircle(x, y, 8f, paint);
        } else if (p.id.equals("trigger1")) {
            paint.setColor(Color.rgb(55, 59, 72));
            canvas.drawRoundRect(new RectF(c.left + c.width()*0.16f, c.top + 6f, c.left + c.width()*0.28f, c.top + 26f), 6f, 6f, paint);
        } else if (p.id.equals("trigger2")) {
            paint.setColor(Color.rgb(55, 59, 72));
            canvas.drawRoundRect(new RectF(c.right - c.width()*0.28f, c.top + 6f, c.right - c.width()*0.16f, c.top + 26f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            paint.setColor(Color.rgb(44, 47, 56));
            canvas.drawRoundRect(new RectF(cx - bw*0.55f, cy - bh*0.55f, cx + bw*0.55f, cy + bh*0.55f), 12f, 12f, paint);
            paint.setColor(Color.rgb(90, 94, 110));
            canvas.drawRoundRect(new RectF(cx - bw*0.55f + 8f, cy - bh*0.55f + 8f, cx + bw*0.55f - 8f, cy + bh*0.55f - 8f), 10f, 10f, stroke);
        }
    }

    private void drawDpad(Canvas canvas, float cx, float cy) {
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - 22f, cy - 22f, cx + 22f, cy + 22f), 6f, 6f, paint);
        paint.setColor(Color.rgb(95, 95, 108));
        canvas.drawRect(cx - 8f, cy - 18f, cx + 8f, cy + 18f, paint);
        canvas.drawRect(cx - 18f, cy - 8f, cx + 18f, cy + 8f, paint);
    }

    private void drawFaceButtons(Canvas canvas, float cx, float cy) {
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - 22f, cy - 22f, cx + 22f, cy + 22f), 6f, 6f, paint);
        paint.setColor(Color.rgb(120, 120, 140));
        canvas.drawCircle(cx, cy - 12f, 6f, paint);
        canvas.drawCircle(cx, cy + 12f, 6f, paint);
        canvas.drawCircle(cx - 12f, cy, 6f, paint);
        canvas.drawCircle(cx + 12f, cy, 6f, paint);
    }

    private void drawDraggable(Canvas canvas, DragPart p) {
        RectF r = new RectF(p.x, p.y, p.x + p.w, p.y + p.h);
        shadow.setColor(Color.argb(80, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f), 8f, 8f, shadow);
        paint.setColor(Color.rgb(45, 50, 64));
        canvas.drawRoundRect(r, 8f, 8f, paint);
        if (p.id.equals("back")) {
            paint.setColor(Color.rgb(42, 45, 54));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 6f, 6f, paint);
            paint.setColor(Color.rgb(75, 79, 94));
            canvas.drawRoundRect(new RectF(r.left + 10f, r.top + 10f, r.right - 10f, r.bottom - 10f), 4f, 4f, stroke);
        } else if (p.id.equals("board")) {
            paint.setColor(Color.rgb(22, 90, 45));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 4f, 4f, paint);
            paint.setColor(Color.rgb(190, 190, 80));
            canvas.drawRect(r.left + 12f, r.top + 12f, r.left + 30f, r.top + 30f, paint);
        } else if (p.id.equals("battery")) {
            paint.setColor(Color.rgb(36, 36, 110));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 4f, 4f, paint);
        } else if (p.id.equals("screen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(70, 100, 130));
            canvas.drawRoundRect(new RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f), 4f, 4f, stroke);
        } else if (p.id.equals("cross")) {
            drawDpad(canvas, r.centerX(), r.centerY());
        } else if (p.id.equals("cross2")) {
            drawFaceButtons(canvas, r.centerX(), r.centerY());
        } else if (p.id.equals("stick")) {
            paint.setColor(Color.rgb(28, 28, 34));
            canvas.drawCircle(r.centerX(), r.centerY(), 20f, paint);
        } else if (p.id.equals("trigger1") || p.id.equals("trigger2")) {
            paint.setColor(Color.rgb(55, 59, 72));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            paint.setColor(Color.rgb(44, 47, 56));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 8f, 8f, paint);
            paint.setColor(Color.rgb(90, 94, 110));
            canvas.drawRoundRect(new RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f), 6f, 6f, stroke);
        }
        paint.setColor(Color.WHITE);
        paint.setTextSize(14f);
        canvas.drawText(p.name, r.left, r.top - 6f, paint);
    }

    private void drawScrews(Canvas canvas) {
        for (int i = 0; i < screwPoints.size(); i++) {
            float x = screwPoints.get(i)[0], y = screwPoints.get(i)[1];
            paint.setColor(i < screwsDone ? Color.rgb(35,35,42) : Color.rgb(200,200,215));
            canvas.drawCircle(x, y, 14f, paint);
            if (i >= screwsDone) {
                paint.setColor(Color.rgb(70,70,85));
                canvas.drawLine(x - 7f, y, x + 7f, y, stroke);
                canvas.drawLine(x, y - 7f, x, y + 7f, stroke);
            }
        }
    }

    private void drawSolder(Canvas canvas) {
        for (int i = 0; i < solderPoints.size(); i++) {
            float x = solderPoints.get(i)[0], y = solderPoints.get(i)[1];
            paint.setColor(i < solderDone ? Color.rgb(230,190,70) : Color.rgb(120,124,138));
            canvas.drawCircle(x, y, 9f, paint);
        }
    }

    private void drawWires(Canvas canvas) {
        for (WirePair w : wires) {
            if (w.done) {
                paint.setColor(w.color);
                canvas.drawLine(w.ax, w.ay, w.bx, w.by, stroke);
            }
            paint.setColor(Color.rgb(210,210,220));
            canvas.drawCircle(w.ax, w.ay, 8f, paint);
            canvas.drawCircle(w.bx, w.by, 8f, paint);
        }
        if (activeWire >= 0) {
            WirePair w = wires.get(activeWire);
            paint.setColor(w.color);
            canvas.drawLine(w.ax, w.ay, curX, curY, stroke);
        }
    }

    private void drawCable(Canvas canvas) {
        RectF c = caseRect;
        float ax = c.centerX() - c.width() * 0.25f;
        float ay = c.centerY() + c.height() * 0.10f;
        float bx = c.centerX() + c.width() * 0.20f;
        float by = c.centerY() - c.height() * 0.10f;
        paint.setColor(Color.rgb(210,210,220));
        canvas.drawCircle(ax, ay, 9f, paint);
        canvas.drawCircle(bx, by, 9f, paint);
        if (cableConnected) {
            paint.setColor(Color.rgb(80,170,220));
            canvas.drawLine(ax, ay, bx, by, stroke);
        }
    }

    private void drawLatches(Canvas canvas) {
        for (int i = 0; i < latchPoints.size(); i++) {
            float x = latchPoints.get(i)[0], y = latchPoints.get(i)[1];
            paint.setColor(i < latchesDone ? Color.rgb(80,200,110) : Color.rgb(220,170,60));
            canvas.drawCircle(x, y, 14f, paint);
        }
    }

    private void drawFlashOverlay(Canvas canvas, float w, float h, float t) {
        int alpha = (int)(t * 255);
        paint.setColor(Color.argb((int)(alpha * 0.55f), 0, 0, 0));
        canvas.drawRect(0f, 0f, w, h, paint);

        float winW = w * 0.62f, winH = h * 0.70f;
        float left = (w - winW) / 2f;
        float top = (h - winH) / 2f + (1f - t) * h * 0.3f;
        float right = left + winW, bottom = top + winH;

        paint.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(left + 8f, top + 10f, right + 8f, bottom + 10f), 12f, 12f, paint);

        paint.setColor(Color.rgb(30,80,140));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 12f, 12f, paint);
        paint.setColor(Color.rgb(160,205,245));
        canvas.drawRoundRect(new RectF(left + 4f, top + 4f, right - 4f, bottom - 4f), 10f, 10f, stroke);

        paint.setColor(Color.rgb(50,110,180));
        canvas.drawRoundRect(new RectF(left + 8f, top + 8f, right - 8f, top + h * 0.11f), 8f, 8f, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.05f);
        canvas.drawText("PortableStation Flash Utility — Windows 7", left + 24f, top + h * 0.085f, paint);

        RectF client = new RectF(left + 12f, top + h * 0.13f, right - 12f, bottom - 12f);
        paint.setColor(Color.rgb(245,248,252));
        canvas.drawRoundRect(client, 8f, 8f, paint);

        int cols = 4, rows = 3;
        float cw = client.width() * 0.16f, ch = client.height() * 0.16f;
        float startX = client.centerX() - (cols * cw) / 2f;
        float startY = client.centerY() - (rows * ch) / 2f - client.height() * 0.08f;

        for (int i = 0; i < flashSymbols.size(); i++) {
            int row = i / cols, col = i % cols;
            float x = startX + col * cw, y = startY + row * ch;
            RectF r = new RectF(x + 4f, y + 4f, x + cw - 4f, y + ch - 4f);
            paint.setColor(i == flashTargetIndex ? Color.rgb(110,170,240) : Color.rgb(225,232,242));
            canvas.drawRoundRect(r, 8f, 8f, paint);
            paint.setColor(Color.rgb(30,50,90));
            paint.setTextSize(ch * 0.45f);
            canvas.drawText(String.valueOf(flashSymbols.get(i)), x + cw / 2f - 8f, y + ch / 2f + 6f, paint);
        }

        float pbLeft = client.left + client.width() * 0.12f;
        float pbRight = client.right - client.width() * 0.12f;
        float pbTop = client.bottom - client.height() * 0.16f;
        float pbBottom = pbTop + client.height() * 0.06f;
        paint.setColor(Color.rgb(200,210,225));
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbRight, pbBottom), 6f, 6f, paint);
        paint.setColor(Color.rgb(60,150,70));
        float fillW = (pbRight - pbLeft) * ((float)flashProgress / (float)flashNeed);
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbLeft + fillW, pbBottom), 6f, 6f, paint);

        paint.setColor(Color.rgb(40,60,90));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("Прошивка: " + flashProgress + "/" + flashNeed, pbLeft, pbTop - 10f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        curX = x; curY = y;
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            if (isDragStage(stage)) {
                List<String> ids = currentDragIds(stage);
                for (int i = parts.size() - 1; i >= 0; i--) {
                    DragPart p = parts.get(i);
                    if (p.placed || !ids.contains(p.id)) continue;
                    if (x >= p.x && x <= p.x + p.w && y >= p.y && y <= p.y + p.h) {
                        dragIndex = i;
                        dragDx = x - p.x;
                        dragDy = y - p.y;
                        break;
                    }
                }
            } else {
                handleMiniDown(x, y);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (dragIndex >= 0) {
                DragPart p = parts.get(dragIndex);
                p.x = x - dragDx;
                p.y = y - dragDy;
                invalidate();
            } else {
                handleMiniMove(x, y);
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (dragIndex >= 0) {
                tryPlace(parts.get(dragIndex));
                dragIndex = -1;
            } else {
                activeWire = -1;
                invalidate();
            }
        }
        return true;
    }

    private void handleMiniDown(float x, float y) {
        if (stage == ST_BOARD_SCREW) {
            for (int i = 0; i < screwPoints.size(); i++) {
                if (i < screwsDone) continue;
                float sx = screwPoints.get(i)[0], sy = screwPoints.get(i)[1];
                if (Math.hypot(x - sx, y - sy) < 26f) {
                    screwsDone++;
                    if (screwsDone >= screwCount) stage = ST_SOLDER;
                    invalidate();
                }
            }
        } else if (stage == ST_FLASH) {
            float w = getWidth(), h = getHeight();
            float winW = w * 0.62f, winH = h * 0.70f;
            float left = (w - winW) / 2f, top = (h - winH) / 2f;
            float right = left + winW, bottom = top + winH;
            RectF client = new RectF(left + 12f, top + h * 0.13f, right - 12f, bottom - 12f);
            int cols = 4, rows = 3;
            float cw = client.width() * 0.16f, ch = client.height() * 0.16f;
            float startX = client.centerX() - (cols * cw) / 2f;
            float startY = client.centerY() - (rows * ch) / 2f - client.height() * 0.08f;
            int col = (int)((x - startX) / cw);
            int row = (int)((y - startY) / ch);
            if (col >= 0 && col < cols && row >= 0 && row < rows) {
                int idx = row * cols + col;
                if (idx == flashTargetIndex) {
                    flashProgress++;
                    if (flashProgress >= flashNeed) {
                        stage = ST_BATTERY_DRAG;
                    } else {
                        generateFlashGrid();
                    }
                    invalidate();
                }
            }
        } else if (stage == ST_SCREEN_CABLE) {
            RectF c = caseRect;
            float ax = c.centerX() - c.width() * 0.25f;
            float ay = c.centerY() + c.height() * 0.10f;
            if (Math.hypot(x - ax, y - ay) < 28f) {
                cableConnected = true;
                stage = ST_BUTTONS;
                invalidate();
            }
        } else if (stage == ST_TOP_COVER_LATCH) {
            for (int i = 0; i < latchPoints.size(); i++) {
                if (i < latchesDone) continue;
                float lx = latchPoints.get(i)[0], ly = latchPoints.get(i)[1];
                if (Math.hypot(x - lx, y - ly) < 28f) {
                    latchesDone++;
                    if (latchesDone >= latchCount) stage = ST_DONE;
                    invalidate();
                }
            }
        } else if (stage == ST_WIRES) {
            for (int i = 0; i < wires.size(); i++) {
                WirePair w = wires.get(i);
                if (w.done) continue;
                if (Math.hypot(x - w.ax, y - w.ay) < 28f) {
                    activeWire = i;
                    break;
                }
            }
        }
    }

    private void handleMiniMove(float x, float y) {
        if (stage == ST_SOLDER) {
            for (int i = 0; i < solderPoints.size(); i++) {
                if (i < solderDone) continue;
                float sx = solderPoints.get(i)[0], sy = solderPoints.get(i)[1];
                if (Math.hypot(x - sx, y - sy) < 26f) {
                    solderDone++;
                    if (solderDone >= solderCount) stage = ST_FLASH;
                    invalidate();
                }
            }
        } else if (stage == ST_WIRES && activeWire >= 0) {
            WirePair w = wires.get(activeWire);
            if (Math.hypot(x - w.bx, y - w.by) < 28f) {
                w.done = true;
                wireDone++;
                activeWire = -1;
                if (wireDone >= wireCount) stage = ST_SCREEN_DRAG;
                invalidate();
            }
        }
        if (activeWire >= 0) invalidate();
    }

    private void tryPlace(DragPart p) {
        RectF c = caseRect;
        float px = p.x + p.w / 2f, py = p.y + p.h / 2f;
        if (px >= c.left && px <= c.right && py >= c.top && py <= c.bottom) {
            p.placed = true;
            List<String> ids = currentDragIds(stage);
            boolean anyLeft = false;
            for (DragPart q : parts) {
                if (ids.contains(q.id) && !q.placed) { anyLeft = true; break; }
            }
            if (!anyLeft) {
                if (stage == ST_BACK_COVER_DRAG) stage = ST_BOARD_DRAG;
                else if (stage == ST_BOARD_DRAG) stage = ST_BOARD_SCREW;
                else if (stage == ST_BATTERY_DRAG) stage = ST_WIRES;
                else if (stage == ST_SCREEN_DRAG) stage = ST_SCREEN_CABLE;
                else if (stage == ST_BUTTONS) stage = ST_TOP_COVER_DRAG;
                else if (stage == ST_TOP_COVER_DRAG) stage = ST_TOP_COVER_LATCH;
            }
        }
        layoutParts();
    }
          }
