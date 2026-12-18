package com.restory.lite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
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

    private boolean inMenu = true;
    private final RectF playBtn = new RectF();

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
    private static final int ST_POWERED = 15;

    static class DragPart {
        String id, name;
        float x, y, w, h;
        boolean placed;
        RectF target = new RectF();
        DragPart(String id, String name, float w, float h) {
            this.id = id;
            this.name = name;
            this.w = w;
            this.h = h;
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
    private final RectF powerBtnRect = new RectF();
    private final List<float[]> screwPoints = new ArrayList<>();
    private final List<float[]> wireStart = new ArrayList<>();
    private final List<float[]> wireEnd = new ArrayList<>();

    private boolean layoutReady = false;
    private float time = 0f;
    private ValueAnimator pulseAnim;

    private boolean lidOpen = true;
    private float lidAnim = 1f;
    private int homePage = 0;
    private float swipeDx = 0f;
    private float swipeStartX = 0f;
    private boolean powered = false;

    public GameView(Context ctx) {
        super(ctx);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3f);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        shadow.setStyle(Paint.Style.FILL);

        parts.add(new DragPart("bottom", "НИЖНЯЯ ЧАСТЬ", 130f, 52f));
        parts.add(new DragPart("hinge", "ШАРНИР", 96f, 14f));
        parts.add(new DragPart("top", "ВЕРХНЯЯ ЧАСТЬ", 130f, 60f));
        parts.add(new DragPart("topScreen", "ЭКРАН + ШЛЕЙФ", 100f, 44f));
        parts.add(new DragPart("board", "ПЛАТА", 110f, 48f));
        parts.add(new DragPart("battery", "БАТАРЕЯ", 76f, 32f));
        parts.add(new DragPart("bottomScreen", "НИЖНИЙ ЭКРАН", 92f, 42f));
        parts.add(new DragPart("speaker", "ДИНАМИКИ", 76f, 32f));
        parts.add(new DragPart("padLeft", "ПАНЕЛЬ D-PAD", 50f, 44f));
        parts.add(new DragPart("padRight", "ПАНЕЛЬ ABXY", 50f, 44f));
        parts.add(new DragPart("btnDpad", "D-PAD", 40f, 40f));
        parts.add(new DragPart("btnABXY", "КНОПКИ", 40f, 40f));
        parts.add(new DragPart("btnL", "L", 34f, 18f));
        parts.add(new DragPart("btnR", "R", 34f, 18f));
        parts.add(new DragPart("btnSel", "SELECT", 32f, 15f));
        parts.add(new DragPart("btnStart", "START", 32f, 15f));
        parts.add(new DragPart("stylus", "СТИЛУС", 90f, 9f));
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
        if (stage == ST_HINGE) return "2. Шарнир по центру";
        if (stage == ST_TOP) return "3. Верхняя часть (с углублением под экран)";
        if (stage == ST_TOP_SCREEN) return "4. Верхний экран + шлейф";
        if (stage == ST_BOARD) return "5. Установи плату в углубление";
        if (stage == ST_SCREW) return "6. Закрути винты на плате (" + screwsDone + "/" + screwCount + ")";
        if (stage == ST_BATTERY) return "7. Поставь батарею в левое углубление";
        if (stage == ST_WIRES) return "8. Проведи красный и синий провода (" + wireDone + "/" + wireCount + ")";
        if (stage == ST_BOTTOM_SCREEN) return "9. Установи нижний экран";
        if (stage == ST_SPEAKERS) return "10. Установи динамики в боковые углубления";
        if (stage == ST_PADS) return "11. Поставь панели кнопок";
        if (stage == ST_BUTTONS) return "12. Установи кнопки";
        if (stage == ST_STYLUS) return "13. Положи стилус";
        if (stage == ST_FLASH) return "14. Прошивка (" + flashProgress + "/" + flashNeed + ")";
        if (stage == ST_DONE) return "Готово! Нажми ВКЛЮЧИТЬ";
        if (stage == ST_POWERED) return "Рабочий стол: тап по шарниру — крышка, свайп — листать, POWER — выкл";
        return "";
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        panelRect.set(w * 0.72f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.68f, w, h);

        float cw = w * 0.46f;
        float ch = h * 0.60f;
        float left = w * 0.12f;
        float top = h * 0.12f;
        caseRect.set(left, top, left + cw, top + ch);

        playBtn.set(w * 0.28f, h * 0.62f, w * 0.72f, h * 0.76f);

        layoutReady = true;
        computeTargets();
        layoutParts();
        layoutMinis();
        startPulse();
    }

    private void startPulse() {
        if (pulseAnim != null) return;
        pulseAnim = ValueAnimator.ofFloat(0f, 1f);
        pulseAnim.setDuration(1500);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.addUpdateListener(a -> {
            time = (float) a.getAnimatedValue();
            invalidate();
        });
        pulseAnim.start();
    }

    private void computeTargets() {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;

        float bw = c.width() * 0.38f, bh = lowH * 0.42f;
        float bx = c.centerX() - bw / 2f, by = lowTop + lowH * 0.16f;

        float batW = c.width() * 0.22f, batH = lowH * 0.34f;
        float batX = c.left + c.width() * 0.06f, batY = lowTop + lowH * 0.28f;

        float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
        float scrX = c.centerX() - scrW / 2f, scrY = lowTop + lowH * 0.20f;

        setTarget("bottom", c.left, lowTop, c.right, c.bottom);
        setTarget("hinge", c.centerX() - c.width()*0.22f, c.top + c.height()*0.48f,
                c.centerX() + c.width()*0.22f, c.top + c.height()*0.52f);
        setTarget("top", c.left + c.width()*0.04f, c.top, c.right - c.width()*0.04f, c.top + c.height()*0.47f);
        setTarget("topScreen", c.left + c.width()*0.14f, c.top + c.height()*0.08f,
                c.right - c.width()*0.14f, c.top + c.height()*0.42f);
        setTarget("board", bx, by, bx + bw, by + bh);
        setTarget("battery", batX, batY, batX + batW, batY + batH);
        setTarget("bottomScreen", scrX, scrY, scrX + scrW, scrY + scrH);
        setTarget("speaker", c.left + c.width()*0.06f, lowTop + lowH*0.30f,
                c.left + c.width()*0.24f, lowTop + lowH*0.62f);
        setTarget("padLeft", c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        setTarget("padRight", c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
        setTarget("btnDpad", c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        setTarget("btnABXY", c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
        setTarget("btnL", c.left + c.width()*0.10f, c.top + c.height()*0.02f,
                c.left + c.width()*0.22f, c.top + c.height()*0.07f);
        setTarget("btnR", c.right - c.width()*0.22f, c.top + c.height()*0.02f,
                c.right - c.width()*0.10f, c.top + c.height()*0.07f);
        setTarget("btnSel", c.centerX() - c.width()*0.18f, c.bottom - lowH*0.14f,
                c.centerX() - c.width()*0.02f, c.bottom - lowH*0.06f);
        setTarget("btnStart", c.centerX() + c.width()*0.02f, c.bottom - lowH*0.14f,
                c.centerX() + c.width()*0.18f, c.bottom - lowH*0.06f);
        setTarget("stylus", c.right - c.width()*0.22f, c.bottom - c.height()*0.12f,
                c.right - c.width()*0.04f, c.bottom - c.height()*0.08f);

        powerBtnRect.set(c.right - c.width()*0.06f, lowTop + lowH*0.06f,
                c.right - c.width()*0.01f, lowTop + lowH*0.16f);
    }

    private void setTarget(String id, float l, float t, float r, float b) {
        for (DragPart p : parts) {
            if (p.id.equals(id)) {
                p.target.set(l, t, r, b);
                return;
            }
        }
    }

    private void layoutParts() {
        if (!layoutReady) return;
        float h = getHeight();
        List<String> ids = currentDragIds(stage);
        float panelLeft = panelRect.left + 14f;
        float panelTop = panelRect.top + h * 0.10f;
        float gap = h * 0.105f;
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
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float bw = c.width() * 0.38f, bh = lowH * 0.42f;
        float bx = c.centerX() - bw / 2f, by = lowTop + lowH * 0.16f;

        screwPoints.add(new float[]{bx + 8f, by + 8f});
        screwPoints.add(new float[]{bx + bw - 8f, by + 8f});
        screwPoints.add(new float[]{bx + 8f, by + bh - 8f});
        screwPoints.add(new float[]{bx + bw - 8f, by + bh - 8f});

        float batX = c.left + c.width() * 0.06f;
        float batY = lowTop + lowH * 0.28f;
        float batW = c.width() * 0.22f, batH = lowH * 0.34f;
        wireStart.add(new float[]{batX + batW * 0.8f, batY + batH * 0.3f});
        wireEnd.add(new float[]{bx + 6f, by + bh * 0.4f});
        wireStart.add(new float[]{batX + batW * 0.8f, batY + batH * 0.7f});
        wireEnd.add(new float[]{bx + 6f, by + bh * 0.75f});

        generateFlashGrid();
    }

    private void generateFlashGrid() {
        flashSymbols.clear();
        String chars = "ABCDEF0123456789";
        for (int i = 0; i < 12; i++) flashSymbols.add(chars.charAt(rnd.nextInt(chars.length())));
        flashTargetIndex = rnd.nextInt(flashSymbols.size());
    }

    private void drawDetailedBackground(Canvas canvas, float w, float h) {
        // === СТЕНА ===
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.68f,
                Color.rgb(168, 174, 184), Color.rgb(122, 128, 140), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.68f, paint);
        paint.setShader(null);

        // Обои — вертикальные полосы
        paint.setColor(Color.argb(18, 255, 255, 255));
        for (float sx = 0; sx < w; sx += w * 0.09f) {
            canvas.drawRect(sx, 0, sx + 2f, h * 0.68f, paint);
        }
        // Плинтус
        paint.setColor(Color.rgb(90, 96, 108));
        canvas.drawRect(0, h * 0.645f, w, h * 0.68f, paint);
        paint.setColor(Color.rgb(125, 132, 146));
        canvas.drawRect(0, h * 0.645f, w, h * 0.655f, paint);
        paint.setColor(Color.argb(70, 0, 0, 0));
        canvas.drawRect(0, h * 0.672f, w, h * 0.68f, paint);

        // === СТОЛ ===
        paint.setShader(new LinearGradient(0, h * 0.68f, 0, h,
                Color.rgb(176, 130, 90), Color.rgb(112, 76, 48), Shader.TileMode.CLAMP));
        canvas.drawRect(tableRect, paint);
        paint.setShader(null);

        // Передняя кромка стола
        paint.setShader(new LinearGradient(0, h * 0.68f, 0, h * 0.71f,
                Color.rgb(200, 152, 108), Color.rgb(140, 100, 66), Shader.TileMode.CLAMP));
        canvas.drawRect(0, h * 0.68f, w, h * 0.71f, paint);
        paint.setShader(null);

        // Древесные прожилки
        paint.setColor(Color.argb(35, 60, 38, 20));
        for (int i = 0; i < 14; i++) {
            float y = h * 0.72f + i * (h * 0.02f);
            float off = (i % 3) * w * 0.07f;
            canvas.drawLine(off, y, w * 0.72f, y + 2f, stroke);
        }
        // Тени на столе
        paint.setColor(Color.argb(55, 0, 0, 0));
        canvas.drawRect(0, h * 0.71f, w * 0.72f, h * 0.72f, paint);

        // Виньетка
        paint.setShader(new RadialGradient(w * 0.45f, h * 0.45f, w * 0.75f,
                new int[]{Color.argb(0, 0, 0, 0), Color.argb(70, 0, 0, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!layoutReady) return;

        if (inMenu) {
            drawMenu(canvas);
            return;
        }

        float w = getWidth(), h = getHeight();

        drawDetailedBackground(canvas, w, h);

        // Панель деталей
        paint.setShader(new LinearGradient(panelRect.left, 0, panelRect.right, 0,
                Color.rgb(48, 52, 64), Color.rgb(28, 32, 42), Shader.TileMode.CLAMP));
        canvas.drawRect(panelRect, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(90, 98, 120));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 3f, paint);
        paint.setColor(Color.rgb(60, 66, 84));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.left + 3f, panelRect.bottom, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.055f);
        canvas.drawText("ДЕТАЛИ", panelRect.left + 18f, panelRect.top + h * 0.075f, paint);
        paint.setColor(Color.rgb(180, 190, 210));
        paint.setTextSize(h * 0.03f);
        canvas.drawText("СТОЛ", 18f, h * 0.96f, paint);

        // Подсказка
        paint.setColor(Color.argb(70, 120, 180, 255));
        canvas.drawRoundRect(new RectF(10f, h * 0.04f, w * 0.70f, h * 0.10f), 8f, 8f, paint);
        paint.setColor(Color.rgb(235, 240, 250));
        paint.setTextSize(h * 0.030f);
        canvas.drawText(hintText(), 22f, h * 0.08f, paint);

        if (stage == ST_POWERED) {
            drawPowerMode(canvas, w, h);
            return;
        }

        drawConsoleBase(canvas, caseRect);
        drawPartIfPlaced(canvas, "topScreen");
        drawPartIfPlaced(canvas, "board");

        if (stage >= ST_SCREW && stage <= ST_WIRES) drawScrews(canvas);
        drawPartIfPlaced(canvas, "battery");
        if (stage >= ST_WIRES && stage < ST_BOTTOM_SCREEN) drawWires(canvas);
        drawPartIfPlaced(canvas, "bottomScreen");
        drawPartIfPlaced(canvas, "speaker");
        drawPartIfPlaced(canvas, "padLeft");
        drawPartIfPlaced(canvas, "padRight");
        drawPartIfPlaced(canvas, "btnDpad");
        drawPartIfPlaced(canvas, "btnABXY");
        drawPartIfPlaced(canvas, "btnL");
        drawPartIfPlaced(canvas, "btnR");
        drawPartIfPlaced(canvas, "btnSel");
        drawPartIfPlaced(canvas, "btnStart");
        drawPartIfPlaced(canvas, "stylus");

        if (dragging && dragIndex >= 0) {
            DragPart p = parts.get(dragIndex);
            paint.setColor(Color.argb((int)(60 + 60 * time), 120, 220, 255));
            canvas.drawRoundRect(p.target, 8f, 8f, paint);
            paint.setColor(Color.argb(220, 150, 240, 255));
            stroke.setStrokeWidth(2.5f);
            canvas.drawRoundRect(p.target, 8f, 8f, stroke);
            stroke.setStrokeWidth(3f);
        }

        List<String> ids = currentDragIds(stage);
        for (DragPart p : parts) {
            if (!p.placed && ids.contains(p.id)) drawDraggable(canvas, p);
        }

        if (stage == ST_FLASH) drawFlashOverlay(canvas, w, h);
        if (stage == ST_DONE) drawDoneButton(canvas, w, h);
    }

    private void drawMenu(Canvas canvas) {
        float w = getWidth(), h = getHeight();

        paint.setShader(new LinearGradient(0, 0, 0, h,
                Color.rgb(22, 28, 44), Color.rgb(10, 14, 24), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        paint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, w * 0.55f,
                new int[]{Color.argb(70, 90, 150, 255), Color.argb(0, 90, 150, 255)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        paint.setColor(Color.rgb(235, 242, 255));
        paint.setTextSize(h * 0.11f);
        canvas.drawText("ReStory", w * 0.5f - h * 0.27f, h * 0.34f, paint);

        paint.setColor(Color.rgb(120, 180, 255));
        paint.setTextSize(h * 0.045f);
        canvas.drawText("FLIPSTATION BUILD SIMULATOR", w * 0.5f - h * 0.30f, h * 0.42f, paint);

        paint.setColor(Color.argb((int)(40 + 40 * time), 70, 180, 255));
        canvas.drawRoundRect(new RectF(playBtn.left - 6f, playBtn.top - 6f,
                playBtn.right + 6f, playBtn.bottom + 6f), 16f, 16f, paint);

        paint.setShader(new LinearGradient(playBtn.left, playBtn.top, playBtn.right, playBtn.bottom,
                Color.rgb(70, 180, 255), Color.rgb(35, 120, 220), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(playBtn, 14f, 14f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(190, 225, 255));
        canvas.drawRoundRect(playBtn, 14f, 14f, stroke);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.07f);
        canvas.drawText("ИГРАТЬ", playBtn.left + h * 0.15f, playBtn.centerY() + h * 0.025f, paint);

        paint.setColor(Color.rgb(130, 140, 165));
        paint.setTextSize(h * 0.032f);
        canvas.drawText("Собери консоль · прошей · включи", w * 0.5f - h * 0.29f, h * 0.86f, paint);
    }

    private void drawPowerMode(Canvas canvas, float w, float h) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float low = lidAnim; // 1 = открыта, 0 = закрыта

        // Нижняя часть
        RectF lowRect = new RectF(c.left, lowTop, c.right, c.bottom);
        shadow.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(lowRect.left + 6f, lowRect.top + 10f, lowRect.right + 6f, lowRect.bottom + 10f), 16f, 16f, shadow);
        paint.setShader(new LinearGradient(lowRect.left, lowRect.top, lowRect.right, lowRect.bottom,
                Color.rgb(255, 255, 255), Color.rgb(228, 231, 238), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(lowRect, 16f, 16f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(180, 185, 195));
        canvas.drawRoundRect(lowRect, 16f, 16f, stroke);

        // LED
        paint.setColor(powered ? Color.rgb(80, 230, 120) : Color.rgb(70, 74, 80));
        canvas.drawCircle(lowRect.right - 16f, lowRect.top + 14f, 4f, paint);
        if (powered) {
            paint.setColor(Color.argb(90, 80, 230, 120));
            canvas.drawCircle(lowRect.right - 16f, lowRect.top + 14f, 9f + 3f * time, paint);
        }

        drawSpeakersAndPadsPlaced(canvas, c, lowTop);
        drawBottomScreenLive(canvas, c, lowTop);
        drawPowerButton(canvas, powerBtnRect, powered);

        // Шарнир
        float midY = c.top + c.height() * 0.50f;
        paint.setShader(new LinearGradient(0, midY - 6f, 0, midY + 6f,
                Color.rgb(220, 224, 232), Color.rgb(150, 155, 168), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.24f, midY - 6f,
                c.centerX() + c.width()*0.24f, midY + 6f), 6f, 6f, paint);
        paint.setShader(null);

        // === СЭНДВИЧ: верхняя часть ложится точно на нижнюю ===
        float fullTopH = c.height() * 0.47f;
        float restTop = lowTop + 6f; // куда ложится при закрытии (на верх нижней части)
        float openTopY = c.top;      // верхнее положение
        float openBottomY = c.top + fullTopH;

        // интерполяция положения и высоты
        float topBottomY = openBottomY + (restTop - openBottomY) * (1f - low);
        float topTopY = openTopY + (restTop - openTopY) * (1f - low) + (openTopY - openTopY);
        // при закрытии высота сжимается до толщины корпуса
        float foldedH = c.height() * 0.09f;
        float topH = fullTopH + (foldedH - fullTopH) * (1f - low);
        topTopY = topBottomY - topH;

        RectF top = new RectF(c.left + c.width()*0.04f, topTopY, c.right - c.width()*0.04f, topBottomY);
        shadow.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(top.left + 6f, top.top + 8f, top.right + 6f, top.bottom + 8f), 16f, 16f, shadow);
        paint.setShader(new LinearGradient(top.left, top.top, top.right, top.bottom,
                Color.rgb(255, 255, 255), Color.rgb(232, 235, 242), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(top, 16f, 16f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(185, 190, 200));
        canvas.drawRoundRect(top, 16f, 16f, stroke);

        if (low > 0.4f) drawTopScreenLive(canvas, top);

        paint.setColor(Color.argb(70, 120, 180, 255));
        canvas.drawRoundRect(new RectF(10f, h * 0.90f, w * 0.70f, h * 0.97f), 8f, 8f, paint);
        paint.setColor(Color.rgb(235, 240, 250));
        paint.setTextSize(h * 0.030f);
        canvas.drawText(hintText(), 22f, h * 0.945f, paint);
    }

    private void drawPowerButton(Canvas canvas, RectF r, boolean on) {
        shadow.setColor(Color.argb(80, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 2f, r.top + 3f, r.right + 2f, r.bottom + 3f), 6f, 6f, shadow);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                on ? Color.rgb(200, 205, 215) : Color.rgb(150, 154, 164),
                on ? Color.rgb(150, 155, 168) : Color.rgb(110, 114, 124),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, 6f, 6f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(90, 94, 106));
        canvas.drawRoundRect(r, 6f, 6f, stroke);

        float cx = r.centerX(), cy = r.centerY();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(on ? Color.rgb(60, 180, 90) : Color.rgb(60, 64, 72));
        canvas.drawArc(new RectF(cx - 7f, cy - 7f, cx + 7f, cy + 7f), -60f, 300f, false, paint);
        canvas.drawLine(cx, cy - 8f, cx, cy - 1f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(3f);
    }

    private void drawSpeakersAndPadsPlaced(Canvas canvas, RectF c, float lowTop) {
        float lowH = c.bottom - lowTop;
        drawSpeaker(canvas, c.left + c.width()*0.12f, lowTop + lowH*0.44f);
        drawSpeaker(canvas, c.right - c.width()*0.12f, lowTop + lowH*0.44f);
    }

    private void drawTopScreenLive(Canvas canvas, RectF top) {
        RectF sr = new RectF(top.left + top.width()*0.18f, top.top + top.height()*0.14f,
                top.right - top.width()*0.18f, top.bottom - top.height()*0.16f);
        drawScreen(canvas, sr);
        if (powered) {
            paint.setColor(Color.rgb(30, 100, 200));
            canvas.drawRoundRect(new RectF(sr.left + 4f, sr.top + 4f, sr.right - 4f, sr.top + 22f), 4f, 4f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(10f);
            canvas.drawText("FlipStation OS", sr.left + 10f, sr.top + 16f, paint);
            int cols = 3, rows = 2;
            float cw = (sr.width() - 20f) / cols;
            float ch = (sr.height() - 40f) / rows;
            for (int i = 0; i < cols * rows; i++) {
                int row = i / cols, col = i % cols;
                float x = sr.left + 10f + col * cw + cw/2f - 8f;
                float y = sr.top + 30f + row * ch + ch/2f - 8f;
                paint.setColor(Color.rgb(60 + i * 15, 120, 220));
                canvas.drawRoundRect(new RectF(x, y, x + 16f, y + 16f), 4f, 4f, paint);
            }
        }
    }

    private void drawBottomScreenLive(Canvas canvas, RectF c, float lowTop) {
        float lowH = c.bottom - lowTop;
        float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
        float scrX = c.centerX() - scrW / 2f, scrY = lowTop + lowH * 0.20f;
        RectF sr = new RectF(scrX, scrY, scrX + scrW, scrY + scrH);
        drawScreen(canvas, sr);

        if (powered) {
            int totalPages = 3;
            int page = Math.max(0, Math.min(totalPages - 1, homePage));
            paint.setColor(Color.rgb(25, 90, 180));
            canvas.drawRoundRect(new RectF(sr.left + 3f, sr.top + 3f, sr.right - 3f, sr.top + 16f), 3f, 3f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(9f);
            canvas.drawText("Страница " + (page + 1) + "/" + totalPages, sr.left + 8f, sr.top + 13f, paint);

            int cols = 4, rows = 2;
            float cw = (sr.width() - 16f) / cols;
            float ch = (sr.height() - 30f) / rows;
            int[] colors = {0xFF4A90E2, 0xFFE24A4A, 0xFF4AE28C, 0xFFE2C64A,
                    0xFF9B4AE2, 0xFF4AE2D8, 0xFFE28C4A, 0xFF888888};
            for (int i = 0; i < cols * rows; i++) {
                int row = i / cols, col = i % cols;
                int realIdx = page * cols * rows + i;
                float x = sr.left + 8f + col * cw + cw/2f - 10f + swipeDx * 0.3f;
                float y = sr.top + 22f + row * ch + ch/2f - 10f;
                paint.setColor(colors[(realIdx + page) % colors.length]);
                canvas.drawRoundRect(new RectF(x, y, x + 20f, y + 20f), 5f, 5f, paint);
                paint.setColor(Color.argb(120, 255, 255, 255));
                canvas.drawRoundRect(new RectF(x + 2f, y + 2f, x + 10f, y + 8f), 2f, 2f, paint);
            }
            float dotY = sr.bottom - 8f;
            for (int i = 0; i < totalPages; i++) {
                paint.setColor(i == page ? Color.WHITE : Color.argb(90, 255, 255, 255));
                canvas.drawCircle(sr.centerX() + (i - 1) * 10f, dotY, 2.5f, paint);
            }
        } else {
            paint.setColor(Color.rgb(10, 14, 22));
            canvas.drawRoundRect(sr, 5f, 5f, paint);
        }
    }

    private void drawDoneButton(Canvas canvas, float w, float h) {
        RectF btn = new RectF(w * 0.20f, h * 0.80f, w * 0.60f, h * 0.88f);
        int alpha = (int)(60 + 40 * time);
        paint.setColor(Color.argb(alpha, 60, 200, 120));
        canvas.drawRoundRect(new RectF(btn.left - 4f, btn.top - 4f, btn.right + 4f, btn.bottom + 4f), 12f, 12f, paint);
        paint.setShader(new LinearGradient(btn.left, btn.top, btn.left, btn.bottom,
                Color.rgb(70, 200, 120), Color.rgb(40, 150, 90), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(btn, 10f, 10f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.045f);
        canvas.drawText("ВКЛЮЧИТЬ", btn.centerX() - h * 0.10f, btn.centerY() + h * 0.015f, paint);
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
            canvas.drawRoundRect(new RectF(r.left, r.top + r.height()*0.55f, r.right, r.bottom), 14f, 14f, paint);
        } else {
            RectF low = new RectF(r.left, r.top + r.height()*0.52f, r.right, r.bottom);
            float lowH = low.height();

            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(low.left + 6f, low.top + 8f, low.right + 6f, low.bottom + 8f), 16f, 16f, shadow);

            paint.setShader(new LinearGradient(low.left, low.top, low.right, low.bottom,
                    Color.rgb(255, 255, 255), Color.rgb(228, 231, 238), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(low, 16f, 16f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(180, 185, 195));
            canvas.drawRoundRect(low, 16f, 16f, stroke);

            // Углубления нижней части
            boolean boardPlaced = getPart("board").placed;
            boolean batPlaced = getPart("battery").placed;
            boolean spkPlaced = getPart("speaker").placed;

            float bw = r.width() * 0.38f, bh = lowH * 0.42f;
            float bx = r.centerX() - bw / 2f, by = low.top + lowH * 0.16f;
            if (!boardPlaced) drawRecess(canvas, new RectF(bx - 4f, by - 4f, bx + bw + 4f, by + bh + 4f), 6f);

            float batW = r.width() * 0.22f, batH = lowH * 0.34f;
            float batX = r.left + r.width() * 0.06f, batY = low.top + lowH * 0.28f;
            if (!batPlaced) drawRecess(canvas, new RectF(batX - 3f, batY - 3f, batX + batW + 3f, batY + batH + 3f), 5f);

            if (!spkPlaced) {
                float spkCy = low.top + lowH * 0.44f;
                drawCircularRecess(canvas, r.left + r.width()*0.12f, spkCy, 15f);
                drawCircularRecess(canvas, r.right - r.width()*0.12f, spkCy, 15f);
            }

            paint.setColor(Color.rgb(120, 125, 135));
            paint.setTextSize(r.height() * 0.032f);
            canvas.drawText("FlipStation", low.left + low.width()*0.42f, low.bottom - low.height()*0.08f, paint);
        }

        if (hingePlaced) {
            float midY = r.top + r.height() * 0.50f;
            paint.setShader(new LinearGradient(0, midY - 6f, 0, midY + 6f,
                    Color.rgb(220, 224, 232), Color.rgb(150, 155, 168), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(130, 135, 145));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, stroke);
        }

        if (topPlaced) {
            RectF top = new RectF(r.left + r.width()*0.04f, r.top, r.right - r.width()*0.04f, r.top + r.height()*0.47f);
            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(top.left + 6f, top.top + 8f, top.right + 6f, top.bottom + 8f), 16f, 16f, shadow);
            paint.setShader(new LinearGradient(top.left, top.top, top.right, top.bottom,
                    Color.rgb(255, 255, 255), Color.rgb(232, 235, 242), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(top, 16f, 16f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(185, 190, 200));
            canvas.drawRoundRect(top, 16f, 16f, stroke);

            // === УГЛУБЛЕНИЕ ПОД ВЕРХНИЙ ЭКРАН ===
            if (!getPart("topScreen").placed) {
                RectF recess = new RectF(
                        r.left + r.width()*0.10f, r.top + r.height()*0.04f,
                        r.right - r.width()*0.10f, r.top + r.height()*0.42f);
                drawRecess(canvas, recess, 6f);
            }
        }
    }

    private void drawRecess(Canvas canvas, RectF r, float radius) {
        paint.setColor(Color.rgb(170, 175, 188));
        canvas.drawRoundRect(r, radius, radius, paint);
        paint.setColor(Color.rgb(198, 202, 212));
        canvas.drawRoundRect(new RectF(r.left + 2f, r.top + 2f, r.right - 2f, r.bottom - 2f), radius - 1f, radius - 1f, paint);
        paint.setColor(Color.argb(40, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 2f, r.top + 2f, r.right - 2f, r.top + 6f), 2f, 2f, paint);
    }

    private void drawCircularRecess(Canvas canvas, float cx, float cy, float radius) {
        paint.setColor(Color.rgb(170, 175, 188));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setColor(Color.rgb(198, 202, 212));
        canvas.drawCircle(cx, cy, radius - 2f, paint);
        paint.setColor(Color.argb(40, 0, 0, 0));
        canvas.drawCircle(cx, cy - 2f, radius - 4f, paint);
        paint.setColor(Color.rgb(198, 202, 212));
        canvas.drawCircle(cx, cy, radius - 4f, paint);
    }

    private DragPart getPart(String id) {
        for (DragPart p : parts) {
            if (p.id.equals(id)) return p;
        }
        return parts.get(0);
    }

    private void drawPlaced(Canvas canvas, DragPart p) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        boolean bottomScreenPlaced = getPart("bottomScreen").placed;

        if (p.id.equals("topScreen")) {
            RectF sr = new RectF(c.left + c.width()*0.14f, c.top + c.height()*0.08f,
                    c.right - c.width()*0.14f, c.top + c.height()*0.42f);
            drawScreen(canvas, sr);
            if (!bottomScreenPlaced) {
                paint.setColor(Color.rgb(245, 145, 45));
                canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.045f, c.top + c.height()*0.42f,
                        c.centerX() + c.width()*0.045f, lowTop + lowH*0.08f), 3f, 3f, paint);
                paint.setColor(Color.rgb(200, 100, 20));
                canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.045f, c.top + c.height()*0.42f,
                        c.centerX() + c.width()*0.045f, lowTop + lowH*0.08f), 3f, 3f, stroke);
            }
        } else if (p.id.equals("bottomScreen")) {
            float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
            RectF sr = new RectF(c.centerX() - scrW/2f, lowTop + lowH*0.20f,
                    c.centerX() + scrW/2f, lowTop + lowH*0.20f + scrH);
            drawScreen(canvas, sr);
        } else if (p.id.equals("board")) {
            float bw = c.width() * 0.38f, bh = lowH * 0.42f;
            float bx = c.centerX() - bw / 2f, by = lowTop + lowH * 0.16f;
            paint.setShader(new LinearGradient(bx, by, bx + bw, by + bh,
                    Color.rgb(30, 130, 65), Color.rgb(15, 90, 40), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), 4f, 4f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(bx + 7f, by + 6f, bx + 21f, by + 20f, paint);
            paint.setColor(Color.rgb(70, 70, 80));
            canvas.drawRect(bx + bw - 26f, by + 6f, bx + bw - 8f, by + 18f, paint);
            paint.setColor(Color.rgb(180, 200, 100));
            stroke.setStrokeWidth(1.5f);
            canvas.drawLine(bx + 21f, by + 13f, bx + bw - 26f, by + 13f, stroke);
            stroke.setStrokeWidth(3f);
        } else if (p.id.equals("battery")) {
            float batW = c.width() * 0.22f, batH = lowH * 0.34f;
            float batX = c.left + c.width() * 0.06f, batY = lowTop + lowH * 0.28f;
            paint.setShader(new LinearGradient(batX, batY, batX, batY + batH,
                    Color.rgb(70, 70, 170), Color.rgb(30, 30, 90), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(batX, batY, batX + batW, batY + batH), 5f, 5f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(220, 220, 230));
            canvas.drawRect(batX + batW, batY + batH*0.35f, batX + batW + 5f, batY + batH*0.65f, paint);
        } else if (p.id.equals("speaker")) {
            drawSpeaker(canvas, c.left + c.width()*0.12f, lowTop + lowH*0.44f);
            drawSpeaker(canvas, c.right - c.width()*0.12f, lowTop + lowH*0.44f);
        } else if (p.id.equals("padLeft")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                    c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
            paint.setShader(new LinearGradient(leftPad.left, leftPad.top, leftPad.right, leftPad.bottom,
                    Color.rgb(225, 228, 234), Color.rgb(195, 198, 206), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(leftPad, 8f, 8f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(leftPad, 8f, 8f, stroke);
        } else if (p.id.equals("padRight")) {
            RectF rightPad = new RectF(c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                    c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
            paint.setShader(new LinearGradient(rightPad.left, rightPad.top, rightPad.right, rightPad.bottom,
                    Color.rgb(225, 228, 234), Color.rgb(195, 198, 206), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rightPad, 8f, 8f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(150, 155, 165));
            canvas.drawRoundRect(rightPad, 8f, 8f, stroke);
        } else if (p.id.equals("btnDpad")) {
            RectF leftPad = new RectF(c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                    c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
            drawDpad(canvas, leftPad.centerX(), leftPad.centerY(), 1f);
        } else if (p.id.equals("btnABXY")) {
            RectF rightPad = new RectF(c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                    c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
            drawFaceButtons(canvas, rightPad.centerX(), rightPad.centerY(), 1f);
        } else if (p.id.equals("btnL")) {
            drawShoulder(canvas, c.left + c.width()*0.10f, c.top + c.height()*0.02f,
                    c.left + c.width()*0.22f, c.top + c.height()*0.07f);
        } else if (p.id.equals("btnR")) {
            drawShoulder(canvas, c.right - c.width()*0.22f, c.top + c.height()*0.02f,
                    c.right - c.width()*0.10f, c.top + c.height()*0.07f);
        } else if (p.id.equals("btnSel")) {
            paint.setShader(new LinearGradient(0, c.bottom - lowH*0.14f, 0, c.bottom - lowH*0.06f,
                    Color.rgb(210, 214, 222), Color.rgb(170, 174, 184), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.18f, c.bottom - lowH*0.14f,
                    c.centerX() - c.width()*0.02f, c.bottom - lowH*0.06f), 4f, 4f, paint);
            paint.setShader(null);
        } else if (p.id.equals("btnStart")) {
            paint.setShader(new LinearGradient(0, c.bottom - lowH*0.14f, 0, c.bottom - lowH*0.06f,
                    Color.rgb(210, 214, 222), Color.rgb(170, 174, 184), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(c.centerX() + c.width()*0.02f, c.bottom - lowH*0.14f,
                    c.centerX() + c.width()*0.18f, c.bottom - lowH*0.06f), 4f, 4f, paint);
            paint.setShader(null);
        } else if (p.id.equals("stylus")) {
            float sx = c.right - c.width()*0.22f, sy = c.bottom - c.height()*0.12f;
            float ex = c.right - c.width()*0.04f, ey = c.bottom - c.height()*0.08f;
            paint.setShader(new LinearGradient(sx, sy, ex, ey,
                    Color.rgb(230, 234, 242), Color.rgb(170, 174, 186), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(sx, sy, ex, ey), 4f, 4f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(90, 94, 106));
            canvas.drawCircle(ex, ey + 2f, 3f, paint);
        }
    }

    private void drawScreen(Canvas canvas, RectF sr) {
        paint.setColor(Color.rgb(40, 44, 52));
        canvas.drawRoundRect(new RectF(sr.left - 4f, sr.top - 4f, sr.right + 4f, sr.bottom + 4f), 8f, 8f, paint);
        paint.setShader(new LinearGradient(sr.left, sr.top, sr.right, sr.bottom,
                Color.rgb(18, 28, 45), Color.rgb(8, 12, 20), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(sr, 5f, 5f, paint);
        paint.setShader(null);
        Path gloss = new Path();
        gloss.moveTo(sr.left, sr.top);
        gloss.lineTo(sr.right, sr.top);
        gloss.lineTo(sr.left, sr.bottom);
        gloss.close();
        paint.setColor(Color.argb(28, 255, 255, 255));
        canvas.drawPath(gloss, paint);
        paint.setColor(Color.rgb(80, 110, 140));
        canvas.drawRoundRect(sr, 5f, 5f, stroke);
    }

    private void drawSpeaker(Canvas canvas, float cx, float cy) {
        paint.setColor(Color.rgb(225, 228, 234));
        canvas.drawCircle(cx, cy, 13f, paint);
        paint.setColor(Color.rgb(40, 44, 50));
        canvas.drawCircle(cx, cy, 7f, paint);
        paint.setColor(Color.rgb(80, 85, 95));
        canvas.drawCircle(cx, cy, 3.5f, paint);
    }

    private void drawShoulder(Canvas canvas, float l, float t, float r, float b) {
        paint.setShader(new LinearGradient(0, t, 0, b,
                Color.rgb(220, 224, 232), Color.rgb(160, 164, 176), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(l, t, r, b), 5f, 5f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(130, 134, 146));
        canvas.drawRoundRect(new RectF(l, t, r, b), 5f, 5f, stroke);
    }

    private void drawDpad(Canvas canvas, float cx, float cy, float scale) {
        float s = 20f * scale;
        paint.setColor(Color.rgb(20, 22, 28));
        canvas.drawRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), 6f, 6f, paint);
        paint.setShader(new LinearGradient(cx - s, cy - s, cx + s, cy + s,
                Color.rgb(225, 228, 234), Color.rgb(170, 174, 184), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(cx - s*0.36f, cy - s*0.9f, cx + s*0.36f, cy + s*0.9f), 4f, 4f, paint);
        canvas.drawRoundRect(new RectF(cx - s*0.9f, cy - s*0.36f, cx + s*0.9f, cy + s*0.36f), 4f, 4f, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(100, 255, 255, 255));
        canvas.drawRect(cx - s*0.28f, cy - s*0.85f, cx + s*0.28f, cy - s*0.70f, paint);
    }

    private void drawFaceButtons(Canvas canvas, float cx, float cy, float scale) {
        float s = 22f * scale;
        paint.setColor(Color.rgb(20, 22, 28));
        canvas.drawRoundRect(new RectF(cx - s, cy - s, cx + s, cy + s), 8f, 8f, paint);
        int[] colors = {Color.rgb(90, 170, 240), Color.rgb(230, 90, 90),
                Color.rgb(90, 200, 120), Color.rgb(240, 200, 90)};
        float[][] pos = {
                {cx, cy - s*0.55f}, {cx, cy + s*0.55f},
                {cx - s*0.55f, cy}, {cx + s*0.55f, cy}
        };
        for (int i = 0; i < 4; i++) {
            paint.setShader(new RadialGradient(pos[i][0], pos[i][1], s*0.30f,
                    new int[]{colors[i], darker(colors[i], 0.6f)},
                    null, Shader.TileMode.CLAMP));
            canvas.drawCircle(pos[i][0], pos[i][1], s*0.28f, paint);
            paint.setShader(null);
            paint.setColor(Color.argb(120, 255, 255, 255));
            canvas.drawCircle(pos[i][0] - s*0.08f, pos[i][1] - s*0.08f, s*0.08f, paint);
        }
    }

    private int darker(int color, float f) {
        return Color.rgb((int)(Color.red(color)*f), (int)(Color.green(color)*f), (int)(Color.blue(color)*f));
    }

    private void drawDraggable(Canvas canvas, DragPart p) {
        RectF r = new RectF(p.x, p.y, p.x + p.w, p.y + p.h);
        shadow.setColor(Color.argb(110, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f), 9f, 9f, shadow);
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                Color.rgb(70, 78, 100), Color.rgb(48, 54, 72), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, 9f, 9f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(110, 118, 145));
        canvas.drawRoundRect(r, 9f, 9f, stroke);

        if (p.id.equals("bottom") || p.id.equals("top")) {
            paint.setColor(Color.rgb(245, 247, 250));
            canvas.drawRoundRect(new RectF(r.left + 5f, r.top + 5f, r.right - 5f, r.bottom - 5f), 10f, 10f, paint);
        } else if (p.id.equals("hinge")) {
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.left + 5f, r.centerY() - 5f, r.right - 5f, r.centerY() + 5f), 5f, 5f, paint);
        } else if (p.id.equals("topScreen") || p.id.equals("bottomScreen")) {
            paint.setColor(Color.rgb(10, 18, 30));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            if (p.id.equals("topScreen")) {
                paint.setColor(Color.rgb(240, 140, 40));
                canvas.drawRoundRect(new RectF(r.centerX() - 5f, r.bottom - 9f, r.centerX() + 5f, r.bottom), 3f, 3f, paint);
            }
        } else if (p.id.equals("board")) {
            paint.setColor(Color.rgb(20, 100, 50));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(r.left + 12f, r.top + 12f, r.left + 28f, r.top + 28f, paint);
        } else if (p.id.equals("battery")) {
            paint.setColor(Color.rgb(42, 42, 125));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 5f, r.right - 4f, r.bottom - 5f), 4f, 4f, paint);
        } else if (p.id.equals("speaker")) {
            paint.setColor(Color.rgb(220, 224, 230));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 6f, 6f, paint);
            paint.setColor(Color.rgb(40, 44, 50));
            canvas.drawCircle(r.centerX() - 10f, r.centerY(), 6f, paint);
            canvas.drawCircle(r.centerX() + 10f, r.centerY(), 6f, paint);
        } else if (p.id.equals("padLeft") || p.id.equals("padRight")) {
            paint.setColor(Color.rgb(205, 208, 214));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 8f, 8f, paint);
        } else if (p.id.equals("btnDpad")) {
            drawDpad(canvas, r.centerX(), r.centerY(), 0.55f);
        } else if (p.id.equals("btnABXY")) {
            drawFaceButtons(canvas, r.centerX(), r.centerY(), 0.55f);
        } else if (p.id.equals("btnL") || p.id.equals("btnR") || p.id.equals("btnSel") || p.id.equals("btnStart")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 5f, r.right - 4f, r.bottom - 5f), 4f, 4f, paint);
        } else if (p.id.equals("stylus")) {
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.centerY() - 4f, r.right - 4f, r.centerY() + 4f), 4f, 4f, paint);
        }
        paint.setColor(Color.rgb(230, 235, 245));
        paint.setTextSize(11f);
        canvas.drawText(p.name, r.left, r.top - 5f, paint);
    }

    private void drawScrews(Canvas canvas) {
        for (int i = 0; i < screwPoints.size(); i++) {
            float x = screwPoints.get(i)[0], y = screwPoints.get(i)[1];
            paint.setColor(i < screwsDone ? Color.rgb(50, 52, 60) : Color.rgb(235, 235, 245));
            canvas.drawCircle(x, y, 10f, paint);
            if (i >= screwsDone) {
                paint.setColor(Color.rgb(90, 90, 105));
                canvas.drawLine(x - 5f, y, x + 5f, y, stroke);
                canvas.drawLine(x, y - 5f, x, y + 5f, stroke);
            } else {
                paint.setColor(Color.rgb(120, 124, 136));
                canvas.drawCircle(x, y, 5.5f, paint);
                paint.setColor(Color.rgb(40, 42, 50));
                canvas.drawLine(x - 3.5f, y - 3.5f, x + 3.5f, y + 3.5f, stroke);
                canvas.drawLine(x - 3.5f, y + 3.5f, x + 3.5f, y - 3.5f, stroke);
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
                paint.setColor(i == 0 ? Color.rgb(235, 60, 60) : Color.rgb(60, 140, 235));
                stroke.setStrokeWidth(6f);
                canvas.drawLine(sx, sy, ex, ey, stroke);
                paint.setColor(Color.argb(90, 255, 255, 255));
                stroke.setStrokeWidth(1.5f);
                canvas.drawLine(sx, sy - 1.5f, ex, ey - 1.5f, stroke);
                stroke.setStrokeWidth(3f);
            }
        }
        if (activeWire >= 0) {
            float sx = wireStart.get(activeWire)[0], sy = wireStart.get(activeWire)[1];
            paint.setColor(activeWire == 0 ? Color.rgb(235, 60, 60) : Color.rgb(60, 140, 235));
            stroke.setStrokeWidth(6f);
            canvas.drawLine(sx, sy, curX, curY, stroke);
            stroke.setStrokeWidth(3f);
        }
    }

    private void drawFlashOverlay(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(210, 0, 0, 0));
        canvas.drawRect(0f, 0f, w, h, paint);

        float left = w * 0.18f, top = h * 0.14f, right = w * 0.64f, bottom = h * 0.82f;
        paint.setShader(new LinearGradient(0, top, 0, bottom,
                Color.rgb(24, 30, 46), Color.rgb(12, 16, 26), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(80, 140, 220));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, stroke);

        paint.setColor(Color.rgb(200, 220, 255));
        paint.setTextSize(h * 0.045f);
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
            if (i == flashTargetIndex) {
                int alpha = (int)(120 + 80 * time);
                paint.setColor(Color.rgb(40 + alpha/2, 100 + alpha/3, 200));
            } else {
                paint.setColor(Color.rgb(30, 36, 52));
            }
            canvas.drawRoundRect(r, 8f, 8f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(ch * 0.45f);
            canvas.drawText(String.valueOf(flashSymbols.get(i)), x + cw / 2f - 8f, y + ch / 2f + 6f, paint);
        }

        float pbLeft = left + 40f, pbRight = right - 40f;
        float pbTop = bottom - h * 0.10f, pbBottom = pbTop + h * 0.035f;
        paint.setColor(Color.rgb(40, 46, 62));
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbRight, pbBottom), 6f, 6f, paint);
        paint.setShader(new LinearGradient(pbLeft, 0, pbRight, 0,
                Color.rgb(70, 180, 110), Color.rgb(120, 230, 150), Shader.TileMode.CLAMP));
        float fillW = (pbRight - pbLeft) * ((float)flashProgress / (float)flashNeed);
        canvas.drawRoundRect(new RectF(pbLeft, pbTop, pbLeft + fillW, pbBottom), 6f, 6f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(160, 180, 220));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("ПРОШИВКА: " + flashProgress + "/" + flashNeed, pbLeft, pbTop - 10f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        curX = x; curY = y;
        int action = event.getAction();

        if (inMenu) {
            if (action == MotionEvent.ACTION_UP && playBtn.contains(x, y)) {
                inMenu = false;
                layoutParts();
                invalidate();
            }
            return true;
        }

        if (stage == ST_POWERED) {
            if (action == MotionEvent.ACTION_DOWN) {
                if (powerBtnRect.contains(x, y)) {
                    powered = !powered;
                    if (!powered) {
                        lidOpen = true;
                        lidAnim = 1f;
                    }
                    invalidate();
                    return true;
                }
                float midY = caseRect.top + caseRect.height() * 0.50f;
                if (Math.abs(y - midY) < 40f && x >= caseRect.left && x <= caseRect.right) {
                    lidOpen = !lidOpen;
                    animateLid();
                    return true;
                }
                swipeStartX = x;
                swipeDx = 0f;
            } else if (action == MotionEvent.ACTION_MOVE) {
                swipeDx = x - swipeStartX;
            } else if (action == MotionEvent.ACTION_UP) {
                if (Math.abs(swipeDx) > 40f && powered) {
                    homePage += swipeDx < 0 ? 1 : -1;
                    homePage = Math.max(0, Math.min(2, homePage));
                }
                swipeDx = 0f;
                invalidate();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            if (stage == ST_DONE) {
                RectF btn = new RectF(getWidth() * 0.20f, getHeight() * 0.80f,
                        getWidth() * 0.60f, getHeight() * 0.88f);
                if (btn.contains(x, y)) {
                    stage = ST_POWERED;
                    powered = true;
                    lidOpen = true;
                    lidAnim = 1f;
                    invalidate();
                }
                return true;
            }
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
                    if (Math.hypot(x - sx, y - sy) < 18f && i == screwsDone) {
                        screwsDone++;
                        if (screwsDone >= screwCount) {
                            stage = ST_BATTERY;
                            layoutParts();
                        }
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
                float left = w * 0.18f, top = h * 0.14f, right = w * 0.64f, bottom = h * 0.82f;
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
                if (Math.hypot(x - ex, y - ey) < 36f) {
                    wireDone++;
                    if (wireDone >= wireCount) {
                        stage = ST_BOTTOM_SCREEN;
                        layoutParts();
                    }
                }
                activeWire = -1;
                invalidate();
            }
        }
        return true;
    }

    private void animateLid() {
        float from = lidAnim;
        float to = lidOpen ? 1f : 0f;
        ValueAnimator anim = ValueAnimator.ofFloat(from, to);
        anim.setDuration(280);
        anim.addUpdateListener(a -> {
            lidAnim = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    private void tryPlace(DragPart p) {
        float px = p.x + p.w / 2f, py = p.y + p.h / 2f;
        RectF t = p.target;
        boolean ok = px >= t.left - 20f && px <= t.right + 20f
                && py >= t.top - 20f && py <= t.bottom + 20f;
        if (ok) {
            p.placed = true;
            List<String> ids = currentDragIds(stage);
            boolean anyLeft = false;
            for (DragPart q : parts) {
                if (ids.contains(q.id) && !q.placed) {
                    anyLeft = true;
                    break;
                }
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
            layoutParts();
        } else {
            layoutParts();
        }
    }
}
