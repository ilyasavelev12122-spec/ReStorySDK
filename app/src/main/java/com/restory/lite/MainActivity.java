package com.restory.lite;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

    private static final int ST_BOTTOM = 0;
    private static final int ST_HINGE = 1;
    private static final int ST_TOP = 2;
    private static final int ST_SCREEN = 3;   // экран + шлейф
    private static final int ST_PADS = 4;     // панели
    private static final int ST_BUTTONS = 5;  // кнопки по отдельности
    private static final int ST_STYLUS = 6;
    private static final int ST_BOARD = 7;
    private static final int ST_SCREW = 8;
    private static final int ST_FLASH = 9;
    private static final int ST_DONE = 10;

    static class DragPart {
        String id, name;
        float x, y, w, h;
        boolean placed;
        DragPart(String id, String name, float w, float h) {
            this.id = id; this.name = name; this.w = w; this.h = h;
        }
    }

    private int stage = ST_BOTTOM;
    private final List<DragPart> parts = new ArrayList<>();
    private int dragIndex = -1;
    private float dragDx, dragDy;
    private boolean dragging = false;

    private int screwsDone = 0;
    private final int screwCount = 4;
    private int flashProgress = 0;
    private final int flashNeed = 6;
    private final List<Character> flashSymbols = new ArrayList<>();
    private int flashTargetIndex = -1;
    private final Random rnd = new Random();

    private final RectF caseRect = new RectF();
    private final RectF panelRect = new RectF();
    private final RectF tableRect = new RectF();
    private final List<float[]> screwPoints = new ArrayList<>();

    public GameView(Context ctx) {
        super(ctx);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(4f);
        shadow.setColor(Color.argb(80, 0, 0, 0));
        shadow.setStyle(Paint.Style.FILL);

        parts.add(new DragPart("bottom", "НИЖНЯЯ ЧАСТЬ", 160f, 70f));
        parts.add(new DragPart("hinge", "ШАРНИР", 120f, 18f));
        parts.add(new DragPart("top", "ВЕРХНЯЯ ЧАСТЬ", 160f, 80f));
        parts.add(new DragPart("screen", "ЭКРАН+ШЛЕЙФ", 130f, 60f));
        parts.add(new DragPart("padLeft", "ПАНЕЛЬ D-PAD", 70f, 60f));
        parts.add(new DragPart("padRight", "ПАНЕЛЬ ABXY", 70f, 60f));
        parts.add(new DragPart("btnDpad", "D-PAD", 46f, 46f));
        parts.add(new DragPart("btnABXY", "КНОПКИ", 46f, 46f));
        parts.add(new DragPart("btnL", "L", 40f, 20f));
        parts.add(new DragPart("btnR", "R", 40f, 20f));
        parts.add(new DragPart("btnSel", "SELECT", 36f, 16f));
        parts.add(new DragPart("btnStart", "START", 36f, 16f));
        parts.add(new DragPart("stylus", "СТИЛУС", 120f, 12f));
        parts.add(new DragPart("board", "ПЛАТА", 140f, 65f));
    }

    private boolean isDragStage(int s) {
        return s == ST_BOTTOM || s == ST_HINGE || s == ST_TOP || s == ST_SCREEN
                || s == ST_PADS || s == ST_BUTTONS || s == ST_STYLUS || s == ST_BOARD;
    }

    private List<String> currentDragIds(int s) {
        List<String> r = new ArrayList<>();
        if (s == ST_BOTTOM) r.add("bottom");
        else if (s == ST_HINGE) r.add("hinge");
        else if (s == ST_TOP) r.add("top");
        else if (s == ST_SCREEN) r.add("screen");
        else if (s == ST_PADS) { r.add("padLeft"); r.add("padRight"); }
        else if (s == ST_BUTTONS) {
            r.add("btnDpad"); r.add("btnABXY"); r.add("btnL");
            r.add("btnR"); r.add("btnSel"); r.add("btnStart");
        } else if (s == ST_STYLUS) r.add("stylus");
        else if (s == ST_BOARD) r.add("board");
        return r;
    }

    private String hintText() {
        if (stage == ST_BOTTOM) return "1. Нижняя часть корпуса";
        if (stage == ST_HINGE) return "2. Шарнир";
        if (stage == ST_TOP) return "3. Верхняя часть";
        if (stage == ST_SCREEN) return "4. Установи ЭКРАН + оранжевый шлейф";
        if (stage == ST_PADS) return "5. Поставь ПАНЕЛИ КНОПОК (слева/справа)";
        if (stage == ST_BUTTONS) return "6. Установи КНОПКИ: D-PAD, ABXY, L, R, SELECT, START";
        if (stage == ST_STYLUS) return "7. Положи СТИЛУС";
        if (stage == ST_BOARD) return "8. Установи ПЛАТУ";
        if (stage == ST_SCREW) return "9. Закрути винты корпуса (" + screwsDone + "/" + screwCount + ")";
        if (stage == ST_FLASH) return "10. Прошивка (" + flashProgress + "/" + flashNeed + ")";
        return "Готово! FlipStation собрана";
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelRect.set(w * 0.72f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.64f, w, h);
        // Уже на 50%: было ~0.54 ширины, стало ~0.32
        caseRect.set(w * 0.17f, h * 0.12f, w * 0.60f, h * 0.62f);
        layoutParts();
        layoutMinis();
    }

    private void layoutParts() {
        float w = getWidth(), h = getHeight();
        List<String> ids = currentDragIds(stage);
        float startY = h * 0.15f, gap = h * 0.11f;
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
        screwPoints.clear();
        RectF c = caseRect;
        // Винты строго по углам корпуса, не на плате
        screwPoints.add(new float[]{c.left + 12f, c.bottom - 12f});
        screwPoints.add(new float[]{c.right - 12f, c.bottom - 12f});
        screwPoints.add(new float[]{c.left + 12f, c.top + 12f});
        screwPoints.add(new float[]{c.right - 12f, c.top + 12f});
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
        canvas.drawColor(Color.rgb(12, 14, 20));

        paint.setColor(Color.rgb(44, 36, 28));
        canvas.drawRect(tableRect, paint);
        paint.setColor(Color.rgb(62, 50, 38));
        canvas.drawRect(0f, h * 0.64f, w, h * 0.66f, paint);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRect(0f, h * 0.66f, w, h * 0.70f, shadow);

        paint.setColor(Color.rgb(22, 25, 33));
        canvas.drawRect(0f, 0f, w * 0.71f, h * 0.64f, paint);

        paint.setColor(Color.rgb(30, 34, 46));
        canvas.drawRect(panelRect, paint);
        paint.setColor(Color.rgb(52, 58, 78));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 4f, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.055f);
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.07f, paint);
        canvas.drawText("СТОЛ", 18f, h * 0.95f, paint);

        paint.setColor(Color.argb(50, 120, 180, 255));
        canvas.drawRect(10f, h * 0.045f, w * 0.70f, h * 0.105f, paint);
        paint.setColor(Color.rgb(200, 210, 230));
        paint.setTextSize(h * 0.036f);
        canvas.drawText(hintText(), 18f, h * 0.085f, paint);

        drawConsoleBase(canvas, caseRect);
        for (DragPart p : parts) if (p.placed) drawPlaced(canvas, p);

        if (stage == ST_SCREW) drawScrews(canvas);

        List<String> ids = currentDragIds(stage);
        for (DragPart p : parts) if (!p.placed && ids.contains(p.id)) drawDraggable(canvas, p);

        if (stage == ST_FLASH) drawFlashOverlay(canvas, w, h);
    }

    private void drawConsoleBase(Canvas canvas, RectF r) {
        boolean bottomPlaced = parts.get(0).placed;
        boolean hingePlaced = parts.get(1).placed;
        boolean topPlaced = parts.get(2).placed;

        if (!bottomPlaced) {
            paint.setColor(Color.rgb(180, 184, 194));
            canvas.drawRoundRect(new RectF(r.left, r.top + r.height()*0.55f, r.right, r.bottom), 16f, 16f, paint);
        } else {
            RectF low = new RectF(r.left, r.top + r.height()*0.50f, r.right, r.bottom);
            shadow.setColor(Color.argb(100, 0, 0, 0));
            canvas.drawRoundRect(new RectF(low.left + 8f, low.top + 10f, low.right + 8f, low.bottom + 10f), 18f, 18f, shadow);
            paint.setColor(Color.rgb(232, 235, 240));
            canvas.drawRoundRect(low, 18f, 18f, paint);
            paint.setColor(Color.rgb(175, 180, 190));
            canvas.drawRoundRect(low, 18f, 18f, stroke);

            // Экран НЕ рисуется, пока не поставлен — тёмный провал
            RectF scr = new RectF(low.left + low.width()*0.28f, low.top + low.height()*0.14f,
                    low.right - low.width()*0.28f, low.bottom - low.height()*0.18f);
            paint.setColor(Color.rgb(20, 22, 28));
            canvas.drawRoundRect(scr, 8f, 8f, paint);
            // Эффект глубины
            paint.setColor(Color.rgb(8, 10, 14));
            canvas.drawRoundRect(new RectF(scr.left + 4f, scr.top + 4f, scr.right - 4f, scr.bottom - 4f), 6f, 6f, paint);

            paint.setColor(Color.rgb(120, 125, 135));
            paint.setTextSize(r.height() * 0.04f);
            canvas.drawText("FlipStation", low.left + low.width()*0.56f, low.bottom - low.height()*0.06f, paint);
        }

        if (hingePlaced) {
            float midY = r.top + r.height() * 0.48f;
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, paint);
            paint.setColor(Color.rgb(120, 125, 135));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, stroke);
        }

        if (topPlaced) {
            RectF top = new RectF(r.left + r.width()*0.05f, r.top, r.right - r.width()*0.05f, r.top + r.height()*0.45f);
            shadow.setColor(Color.argb(100, 0, 0, 0));
            canvas.drawRoundRect(new RectF(top.left + 8f, top.top + 10f, top.right + 8f, top.bottom + 10f), 18f, 18f, shadow);
            paint.setColor(Color.rgb(235, 238, 242));
            canvas.drawRoundRect(top, 18f, 18f, paint);
            paint.setColor(Color.rgb(180, 185, 195));
            canvas.drawRoundRect(top, 18f, 18f, stroke);

            // Верхний экран тоже тёмный провал, пока экран не поставлен
            RectF scr = new RectF(top.left + top.width()*0.20f, top.top + top.height()*0.16f,
                    top.right - top.width()*0.20f, top.bottom - top.height()*0.16f);
            paint.setColor(Color.rgb(20, 22, 28));
            canvas.drawRoundRect(scr, 8f, 8f, paint);
            paint.setColor(Color.rgb(8, 10, 14));
            canvas.drawRoundRect(new RectF(scr.left + 4f, scr.top + 4f, scr.right - 4f, scr.bottom - 4f), 6f, 6f, paint);
        }
    }

    private void drawPlaced(Canvas canvas, DragPart p) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.50f;

        if (p.id.equals("bottom") || p.id.equals("hinge") || p.id.equals("top")) {
            // нарисовано в drawConsoleBase
        } else if (p.id.equals("screen")) {
            // Экран + оранжевый шлейф
            RectF sr = new RectF(c.left + c.width()*0.18f, c.top + c.height()*0.04f,
                    c.right - c.width()*0.18f, c.top + c.height()*0.42f);
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(sr, 8f, 8f, paint);
            paint.setColor(Color.rgb(70, 100, 130));
            canvas.drawRoundRect(sr, 8f, 8f, stroke);
            // шлейф
            paint.setColor(Color.rgb(240, 140, 40));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.06f, c.top + c.height()*0.38f,
                    c.centerX() + c.width()*0.06f, c.bottom - c.height()*0.30f), 4f, 4f, paint);
        } else if (p.id.equals("padLeft")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + c.height()*0.04f,
                    c.left + c.width()*0.27f, c.bottom - c.height()*0.06f);
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(leftPad, 8f, 8f, paint);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(leftPad, 8f, 8f, stroke);
        } else if (p.id.equals("padRight")) {
            RectF rightPad = new RectF(c.right - c.width()*0.27f, lowTop + c.height()*0.04f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.06f);
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(rightPad, 8f, 8f, paint);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(rightPad, 8f, 8f, stroke);
        } else if (p.id.equals("btnDpad")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + c.height()*0.04f,
                    c.left + c.width()*0.27f, c.bottom - c.height()*0.06f);
            drawDpad(canvas, leftPad.centerX(), leftPad.centerY(), 1f);
        } else if (p.id.equals("btnABXY")) {
            RectF rightPad = new RectF(c.right - c.width()*0.27f, lowTop + c.height()*0.04f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.06f);
            drawFaceButtons(canvas, rightPad.centerX(), rightPad.centerY(), 1f);
        } else if (p.id.equals("btnL")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.left + c.width()*0.10f, c.top + c.height()*0.02f,
                    c.left + c.width()*0.22f, c.top + c.height()*0.08f), 4f, 4f, paint);
        } else if (p.id.equals("btnR")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.right - c.width()*0.22f, c.top + c.height()*0.02f,
                    c.right - c.width()*0.10f, c.top + c.height()*0.08f), 4f, 4f, paint);
        } else if (p.id.equals("btnSel")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.18f, c.bottom - c.height()*0.10f,
                    c.centerX() - c.width()*0.02f, c.bottom - c.height()*0.06f), 4f, 4f, paint);
        } else if (p.id.equals("btnStart")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.centerX() + c.width()*0.02f, c.bottom - c.height()*0.10f,
                    c.centerX() + c.width()*0.18f, c.bottom - c.height()*0.06f), 4f, 4f, paint);
        } else if (p.id.equals("stylus")) {
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(c.right - c.width()*0.22f, c.bottom - c.height()*0.12f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.08f), 4f, 4f, paint);
            paint.setColor(Color.rgb(90, 94, 106));
            canvas.drawCircle(c.right - c.width()*0.04f, c.bottom - c.height()*0.10f, 3f, paint);
        } else if (p.id.equals("board")) {
            RectF br = new RectF(c.left + c.width()*0.30f, c.bottom - c.height()*0.20f,
                    c.right - c.width()*0.30f, c.bottom - c.height()*0.06f);
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(br, 4f, 4f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(br.left + 8f, br.top + 4f, br.left + 22f, br.top + 14f, paint);
            paint.setColor(Color.rgb(70, 70, 80));
            canvas.drawRect(br.centerX() - 6f, br.top + 6f, br.centerX() + 6f, br.bottom - 6f, paint);
        }
    }

    private void drawDpad(Canvas canvas, float cx, float cy, float scale) {
        float s = 24f * scale;
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), 6f, 6f, paint);
        paint.setColor(Color.rgb(180, 180, 195));
        canvas.drawRect(cx - s*0.36f, cy - s*0.9f, cx + s*0.36f, cy + s*0.9f, paint);
        canvas.drawRect(cx - s*0.9f, cy - s*0.36f, cx + s*0.9f, cy + s*0.36f, paint);
    }

    private void drawFaceButtons(Canvas canvas, float cx, float cy, float scale) {
        float s = 26f * scale;
        paint.setColor(Color.rgb(24, 24, 30));
        canvas.drawRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), 8f, 8f, paint);
        paint.setColor(Color.rgb(200, 200, 220));
        canvas.drawCircle(cx, cy - s*0.55f, s*0.28f, paint);
        canvas.drawCircle(cx, cy + s*0.55f, s*0.28f, paint);
        canvas.drawCircle(cx - s*0.55f, cy, s*0.28f, paint);
        canvas.drawCircle(cx + s*0.55f, cy, s*0.28f, paint);
    }

    private void drawDraggable(Canvas canvas, DragPart p) {
        RectF r = new RectF(p.x, p.y, p.x + p.w, p.y + p.h);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 5f, r.top + 7f, r.right + 5f, r.bottom + 7f), 9f, 9f, shadow);
        paint.setColor(Color.rgb(50, 56, 72));
        canvas.drawRoundRect(r, 9f, 9f, paint);
        paint.setColor(Color.rgb(85, 92, 115));
        canvas.drawRoundRect(r, 9f, 9f, stroke);

        if (p.id.equals("bottom")) {
            paint.setColor(Color.rgb(232, 235, 240));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 10f, 10f, paint);
        } else if (p.id.equals("hinge")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.centerY() - 6f, r.right - 6f, r.centerY() + 6f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            paint.setColor(Color.rgb(235, 238, 242));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 10f, 10f, paint);
        } else if (p.id.equals("screen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(240, 140, 40));
            canvas.drawRoundRect(new RectF(r.centerX() - 6f, r.bottom - 10f, r.centerX() + 6f, r.bottom), 3f, 3f, paint);
        } else if (p.id.equals("padLeft") || p.id.equals("padRight")) {
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 8f, 8f, paint);
        } else if (p.id.equals("btnDpad")) {
            drawDpad(canvas, r.centerX(), r.centerY(), 0.7f);
        } else if (p.id.equals("btnABXY")) {
            drawFaceButtons(canvas, r.centerX(), r.centerY(), 0.7f);
        } else if (p.id.equals("btnL") || p.id.equals("btnR") || p.id.equals("btnSel") || p.id.equals("btnStart")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 4f, 4f, paint);
        } else if (p.id.equals("stylus")) {
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.centerY() - 4f, r.right - 4f, r.centerY() + 4f), 4f, 4f, paint);
        } else if (p.id.equals("board")) {
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(r.left + 14f, r.top + 14f, r.left + 34f, r.top + 34f, paint);
        }
        paint.setColor(Color.WHITE);
        paint.setTextSize(13f);
        canvas.drawText(p.name, r.left, r.top - 6f, paint);
    }

    private void drawScrews(Canvas canvas) {
        for (int i = 0; i < screwPoints.size(); i++) {
            float x = screwPoints.get(i)[0], y = screwPoints.get(i)[1];
            paint.setColor(i < screwsDone ? Color.rgb(60, 60, 70) : Color.rgb(230, 230, 240));
            canvas.drawCircle(x, y, 12f, paint);
            if (i >= screwsDone) {
                paint.setColor(Color.rgb(90, 90, 105));
                canvas.drawLine(x - 7f, y, x + 7f, y, stroke);
                canvas.drawLine(x, y - 7f, x, y + 7f, stroke);
            }
        }
    }

    private void drawFlashOverlay(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(200, 0, 0, 0));
        canvas.drawRect(0f, 0f, w, h, paint);

        float left = w * 0.18f, top = h * 0.16f, right = w * 0.62f, bottom = h * 0.80f;
        paint.setColor(Color.rgb(18, 22, 34));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, paint);
        paint.setColor(Color.rgb(80, 140, 220));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, stroke);

        paint.setColor(Color.rgb(200, 220, 255));
        paint.setTextSize(h * 0.05f);
        canvas.drawText("PORTABLESTATION SERVICE MODE", left + 24f, top + h * 0.07f, paint);

        int cols = 4, rows = 3;
        float cw = (right - left - 80f) / cols;
        float ch = (bottom - top - h * 0.22f) / rows;
        float startX = left + 40f;
        float startY = top + h * 0.12f;

        for (int i = 0; i < flashSymbols.size(); i++) {
            int row = i / cols, col = i % cols;
            float x = startX + col * cw, y = startY + row * ch;
            RectF r = new RectF(x + 4f, y + 4f, x + cw - 4f, y + ch - 4f);
            paint.setColor(i == flashTargetIndex ? Color.rgb(90, 160, 240) : Color.rgb(30, 36, 52));
            canvas.drawRoundRect(r, 8f, 8f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(ch * 0.45f);
            canvas.drawText(String.valueOf(flashSymbols.get(i)), x + cw / 2f - 8f, y + ch / 2f + 6f, paint);
        }

        float pbLeft = left + 40f, pbRight = right - 40f;
        float pbTop = bottom - h * 0.10f, pbBottom = pbTop + h * 0.035f;
        paint.setColor(Color.rgb(40, 46, 62));
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbRight, pbBottom), 6f, 6f, paint);
        paint.setColor(Color.rgb(80, 200, 120));
        float fillW = (pbRight - pbLeft) * ((float)flashProgress / (float)flashNeed);
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbLeft + fillW, pbBottom), 6f, 6f, paint);

        paint.setColor(Color.rgb(160, 180, 220));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("ПРОШИВКА: " + flashProgress + "/" + flashNeed, pbLeft, pbTop - 10f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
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
                        dragging = true;
                        break;
                    }
                }
            } else if (stage == ST_SCREW) {
                for (int i = 0; i < screwPoints.size(); i++) {
                    float sx = screwPoints.get(i)[0], sy = screwPoints.get(i)[1];
                    if (Math.hypot(x - sx, y - sy) < 30f) {
                        screwsDone++;
                        if (screwsDone >= screwCount) stage = ST_FLASH;
                        invalidate();
                        return true;
                    }
                }
            } else if (stage == ST_FLASH) {
                float w = getWidth(), h = getHeight();
                float left = w * 0.18f, top = h * 0.16f, right = w * 0.62f, bottom = h * 0.80f;
                int cols = 4, rows = 3;
                float cw = (right - left - 80f) / cols;
                float ch = (bottom - top - h * 0.22f) / rows;
                float startX = left + 40f;
                float startY = top + h * 0.12f;
                int col = (int)((x - startX) / cw);
                int row = (int)((y - startY) / ch);
                if (col >= 0 && col < cols && row >= 0 && row < rows) {
                    int idx = row * cols + col;
                    if (idx == flashTargetIndex) {
                        flashProgress++;
                        if (flashProgress >= flashNeed) stage = ST_DONE;
                        else generateFlashGrid();
                        invalidate();
                        return true;
                    }
                }
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (dragging && dragIndex >= 0) {
                DragPart p = parts.get(dragIndex);
                p.x = x - dragDx;
                p.y = y - dragDy;
                invalidate();
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (dragging && dragIndex >= 0) {
                tryPlace(parts.get(dragIndex));
                dragIndex = -1;
                dragging = false;
                invalidate();
            }
        }
        return true;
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
                if (stage == ST_BOTTOM) stage = ST_HINGE;
                else if (stage == ST_HINGE) stage = ST_TOP;
                else if (stage == ST_TOP) stage = ST_SCREEN;
                else if (stage == ST_SCREEN) stage = ST_PADS;
                else if (stage == ST_PADS) stage = ST_BUTTONS;
                else if (stage == ST_BUTTONS) stage = ST_STYLUS;
                else if (stage == ST_STYLUS) stage = ST_BOARD;
                else if (stage == ST_BOARD) stage = ST_SCREW;
            }
        }
        layoutParts();
    }
                                  }
