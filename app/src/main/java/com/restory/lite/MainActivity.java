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

        parts.add(new DragPart("back", "ЗАДНЯЯ КРЫШКА", 170f, 85f));
        parts.add(new DragPart("board", "ПЛАТА", 155f, 85f));
        parts.add(new DragPart("battery", "БАТАРЕЯ", 110f, 48f));
        parts.add(new DragPart("screen", "ЭКРАН", 160f, 85f));
        parts.add(new DragPart("cross", "D-PAD", 60f, 60f));
        parts.add(new DragPart("stick", "СТИК", 50f, 50f));
        parts.add(new DragPart("trigger1", "L", 58f, 32f));
        parts.add(new DragPart("trigger2", "R", 58f, 32f));
        parts.add(new DragPart("cross2", "КНОПКИ", 60f, 60f));
        parts.add(new DragPart("top", "КРЫШКА", 190f, 80f));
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
        panelRect.set(w * 0.72f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.66f, w, h);
        // Приставка шире
        caseRect.set(w * 0.03f, h * 0.16f, w * 0.70f, h * 0.62f);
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
                p.x = w * 0.74f;
                p.y = startY + idx * gap;
                idx++;
            }
        }
    }

    private void layoutMinis() {
        screwPoints.clear(); solderPoints.clear(); latchPoints.clear(); wires.clear();
        RectF c = caseRect;
        // Плата по центру
        float bw = c.width() * 0.50f, bh = c.height() * 0.36f;
        float bx = c.centerX() - bw / 2f, by = c.centerY() - bh / 2f;

        // Винты
        screwPoints.add(new float[]{bx + 18f, by + 18f});
        screwPoints.add(new float[]{bx + bw - 18f, by + 18f});
        screwPoints.add(new float[]{bx + 18f, by + bh - 18f});
        screwPoints.add(new float[]{bx + bw - 18f, by + bh - 18f});

        // Пайка
        float step = (bw - 70f) / (float)(solderCount - 1);
        for (int i = 0; i < solderCount; i++) {
            solderPoints.add(new float[]{bx + 35f + i * step, by + bh * 0.65f});
        }

        // Защёлки по бокам
        latchPoints.add(new float[]{c.left + c.width() * 0.22f, c.top + c.height() * 0.38f});
        latchPoints.add(new float[]{c.left + c.width() * 0.78f, c.top + c.height() * 0.38f});

        // Провода: 3 разные пары в разных местах, не кучей
        int[] colors = {Color.rgb(230, 90, 90), Color.rgb(90, 180, 230), Color.rgb(240, 210, 90)};
        // 1-й: левый верх → правый верх
        wires.add(new WirePair(c.left + c.width()*0.25f, c.top + c.height()*0.72f,
                c.left + c.width()*0.70f, c.top + c.height()*0.72f, colors[0]));
        // 2-й: левый низ → правый низ
        wires.add(new WirePair(c.left + c.width()*0.28f, c.top + c.height()*0.82f,
                c.left + c.width()*0.74f, c.top + c.height()*0.82f, colors[1]));
        // 3-й: центр → низ
        wires.add(new WirePair(c.left + c.width()*0.46f, c.top + c.height()*0.68f,
                c.left + c.width()*0.52f, c.top + c.height()*0.90f, colors[2]));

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

        // Тёмный стол с бликом
        canvas.drawColor(Color.rgb(12, 14, 20));
        paint.setColor(Color.rgb(44, 36, 28));
        canvas.drawRect(tableRect, paint);
        paint.setColor(Color.rgb(62, 50, 38));
        canvas.drawRect(0f, h * 0.66f, w, h * 0.68f, paint);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRect(0f, h * 0.68f, w, h * 0.72f, shadow);

        // Верстак
        paint.setColor(Color.rgb(22, 25, 33));
        canvas.drawRect(0f, 0f, w * 0.71f, h * 0.66f, paint);

        // Панель деталей
        paint.setColor(Color.rgb(30, 34, 46));
        canvas.drawRect(panelRect, paint);
        paint.setColor(Color.rgb(52, 58, 78));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 4f, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.055f);
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.07f, paint);
        canvas.drawText("СТОЛ", 18f, h * 0.95f, paint);

        // Подсказка с плашкой
        paint.setColor(Color.argb(50, 120, 180, 255));
        canvas.drawRect(10f, h * 0.045f, w * 0.70f, h * 0.105f, paint);
        paint.setColor(Color.rgb(200, 210, 230));
        paint.setTextSize(h * 0.038f);
        canvas.drawText(hintText(), 18f, h * 0.085f, paint);

        // Корпус
        drawConsoleBody(canvas, caseRect);

        // Размещённые детали
        for (DragPart p : parts) if (p.placed) drawPlaced(canvas, p);

        // Мини-игры
        if (stage == ST_BOARD_SCREW) drawScrews(canvas);
        else if (stage == ST_SOLDER) drawSolder(canvas);
        else if (stage == ST_WIRES) drawWires(canvas);
        else if (stage == ST_SCREEN_CABLE) drawCable(canvas);
        else if (stage == ST_TOP_COVER_LATCH) drawLatches(canvas);

        // Перетаскиваемые детали
        List<String> ids = currentDragIds(stage);
        for (DragPart p : parts) if (!p.placed && ids.contains(p.id)) drawDraggable(canvas, p);

        if (camToMonitor > 0.01f) drawFlashOverlay(canvas, w, h, camToMonitor);
    }

    private void drawConsoleBody(Canvas canvas, RectF r) {
        // Тень
        shadow.setColor(Color.argb(110, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 10f, r.top + 12f, r.right + 10f, r.bottom + 12f), 34f, 34f, shadow);

        // Ушки
        Path p = new Path();
        p.addRoundRect(new RectF(r.left + r.width() * 0.12f, r.top + r.height() * 0.10f, r.right - r.width() * 0.12f, r.bottom - r.height() * 0.10f), 38f, 38f, Path.Direction.CW);
        p.addRoundRect(new RectF(r.left, r.top + r.height() * 0.16f, r.left + r.width() * 0.20f, r.bottom - r.height() * 0.16f), 34f, 34f, Path.Direction.CW);
        p.addRoundRect(new RectF(r.right - r.width() * 0.20f, r.top + r.height() * 0.16f, r.right, r.bottom - r.height() * 0.16f), 34f, 34f, Path.Direction.CW);

        // Контрастный корпус (светлее стола)
        paint.setColor(Color.rgb(48, 52, 64));
        canvas.drawPath(p, paint);

        // Внутренняя часть
        RectF inner = new RectF(r.left + r.width() * 0.06f, r.top + r.height() * 0.12f, r.right - r.width() * 0.06f, r.bottom - r.height() * 0.12f);
        paint.setColor(Color.rgb(62, 67, 82));
        canvas.drawRoundRect(inner, 30f, 30f, paint);

        // Блик
        paint.setColor(Color.rgb(95, 100, 120));
        canvas.drawRoundRect(new RectF(inner.left + 12f, inner.top + 8f, inner.right - 12f, inner.top + 18f), 8f, 8f, paint);
        paint.setColor(Color.argb(60, 255, 255, 255));
        canvas.drawRoundRect(new RectF(inner.left + 24f, inner.top + 22f, inner.right - 24f, inner.top + 28f), 6f, 6f, paint);

        // Тёмный вырез экрана
        RectF scr = new RectF(inner.left + inner.width() * 0.14f, inner.top + inner.height() * 0.16f,
                inner.right - inner.width() * 0.14f, inner.bottom - inner.height() * 0.22f);
        paint.setColor(Color.rgb(14, 18, 28));
        canvas.drawRoundRect(scr, 10f, 10f, paint);
    }

    private void drawPlaced(Canvas canvas, DragPart p) {
        RectF c = caseRect;
        float cx = c.centerX(), cy = c.centerY();
        float bw = c.width() * 0.50f, bh = c.height() * 0.36f;

        if (p.id.equals("back")) {
            // Задняя крышка с вырезом под экран
            RectF cr = new RectF(c.left + c.width()*0.12f, c.top + c.height()*0.12f,
                    c.right - c.width()*0.12f, c.bottom - c.height()*0.12f);
            paint.setColor(Color.rgb(40, 44, 54));
            canvas.drawRoundRect(cr, 12f, 12f, paint);
            paint.setColor(Color.rgb(85, 90, 108));
            canvas.drawRoundRect(cr, 12f, 12f, stroke);
            // Вырез под экран (не на всю крышку!)
            RectF cut = new RectF(cr.left + cr.width()*0.18f, cr.top + cr.height()*0.14f,
                    cr.right - cr.width()*0.18f, cr.bottom - cr.height()*0.30f);
            paint.setColor(Color.rgb(16, 18, 24));
            canvas.drawRoundRect(cut, 8f, 8f, paint);
        } else if (p.id.equals("board")) {
            RectF br = new RectF(cx - bw*0.42f, cy - bh*0.30f, cx + bw*0.42f, cy + bh*0.30f);
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(br, 6f, 6f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(br.left + 12f, br.top + 10f, br.left + 36f, br.top + 34f, paint);
            canvas.drawRect(br.right - 36f, br.top + 10f, br.right - 12f, br.top + 34f, paint);
            paint.setColor(Color.rgb(90, 90, 100));
            canvas.drawCircle(br.centerX(), br.bottom - 12f, 8f, paint);
        } else if (p.id.equals("battery")) {
            // Батарея по центру низа
            RectF br = new RectF(cx - bw*0.32f, cy + bh*0.48f, cx + bw*0.32f, cy + bh*0.66f);
            paint.setColor(Color.rgb(42, 42, 125));
            canvas.drawRoundRect(br, 6f, 6f, paint);
            paint.setColor(Color.rgb(220, 220, 220));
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
            paint.setColor(Color.rgb(60, 64, 78));
            canvas.drawRoundRect(new RectF(c.left + c.width()*0.16f, c.top + 6f, c.left + c.width()*0.28f, c.top + 28f), 6f, 6f, paint);
        } else if (p.id.equals("trigger2")) {
            paint.setColor(Color.rgb(60, 64, 78));
            canvas.drawRoundRect(new RectF(c.right - c.width()*0.28f, c.top + 6f, c.right - c.width()*0.16f, c.top + 28f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            // Верхняя крышка с вырезом под экран (как PSP)
            RectF tr = new RectF(c.left + c.width()*0.10f, c.top + c.height()*0.10f,
                    c.right - c.width()*0.10f, c.bottom - c.height()*0.10f);
            paint.setColor(Color.rgb(46, 50, 62));
            canvas.drawRoundRect(tr, 12f, 12f, paint);
            paint.setColor(Color.rgb(100, 105, 125));
            canvas.drawRoundRect(tr, 12f, 12f, stroke);
            // Вырез под экран
            RectF cut = new RectF(tr.left + tr.width()*0.18f, tr.top + tr.height()*0.12f,
                    tr.right - tr.width()*0.18f, tr.bottom - tr.height()*0.28f);
            paint.setColor(Color.rgb(12, 16, 24));
            canvas.drawRoundRect(cut, 10f, 10f, paint);
        }
    }

    private void drawDpad(Canvas canvas, float cx, float cy) {
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - 24f, cy - 24f, cx + 24f, cy + 24f), 6f, 6f, paint);
        paint.setColor(Color.rgb(105, 105, 120));
        canvas.drawRect(cx - 9f, cy - 20f, cx + 9f, cy + 20f, paint);
        canvas.drawRect(cx - 20f, cy - 9f, cx + 20f, cy + 9f, paint);
    }

    private void drawFaceButtons(Canvas canvas, float cx, float cy) {
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - 24f, cy - 24f, cx + 24f, cy + 24f), 6f, 6f, paint);
        paint.setColor(Color.rgb(130, 130, 150));
        canvas.drawCircle(cx, cy - 13f, 7f, paint);
        canvas.drawCircle(cx, cy + 13f, 7f, paint);
        canvas.drawCircle(cx - 13f, cy, 7f, paint);
        canvas.drawCircle(cx + 13f, cy, 7f, paint);
    }

    private void drawDraggable(Canvas canvas, DragPart p) {
        RectF r = new RectF(p.x, p.y, p.x + p.w, p.y + p.h);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 5f, r.top + 7f, r.right + 5f, r.bottom + 7f), 9f, 9f, shadow);
        paint.setColor(Color.rgb(50, 56, 72));
        canvas.drawRoundRect(r, 9f, 9f, paint);
        paint.setColor(Color.rgb(85, 92, 115));
        canvas.drawRoundRect(r, 9f, 9f, stroke);

        if (p.id.equals("back")) {
            paint.setColor(Color.rgb(45, 49, 60));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 6f, 6f, paint);
            // мини-вырез
            paint.setColor(Color.rgb(18, 20, 26));
            canvas.drawRoundRect(new RectF(r.left + 20f, r.top + 12f, r.right - 20f, r.bottom - 16f), 4f, 4f, paint);
        } else if (p.id.equals("board")) {
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 4f, 4f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(r.left + 12f, r.top + 12f, r.left + 32f, r.top + 32f, paint);
        } else if (p.id.equals("battery")) {
            paint.setColor(Color.rgb(42, 42, 125));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 4f, 4f, paint);
        } else if (p.id.equals("screen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(80, 110, 145));
            canvas.drawRoundRect(new RectF(r.left + 8f, r.top + 8f, r.right - 8f, r.bottom - 8f), 4f, 4f, stroke);
        } else if (p.id.equals("cross")) {
            drawDpad(canvas, r.centerX(), r.centerY());
        } else if (p.id.equals("cross2")) {
            drawFaceButtons(canvas, r.centerX(), r.centerY());
        } else if (p.id.equals("stick")) {
            paint.setColor(Color.rgb(28, 28, 34));
            canvas.drawCircle(r.centerX(), r.centerY(), 22f, paint);
            paint.setColor(Color.rgb(90, 90, 105));
            canvas.drawCircle(r.centerX(), r.centerY(), 10f, paint);
        } else if (p.id.equals("trigger1") || p.id.equals("trigger2")) {
            paint.setColor(Color.rgb(60, 64, 78));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            paint.setColor(Color.rgb(46, 50, 62));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 8f, 8f, paint);
            paint.setColor(Color.rgb(12, 16, 24));
            canvas.drawRoundRect(new RectF(r.left + 24f, r.top + 14f, r.right - 24f, r.bottom - 18f), 6f, 6f, paint);
        }
        paint.setColor(Color.WHITE);
        paint.setTextSize(14f);
        canvas.drawText(p.name, r.left, r.top - 6f, paint);
    }

    private void drawScrews(Canvas canvas) {
        for (int i = 0; i < screwPoints.size(); i++) {
            float x = screwPoints.get(i)[0], y = screwPoints.get(i)[1];
            paint.setColor(i < screwsDone ? Color.rgb(35,35,42) : Color.rgb(210,210,225));
            canvas.drawCircle(x, y, 15f, paint);
            if (i >= screwsDone) {
                paint.setColor(Color.rgb(70,70,85));
                canvas.drawLine(x - 8f, y, x + 8f, y, stroke);
                canvas.drawLine(x, y - 8f, x, y + 8f, stroke);
            }
        }
    }

    private void drawSolder(Canvas canvas) {
        for (int i = 0; i < solderPoints.size(); i++) {
            float x = solderPoints.get(i)[0], y = solderPoints.get(i)[1];
            paint.setColor(i < solderDone ? Color.rgb(240,200,80) : Color.rgb(120,124,140));
            canvas.drawCircle(x, y, 10f, paint);
        }
    }

    private void drawWires(Canvas canvas) {
        for (WirePair w : wires) {
            if (w.done) {
                paint.setColor(w.color);
                canvas.drawLine(w.ax, w.ay, w.bx, w.by, stroke);
            }
            paint.setColor(Color.rgb(220,220,230));
            canvas.drawCircle(w.ax, w.ay, 9f, paint);
            canvas.drawCircle(w.bx, w.by, 9f, paint);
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
        paint.setColor(Color.rgb(220,220,230));
        canvas.drawCircle(ax, ay, 10f, paint);
        canvas.drawCircle(bx, by, 10f, paint);
        if (cableConnected) {
            paint.setColor(Color.rgb(90,180,230));
            canvas.drawLine(ax, ay, bx, by, stroke);
        }
    }

    private void drawLatches(Canvas canvas) {
        for (int i = 0; i < latchPoints.size(); i++) {
            float x = latchPoints.get(i)[0], y = latchPoints.get(i)[1];
            paint.setColor(i < latchesDone ? Color.rgb(80,200,110) : Color.rgb(230,180,70));
            canvas.drawCircle(x, y, 15f, paint);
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
                if (Math.hypot(x - sx, y - sy) < 28f) {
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
            if (Math.hypot(x - ax, y - ay) < 30f) {
                cableConnected = true;
                stage = ST_BUTTONS;
                invalidate();
            }
        } else if (stage == ST_TOP_COVER_LATCH) {
            for (int i = 0; i < latchPoints.size(); i++) {
                if (i < latchesDone) continue;
                float lx = latchPoints.get(i)[0], ly = latchPoints.get(i)[1];
                if (Math.hypot(x - lx, y - ly) < 30f) {
                    latchesDone++;
                    if (latchesDone >= latchCount) stage = ST_DONE;
                    invalidate();
                }
            }
        } else if (stage == ST_WIRES) {
            for (int i = 0; i < wires.size(); i++) {
                WirePair w = wires.get(i);
                if (w.done) continue;
                if (Math.hypot(x - w.ax, y - w.ay) < 30f) {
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
                if (Math.hypot(x - sx, y - sy) < 28f) {
                    solderDone++;
                    if (solderDone >= solderCount) stage = ST_FLASH;
                    invalidate();
                }
            }
        } else if (stage == ST_WIRES && activeWire >= 0) {
            WirePair w = wires.get(activeWire);
            if (Math.hypot(x - w.bx, y - w.by) < 30f) {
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
