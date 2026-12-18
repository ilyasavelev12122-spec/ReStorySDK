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
    private static final int ST_TOP_SCREEN = 3;
    private static final int ST_BOARD = 4;
    private static final int ST_SCREW = 5;
    private static final int ST_BATTERY = 6;
    private static final int ST_WIRES = 7;
    private static final int ST_BOTTOM_SCREEN = 8;
    private static final int ST_SPEAKERS = 9;
    private static final int ST_PADS = 10;
    private static final int ST_BUTTONS = 11;
    private static final int ST_STYLUS = 12;
    private static final int ST_FLASH = 13;
    private static final int ST_DONE = 14;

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
    private int wireDone = 0;
    private final int wireCount = 2;
    private int activeWire = -1;
    private float curX, curY;
    private int flashProgress = 0;
    private final int flashNeed = 6;
    private final List<Character> flashSymbols = new ArrayList<>();
    private int flashTargetIndex = -1;
    private final Random rnd = new Random();

    private final RectF caseRect = new RectF();
    private final RectF panelRect = new RectF();
    private final RectF tableRect = new RectF();
    private final List<float[]> screwPoints = new ArrayList<>();
    private final List<float[]> wireStart = new ArrayList<>();
    private final List<float[]> wireEnd = new ArrayList<>();

    private boolean layoutReady = false;

    public GameView(Context ctx) {
        super(ctx);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(4f);
        shadow.setColor(Color.argb(80, 0, 0, 0));
        shadow.setStyle(Paint.Style.FILL);

        parts.add(new DragPart("bottom", "НИЖНЯЯ ЧАСТЬ", 150f, 65f));
        parts.add(new DragPart("hinge", "ШАРНИР", 110f, 18f));
        parts.add(new DragPart("top", "ВЕРХНЯЯ ЧАСТЬ", 150f, 75f));
        parts.add(new DragPart("topScreen", "ЭКРАН+ШЛЕЙФ", 120f, 55f));
        parts.add(new DragPart("board", "ПЛАТА", 130f, 60f));
        parts.add(new DragPart("battery", "БАТАРЕЯ", 90f, 40f));
        parts.add(new DragPart("bottomScreen", "НИЖНИЙ ЭКРАН", 110f, 55f));
        parts.add(new DragPart("speaker", "ДИНАМИКИ", 90f, 40f));
        parts.add(new DragPart("padLeft", "ПАНЕЛЬ D-PAD", 65f, 55f));
        parts.add(new DragPart("padRight", "ПАНЕЛЬ ABXY", 65f, 55f));
        parts.add(new DragPart("btnDpad", "D-PAD", 48f, 48f));
        parts.add(new DragPart("btnABXY", "КНОПКИ", 48f, 48f));
        parts.add(new DragPart("btnL", "L", 40f, 22f));
        parts.add(new DragPart("btnR", "R", 40f, 22f));
        parts.add(new DragPart("btnSel", "SELECT", 36f, 18f));
        parts.add(new DragPart("btnStart", "START", 36f, 18f));
        parts.add(new DragPart("stylus", "СТИЛУС", 110f, 12f));
    }

    private boolean isDragStage(int s) {
        return s == ST_BOTTOM || s == ST_HINGE || s == ST_TOP || s == ST_TOP_SCREEN
                || s == ST_BOARD || s == ST_BATTERY || s == ST_BOTTOM_SCREEN
                || s == ST_SPEAKERS || s == ST_PADS || s == ST_BUTTONS || s == ST_STYLUS;
    }

    private List<String> currentDragIds(int s) {
        List<String> r = new ArrayList<>();
        if (s == ST_BOTTOM) r.add("bottom");
        else if (s == ST_HINGE) r.add("hinge");
        else if (s == ST_TOP) r.add("top");
        else if (s == ST_TOP_SCREEN) r.add("topScreen");
        else if (s == ST_BOARD) r.add("board");
        else if (s == ST_BATTERY) r.add("battery");
        else if (s == ST_BOTTOM_SCREEN) r.add("bottomScreen");
        else if (s == ST_SPEAKERS) r.add("speaker");
        else if (s == ST_PADS) { r.add("padLeft"); r.add("padRight"); }
        else if (s == ST_BUTTONS) {
            r.add("btnDpad"); r.add("btnABXY"); r.add("btnL");
            r.add("btnR"); r.add("btnSel"); r.add("btnStart");
        } else if (s == ST_STYLUS) r.add("stylus");
        return r;
    }

    private String hintText() {
        if (stage == ST_BOTTOM) return "1. Нижняя часть корпуса";
        if (stage == ST_HINGE) return "2. Шарнир";
        if (stage == ST_TOP) return "3. Верхняя часть";
        if (stage == ST_TOP_SCREEN) return "4. Верхний ЭКРАН + оранжевый шлейф";
        if (stage == ST_BOARD) return "5. Установи ПЛАТУ";
        if (stage == ST_SCREW) return "6. Закрути винты на плате (" + screwsDone + "/" + screwCount + ")";
        if (stage == ST_BATTERY) return "7. Поставь БАТАРЕЮ рядом с платой";
        if (stage == ST_WIRES) return "8. Проведи 2 провода от батареи к плате (" + wireDone + "/" + wireCount + ")";
        if (stage == ST_BOTTOM_SCREEN) return "9. Установи НИЖНИЙ ЭКРАН";
        if (stage == ST_SPEAKERS) return "10. Установи ДИНАМИКИ";
        if (stage == ST_PADS) return "11. Поставь ПАНЕЛИ КНОПОК";
        if (stage == ST_BUTTONS) return "12. Установи КНОПКИ";
        if (stage == ST_STYLUS) return "13. Положи СТИЛУС";
        if (stage == ST_FLASH) return "14. Прошивка (" + flashProgress + "/" + flashNeed + ")";
        return "Готово! FlipStation собрана";
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelRect.set(w * 0.72f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.66f, w, h);
        caseRect.set(w * 0.16f, h * 0.12f, w * 0.62f, h * 0.62f);
        layoutReady = true;
        layoutParts();
        layoutMinis();
    }

    // ВСЕ детали спавнятся СТРОГО в панели "ДЕТАЛИ"
    private void layoutParts() {
        if (!layoutReady) return;
        float h = getHeight();
        List<String> ids = currentDragIds(stage);
        float panelLeft = panelRect.left + 14f;
        float panelTop = panelRect.top + h * 0.095f;
        float gap = h * 0.095f;
        int idx = 0;
        for (DragPart p : parts) {
            if (!p.placed && ids.contains(p.id)) {
                p.x = panelLeft;
                p.y = panelTop + idx * gap;
                idx++;
            }
        }
    }

    private void layoutMinis() {
        screwPoints.clear();
        wireStart.clear();
        wireEnd.clear();
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.50f;
        float bw = c.width() * 0.42f, bh = c.height() * 0.30f;
        float bx = c.centerX() - bw / 2f, by = lowTop + c.height() * 0.10f;

        screwPoints.add(new float[]{bx + 10f, by + 10f});
        screwPoints.add(new float[]{bx + bw - 10f, by + 10f});
        screwPoints.add(new float[]{bx + 10f, by + bh - 10f});
        screwPoints.add(new float[]{bx + bw - 10f, by + bh - 10f});

        float batX = c.left + c.width() * 0.08f;
        float batY = lowTop + c.height() * 0.22f;
        wireStart.add(new float[]{batX + 30f, batY + 10f});
        wireEnd.add(new float[]{bx + 10f, by + bh * 0.5f});
        wireStart.add(new float[]{batX + 30f, batY + 22f});
        wireEnd.add(new float[]{bx + 10f, by + bh * 0.7f});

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
        if (!layoutReady) return;
        float w = getWidth(), h = getHeight();
        canvas.drawColor(Color.rgb(120, 124, 130));

        paint.setColor(Color.rgb(150, 110, 75));
        canvas.drawRect(tableRect, paint);
        paint.setColor(Color.rgb(170, 128, 90));
        canvas.drawRect(0f, h * 0.66f, w, h * 0.68f, paint);
        shadow.setColor(Color.argb(80, 0, 0, 0));
        canvas.drawRect(0f, h * 0.68f, w, h * 0.71f, shadow);

        paint.setColor(Color.rgb(40, 44, 54));
        canvas.drawRect(panelRect, paint);
        paint.setColor(Color.rgb(60, 66, 84));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 4f, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.055f);
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.07f, paint);
        canvas.drawText("СТОЛ", 18f, h * 0.95f, paint);

        paint.setColor(Color.argb(50, 120, 180, 255));
        canvas.drawRect(10f, h * 0.045f, w * 0.70f, h * 0.105f, paint);
        paint.setColor(Color.rgb(230, 235, 245));
        paint.setTextSize(h * 0.034f);
        canvas.drawText(hintText(), 18f, h * 0.085f, paint);

        // === Z-ORDER строго по этапам ===

        // 1. Корпус / шарнир / верхняя часть
        drawConsoleBase(canvas, caseRect);

        // 2. Верхний экран + шлейф (шлейф уходит вниз)
        drawPartIfPlaced(canvas, "topScreen");

        // 3. Плата
        drawPartIfPlaced(canvas, "board");

        // 4. Винты
        if (stage >= ST_SCREW) drawScrews(canvas);

        // 5. Батарея — ПОД нижним экраном
        drawPartIfPlaced(canvas, "battery");

        // 6. Провода
        if (stage >= ST_WIRES) drawWires(canvas);

        // 7. Нижний экран — ПОВЕРХ батареи и платы (непрозрачный)
        drawPartIfPlaced(canvas, "bottomScreen");

        // 8. Динамики
        drawPartIfPlaced(canvas, "speaker");

        // 9. Панели кнопок
        drawPartIfPlaced(canvas, "padLeft");
        drawPartIfPlaced(canvas, "padRight");

        // 10. Кнопки
        drawPartIfPlaced(canvas, "btnDpad");
        drawPartIfPlaced(canvas, "btnABXY");
        drawPartIfPlaced(canvas, "btnL");
        drawPartIfPlaced(canvas, "btnR");
        drawPartIfPlaced(canvas, "btnSel");
        drawPartIfPlaced(canvas, "btnStart");

        // 11. Стилус
        drawPartIfPlaced(canvas, "stylus");

        // 12. Детали в панели (перетаскиваемые)
        List<String> ids = currentDragIds(stage);
        for (DragPart p : parts) if (!p.placed && ids.contains(p.id)) drawDraggable(canvas, p);

        // 13. Прошивка
        if (stage == ST_FLASH) drawFlashOverlay(canvas, w, h);
    }

    private void drawPartIfPlaced(Canvas canvas, String id) {
        for (DragPart p : parts) {
            if (p.id.equals(id) && p.placed) {
                drawPlaced(canvas, p);
                return;
            }
        }
    }

    private void drawConsoleBase(Canvas canvas, RectF r) {
        boolean bottomPlaced = parts.get(0).placed;
        boolean hingePlaced = parts.get(1).placed;
        boolean topPlaced = parts.get(2).placed;

        if (!bottomPlaced) {
            paint.setColor(Color.rgb(210, 214, 220));
            canvas.drawRoundRect(new RectF(r.left, r.top + r.height()*0.55f, r.right, r.bottom), 16f, 16f, paint);
        } else {
            RectF low = new RectF(r.left, r.top + r.height()*0.50f, r.right, r.bottom);
            shadow.setColor(Color.argb(100, 0, 0, 0));
            canvas.drawRoundRect(new RectF(low.left + 8f, low.top + 10f, low.right + 8f, low.bottom + 10f), 18f, 18f, shadow);
            paint.setColor(Color.rgb(240, 242, 246));
            canvas.drawRoundRect(low, 18f, 18f, paint);
            paint.setColor(Color.rgb(180, 185, 195));
            canvas.drawRoundRect(low, 18f, 18f, stroke);

            boolean speakersPlaced = getPart("speaker").placed;
            if (!speakersPlaced) {
                paint.setColor(Color.rgb(20, 22, 26));
                canvas.drawRoundRect(new RectF(low.left + low.width()*0.04f, low.top + low.height()*0.08f,
                        low.left + low.width()*0.25f, low.bottom - low.height()*0.10f), 8f, 8f, paint);
                canvas.drawRoundRect(new RectF(low.right - low.width()*0.25f, low.top + low.height()*0.08f,
                        low.right - low.width()*0.04f, low.bottom - low.height()*0.10f), 8f, 8f, paint);
            }
            paint.setColor(Color.rgb(120, 125, 135));
            paint.setTextSize(r.height() * 0.04f);
            canvas.drawText("FlipStation", low.left + low.width()*0.56f, low.bottom - low.height()*0.06f, paint);
        }

        if (hingePlaced) {
            float midY = r.top + r.height() * 0.48f;
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, paint);
            paint.setColor(Color.rgb(130, 135, 145));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, stroke);
        }

        if (topPlaced) {
            RectF top = new RectF(r.left + r.width()*0.05f, r.top, r.right - r.width()*0.05f, r.top + r.height()*0.45f);
            shadow.setColor(Color.argb(100, 0, 0, 0));
            canvas.drawRoundRect(new RectF(top.left + 8f, top.top + 10f, top.right + 8f, top.bottom + 10f), 18f, 18f, shadow);
            paint.setColor(Color.rgb(245, 247, 250));
            canvas.drawRoundRect(top, 18f, 18f, paint);
            paint.setColor(Color.rgb(185, 190, 200));
            canvas.drawRoundRect(top, 18f, 18f, stroke);
        }
    }

    private DragPart getPart(String id) {
        for (DragPart p : parts) if (p.id.equals(id)) return p;
        return parts.get(0);
    }

    private void drawPlaced(Canvas canvas, DragPart p) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.50f;

        if (p.id.equals("topScreen")) {
            RectF sr = new RectF(c.left + c.width()*0.16f, c.top + c.height()*0.05f,
                    c.right - c.width()*0.16f, c.top + c.height()*0.40f);
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(sr, 8f, 8f, paint);
            paint.setColor(Color.rgb(70, 100, 130));
            canvas.drawRoundRect(sr, 8f, 8f, stroke);
            // оранжевый шлейф — уходит вниз
            paint.setColor(Color.rgb(240, 140, 40));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.05f, c.top + c.height()*0.38f,
                    c.centerX() + c.width()*0.05f, lowTop + c.height()*0.05f), 4f, 4f, paint);
        } else if (p.id.equals("bottomScreen")) {
            RectF sr = new RectF(c.centerX() - c.width()*0.30f, lowTop + c.height()*0.10f,
                    c.centerX() + c.width()*0.30f, c.bottom - c.height()*0.10f);
            // непрозрачный экран — перекрывает плату и батарею
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(sr, 8f, 8f, paint);
            paint.setColor(Color.rgb(70, 100, 130));
            canvas.drawRoundRect(sr, 8f, 8f, stroke);
        } else if (p.id.equals("board")) {
            float bw = c.width() * 0.42f, bh = c.height() * 0.30f;
            float bx = c.centerX() - bw / 2f, by = lowTop + c.height() * 0.10f;
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), 4f, 4f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(bx + 10f, by + 8f, bx + 30f, by + 28f, paint);
        } else if (p.id.equals("battery")) {
            float batX = c.left + c.width() * 0.08f;
            float batY = lowTop + c.height() * 0.22f;
            paint.setColor(Color.rgb(42, 42, 125));
            canvas.drawRoundRect(new RectF(batX, batY, batX + 60f, batY + 35f), 6f, 6f, paint);
            paint.setColor(Color.rgb(220, 220, 220));
            canvas.drawRect(batX + 60f, batY + 12f, batX + 68f, batY + 23f, paint);
        } else if (p.id.equals("speaker")) {
            RectF spL = new RectF(c.left + c.width()*0.04f, lowTop + c.height()*0.08f,
                    c.left + c.width()*0.25f, c.bottom - c.height()*0.10f);
            paint.setColor(Color.rgb(220, 224, 230));
            canvas.drawRoundRect(spL, 8f, 8f, paint);
            paint.setColor(Color.rgb(40, 44, 50));
            canvas.drawCircle(spL.centerX(), spL.centerY(), 10f, paint);

            RectF spR = new RectF(c.right - c.width()*0.25f, lowTop + c.height()*0.08f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.10f);
            paint.setColor(Color.rgb(220, 224, 230));
            canvas.drawRoundRect(spR, 8f, 8f, paint);
            paint.setColor(Color.rgb(40, 44, 50));
            canvas.drawCircle(spR.centerX(), spR.centerY(), 10f, paint);
        } else if (p.id.equals("padLeft")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + c.height()*0.08f,
                    c.left + c.width()*0.25f, c.bottom - c.height()*0.10f);
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(leftPad, 8f, 8f, paint);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(leftPad, 8f, 8f, stroke);
        } else if (p.id.equals("padRight")) {
            RectF rightPad = new RectF(c.right - c.width()*0.25f, lowTop + c.height()*0.08f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.10f);
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(rightPad, 8f, 8f, paint);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(rightPad, 8f, 8f, stroke);
        } else if (p.id.equals("btnDpad")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + c.height()*0.08f,
                    c.left + c.width()*0.25f, c.bottom - c.height()*0.10f);
            drawDpad(canvas, leftPad.centerX(), leftPad.centerY(), 1f);
        } else if (p.id.equals("btnABXY")) {
            RectF rightPad = new RectF(c.right - c.width()*0.25f, lowTop + c.height()*0.08f,
                    c.right - c.width()*0.04f, c.bottom - c.height()*0.10f);
            drawFaceButtons(canvas, rightPad.centerX(), rightPad.centerY(), 1f);
        } else if (p.id.equals("btnL")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.left + c.width()*0.10f, c.top + c.height()*0.02f,
                    c.left + c.width()*0.22f, c.top + c.height()*0.07f), 4f, 4f, paint);
        } else if (p.id.equals("btnR")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.right - c.width()*0.22f, c.top + c.height()*0.02f,
                    c.right - c.width()*0.10f, c.top + c.height()*0.07f), 4f, 4f, paint);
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
            paint.setColor(Color.rgb(240, 242, 246));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 10f, 10f, paint);
        } else if (p.id.equals("hinge")) {
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.centerY() - 6f, r.right - 6f, r.centerY() + 6f), 6f, 6f, paint);
        } else if (p.id.equals("top")) {
            paint.setColor(Color.rgb(245, 247, 250));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f), 10f, 10f, paint);
        } else if (p.id.equals("topScreen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(240, 140, 40));
            canvas.drawRoundRect(new RectF(r.centerX() - 6f, r.bottom - 10f, r.centerX() + 6f, r.bottom), 3f, 3f, paint);
        } else if (p.id.equals("bottomScreen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
        } else if (p.id.equals("board")) {
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(r.left + 14f, r.top + 14f, r.left + 34f, r.top + 34f, paint);
        } else if (p.id.equals("battery")) {
            paint.setColor(Color.rgb(42, 42, 125));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right - 4f, r.bottom - 6f), 4f, 4f, paint);
        } else if (p.id.equals("speaker")) {
            paint.setColor(Color.rgb(220, 224, 230));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(40, 44, 50));
            canvas.drawCircle(r.centerX(), r.centerY(), 10f, paint);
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
        }
        paint.setColor(Color.WHITE);
        paint.setTextSize(12f);
        canvas.drawText(p.name, r.left, r.top - 5f, paint);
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

    private void drawWires(Canvas canvas) {
        for (int i = 0; i < wireCount; i++) {
            float sx = wireStart.get(i)[0], sy = wireStart.get(i)[1];
            float ex = wireEnd.get(i)[0], ey = wireEnd.get(i)[1];
            paint.setColor(Color.rgb(220, 220, 230));
            canvas.drawCircle(sx, sy, 7f, paint);
            canvas.drawCircle(ex, ey, 7f, paint);
            if (i < wireDone) {
                paint.setColor(i == 0 ? Color.rgb(220, 70, 70) : Color.rgb(70, 170, 220));
                canvas.drawLine(sx, sy, ex, ey, stroke);
            }
        }
        if (activeWire >= 0) {
            float sx = wireStart.get(activeWire)[0], sy = wireStart.get(activeWire)[1];
            paint.setColor(activeWire == 0 ? Color.rgb(220, 70, 70) : Color.rgb(70, 170, 220));
            canvas.drawLine(sx, sy, curX, curY, stroke);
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
        curX = x; curY = y;
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            if (isDragStage(stage)) {
                List<String> ids = currentDragIds(stage);
                for (int i = parts.size() - 1; i >= 0; i--) {
                    DragPart p = parts.get(i);
                    if (p.placed || !ids.contains(p.id)) continue;
                    if (x >= p.x - 10 && x <= p.x + p.w + 10 && y >= p.y - 10 && y <= p.y + p.h + 10) {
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
                        if (screwsDone >= screwCount) stage = ST_BATTERY;
                        layoutParts();
                        invalidate();
                        return true;
                    }
                }
            } else if (stage == ST_WIRES) {
                for (int i = 0; i < wireCount; i++) {
                    if (i < wireDone) continue;
                    float sx = wireStart.get(i)[0], sy = wireStart.get(i)[1];
                    if (Math.hypot(x - sx, y - sy) < 30f) {
                        activeWire = i;
                        break;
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
            } else if (stage == ST_WIRES && activeWire >= 0) {
                invalidate();
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (dragging && dragIndex >= 0) {
                tryPlace(parts.get(dragIndex));
                dragIndex = -1;
                dragging = false;
                invalidate();
            } else if (stage == ST_WIRES && activeWire >= 0) {
                float ex = wireEnd.get(activeWire)[0], ey = wireEnd.get(activeWire)[1];
                if (Math.hypot(x - ex, y - ey) < 34f) {
                    wireDone++;
                    if (wireDone >= wireCount) stage = ST_BOTTOM_SCREEN;
                    layoutParts();
                }
                activeWire = -1;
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
                else if (stage == ST_TOP) stage = ST_TOP_SCREEN;
                else if (stage == ST_TOP_SCREEN) stage = ST_BOARD;
                else if (stage == ST_BOARD) stage = ST_SCREW;
                else if (stage == ST_BATTERY) stage = ST_WIRES;
                else if (stage == ST_BOTTOM_SCREEN) stage = ST_SPEAKERS;
                else if (stage == ST_SPEAKERS) stage = ST_PADS;
                else if (stage == ST_PADS) stage = ST_BUTTONS;
                else if (stage == ST_BUTTONS) stage = ST_STYLUS;
                else if (stage == ST_STYLUS) stage = ST_FLASH;
            }
        }
        layoutParts();
    }
}
