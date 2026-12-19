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
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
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

    private Shader bgWallShader, bgTableShader, panelShader, playShader, btnGreenShader, btnBlueShader, btnRedShader, monitorShader;

    private boolean inMenu = true;
    private final RectF playBtn = new RectF();
    private final RectF soundBtn = new RectF();
    private final RectF homeBtn = new RectF();

    private boolean soundOn = true;
    private AudioTrack musicTrack;
    private volatile boolean musicPlaying = false;
    private Thread musicThread;
    private final Random audioRnd = new Random();

    private static final int ST_DESK = 0;
    private static final int ST_TEARDOWN = 1;
    private static final int ST_BUILD = 2;
    private static final int ST_FLASH = 3;
    private static final int ST_DONE = 4;
    private static final int ST_POWERED = 5;
    private static final int ST_PACK = 6;
    private static final int ST_CLOSED = 7;
    private static final int ST_SOLD = 8;

    private static final int B_BOTTOM = 0;
    private static final int B_HINGE = 1;
    private static final int B_TOP = 2;
    private static final int B_TOP_SCREEN = 3;
    private static final int B_BOARD = 4;
    private static final int B_SCREW = 5;
    private static final int B_BATTERY = 6;
    private static final int B_WIRES = 7;
    private static final int B_BOTTOM_SCREEN = 8;
    private static final int B_SPEAKERS = 9;
    private static final int B_PADS = 10;
    private static final int B_BUTTONS = 11;

    static class DragPart {
        String id, name;
        float x, y, w, h;
        boolean placed;
        RectF target = new RectF();
        DragPart(String id, String name, float w, float h) {
            this.id = id; this.name = name; this.w = w; this.h = h;
        }
    }

    static class Listing {
        String title, seller, condition;
        int price;
        float goodRatio;
        boolean[] partGood;
        boolean bought = false;
    }

    static class TeardownPart {
        String id, name;
        boolean good;
        float x, y, w, h;
        boolean removed = false;
    }

    private int stage = ST_DESK;
    private int buildStage = B_BOTTOM;

    private final List<String> inventory = new ArrayList<>();
    private final List<DragPart> parts = new ArrayList<>();
    private int dragIndex = -1;
    private float dragDx, dragDy;
    private boolean dragging = false;

    private final boolean[] screwDone = new boolean[4];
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
    private final RectF boxRect = new RectF();
    private final RectF powerBtnRect = new RectF();
    private final RectF packBtnRect = new RectF();
    private final RectF trashRect = new RectF();
    private final RectF inventoryRect = new RectF();
    private final RectF buyConsoleBtn = new RectF();
    private final RectF buyPartsBtn = new RectF();
    private final RectF closeMarketRect = new RectF();
    private final RectF buySelectedBtn = new RectF();
    private final RectF backToBuildBtn = new RectF();
    private final List<float[]> screwPoints = new ArrayList<>();
    private final List<float[]> wireStart = new ArrayList<>();
    private final List<float[]> wireEnd = new ArrayList<>();

    private boolean layoutReady = false;
    private float time = 0f;
    private ValueAnimator pulseAnim;

    private int homePage = 0;
    private float swipeDx = 0f;
    private float swipeStartX = 0f;
    private float swipeStartY = 0f;
    private boolean powered = false;

    private float boxLidAnim = 1f;
    private float moneyAnim = 0f;

    private final List<Listing> listings = new ArrayList<>();
    private int selectedListing = -1;
    private int balance = 100;
    private boolean hasBrokenConsole = false;
    private boolean marketOpen = false;
    private String marketTab = "CONSOLES";
    private int selectedPartIndex = -1;

    private final List<TeardownPart> teardownParts = new ArrayList<>();
    private int teardownIndex = 0;
    private int dragTeardownIndex = -1;
    private float dragTdDx, dragTdDy;

    private static class Spark {
        float x, y, vx, vy, life, maxLife;
        Spark(float x, float y, float vx, float vy, float life) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.life = life; this.maxLife = life;
        }
    }
    private final List<Spark> sparks = new ArrayList<>();
    private boolean sparkLoopRunning = false;

    private static final String[][] PART_CATALOG = {
            {"bottom", "НИЖНЯЯ ЧАСТЬ", "12"},
            {"hinge", "ШАРНИР", "6"},
            {"top", "ВЕРХНЯЯ ЧАСТЬ", "12"},
            {"topScreen", "ВЕРХНИЙ ЭКРАН", "22"},
            {"board", "ПЛАТА", "18"},
            {"battery", "БАТАРЕЯ", "10"},
            {"bottomScreen", "НИЖНИЙ ЭКРАН", "20"},
            {"speakerL", "ДИНАМИК ЛЕВЫЙ", "7"},
            {"speakerR", "ДИНАМИК ПРАВЫЙ", "7"},
            {"padLeft", "ПАНЕЛЬ D-PAD", "8"},
            {"padRight", "ПАНЕЛЬ ABXY", "8"},
            {"btnDpad", "D-PAD", "6"},
            {"btnABXY", "КНОПКИ ABXY", "6"},
            {"btnL", "ТРИГГЕР L", "5"},
            {"btnR", "ТРИГГЕР R", "5"},
            {"btnSel", "SELECT", "4"},
            {"btnStart", "START", "4"},
            {"charger", "ЗАРЯДКА", "9"},
            {"cartridge", "КАРТРИДЖ", "12"},
            {"stylus", "СТИЛУС", "8"}
    };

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
        parts.add(new DragPart("speakerL", "ДИНАМИК ЛЕВЫЙ", 76f, 32f));
        parts.add(new DragPart("speakerR", "ДИНАМИК ПРАВЫЙ", 76f, 32f));
        parts.add(new DragPart("padLeft", "ПАНЕЛЬ D-PAD", 50f, 44f));
        parts.add(new DragPart("padRight", "ПАНЕЛЬ ABXY", 50f, 44f));
        parts.add(new DragPart("btnDpad", "D-PAD", 40f, 40f));
        parts.add(new DragPart("btnABXY", "КНОПКИ", 40f, 40f));
        parts.add(new DragPart("btnL", "L", 34f, 18f));
        parts.add(new DragPart("btnR", "R", 34f, 18f));
        parts.add(new DragPart("btnSel", "SELECT", 32f, 15f));
        parts.add(new DragPart("btnStart", "START", 32f, 15f));
        parts.add(new DragPart("charger", "ЗАРЯДКА", 90f, 40f));
        parts.add(new DragPart("cartridge", "КАРТРИДЖ", 70f, 50f));
        parts.add(new DragPart("stylus", "СТИЛУС", 90f, 10f));

        generateListings();
        startMusicLoop();
    }

    // ================= АУДИО =================
    private void startMusicLoop() {
        if (musicThread != null && musicThread.isAlive()) return;
        musicPlaying = true;
        musicThread = new Thread(() -> {
            int sr = 22050;
            int bufSize = AudioTrack.getMinBufferSize(sr,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (bufSize <= 0) bufSize = 2048;
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufSize * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            musicTrack = track;
            track.setVolume(0.10f);

            int[] notes = {262, 330, 392, 440, 523, 440, 392, 330};
            int noteLen = sr / 2;
            short[] buf = new short[noteLen];
            track.play();
            int idx = 0;
            while (musicPlaying) {
                if (!soundOn) {
                    try { Thread.sleep(120); } catch (InterruptedException e) { break; }
                    continue;
                }
                int freq = notes[idx % notes.length];
                for (int i = 0; i < noteLen; i++) {
                    double t = (double) i / sr;
                    double env = 1.0 - (double) i / noteLen;
                    double v = Math.sin(2 * Math.PI * freq * t) * 0.28
                            + Math.sin(2 * Math.PI * freq * 2 * t) * 0.08;
                    buf[i] = (short) (v * env * 10000);
                }
                track.write(buf, 0, noteLen);
                idx++;
            }
            try { track.stop(); track.release(); } catch (Exception ignored) {}
        });
        musicThread.setDaemon(true);
        musicThread.start();
    }

    private void playBuffer(final short[] buf, final int sr) {
        if (!soundOn) return;
        new Thread(() -> {
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(buf, 0, buf.length);
            track.play();
            try { Thread.sleep(buf.length * 1000 / sr + 60); } catch (InterruptedException ignored) {}
            try { track.stop(); track.release(); } catch (Exception ignored) {}
        }).start();
    }

    private short[] toneBuf(int freq, int ms) {
        int sr = 22050;
        int len = sr * ms / 1000;
        short[] buf = new short[len];
        for (int i = 0; i < len; i++) {
            double t = (double) i / sr;
            double env = 1.0 - (double) i / len;
            double v = Math.sin(2 * Math.PI * freq * t) * 0.5;
            buf[i] = (short) (v * env * 14000);
        }
        return buf;
    }

    private void playSilk() {
        int sr = 22050, len = sr * 120 / 1000;
        short[] buf = new short[len];
        for (int i = 0; i < len; i++) {
            double t = (double) i / len;
            double env = Math.exp(-7 * t);
            double click = (t < 0.08) ? Math.sin(2 * Math.PI * 420 * i / sr) * 0.5 : 0;
            double ding = Math.sin(2 * Math.PI * 1760 * i / sr) * 0.35 * Math.exp(-3 * t);
            buf[i] = (short) (((click + ding) * env) * 13000);
        }
        playBuffer(buf, sr);
    }

    private void playScrewScrape() {
        int sr = 22050, len = sr * 110 / 1000;
        short[] buf = new short[len];
        for (int i = 0; i < len; i++) {
            double t = (double) i / len;
            double env = Math.exp(-4 * t);
            double noise = audioRnd.nextDouble() * 2 - 1;
            double scrape = Math.sin(2 * Math.PI * (180 + 60 * Math.sin(t * 20)) * i / sr) * 0.35;
            buf[i] = (short) (((scrape + noise * 0.25) * env) * 13000);
        }
        playBuffer(buf, sr);
    }

    private void playSpark() {
        int sr = 22050, len = sr * 140 / 1000;
        short[] buf = new short[len];
        for (int i = 0; i < len; i++) {
            double t = (double) i / len;
            double env = Math.exp(-6 * t);
            double noise = audioRnd.nextDouble() * 2 - 1;
            double crackle = (i % 90 < 12) ? noise * 0.9 : noise * 0.2;
            double hi = Math.sin(2 * Math.PI * 4200 * i / sr) * 0.15;
            buf[i] = (short) (((crackle + hi) * env) * 16000);
        }
        playBuffer(buf, sr);
    }

    private void playTrash() { playBuffer(toneBuf(120, 160), 22050); }
    private void playClick() { playSilk(); }
    private void playFlash() { playSpark(); }
    private void playError() { playBuffer(toneBuf(180, 220), 22050); }
    private void playSuccess() { playBuffer(toneBuf(880, 180), 22050); }
    private void playPowerOn() { playBuffer(toneBuf(440, 160), 22050); }
    private void playPowerOff() { playBuffer(toneBuf(300, 180), 22050); }
    private void playPack() { playBuffer(toneBuf(260, 200), 22050); }
    private void playSell() { playBuffer(toneBuf(880, 220), 22050); }
    private void playBuy() { playBuffer(toneBuf(660, 140), 22050); }

    // ================= МАРКЕТ =================
    private void generateListings() {
        listings.clear();
        for (int i = 0; i < 8; i++) {
            Listing l = new Listing();
            int roll = rnd.nextInt(100);
            if (roll < 30) {
                l.condition = "ПОЧТИ РАБОЧАЯ";
                l.title = pick("FlipStation — не включается", "FlipStation — нет изображения",
                        "FlipStation — не заряжается");
                l.price = 15 + rnd.nextInt(15);
                l.goodRatio = 0.60f + rnd.nextFloat() * 0.20f;
            } else if (roll < 70) {
                l.condition = "СРЕДНЯЯ";
                l.title = pick("FlipStation — на запчасти", "FlipStation — разбит экран",
                        "FlipStation — нет звука");
                l.price = 8 + rnd.nextInt(12);
                l.goodRatio = 0.30f + rnd.nextFloat() * 0.25f;
            } else {
                l.condition = "УБИТАЯ";
                l.title = pick("FlipStation — труп", "FlipStation — утопленник",
                        "FlipStation — после падения");
                l.price = 3 + rnd.nextInt(7);
                l.goodRatio = 0.05f + rnd.nextFloat() * 0.20f;
            }
            l.seller = pick("Иван_82", "МегаЛомбард", "retro_king", "DS_master",
                    "Гараж_Техно", "Скупка_БУ", "Лёха_Чип", "OldSchool");
            l.partGood = new boolean[parts.size()];
            for (int j = 0; j < parts.size(); j++) {
                l.partGood[j] = rnd.nextFloat() < l.goodRatio;
            }
            listings.add(l);
        }
    }

    private String pick(String... arr) { return arr[rnd.nextInt(arr.length)]; }

    // ================= РАЗБОР =================
    private void startTeardown(Listing l) {
        teardownParts.clear();
        teardownIndex = 0;
        for (int i = 0; i < parts.size(); i++) {
            DragPart dp = parts.get(i);
            if (dp.id.equals("charger") || dp.id.equals("cartridge") || dp.id.equals("stylus")) continue;
            TeardownPart tp = new TeardownPart();
            tp.id = dp.id;
            tp.name = dp.name;
            tp.good = l.partGood[i];
            tp.w = dp.w;
            tp.h = dp.h;
            tp.x = dp.target.left;
            tp.y = dp.target.top;
            teardownParts.add(tp);
        }
        stage = ST_TEARDOWN;
        invalidate();
    }

    // ================= ЛОГИКА СБОРКИ =================
    private List<String> currentDragIds(int s) {
        List<String> r = new ArrayList<>();
        if (s == B_BOTTOM) r.add("bottom");
        else if (s == B_HINGE) r.add("hinge");
        else if (s == B_TOP) r.add("top");
        else if (s == B_TOP_SCREEN) r.add("topScreen");
        else if (s == B_BOARD) r.add("board");
        else if (s == B_BATTERY) r.add("battery");
        else if (s == B_BOTTOM_SCREEN) r.add("bottomScreen");
        else if (s == B_SPEAKERS) {
            if (!getPart("speakerL").placed) r.add("speakerL");
            else r.add("speakerR");
        }
        else if (s == B_PADS) { r.add("padLeft"); r.add("padRight"); }
        else if (s == B_BUTTONS) {
            r.add("btnDpad"); r.add("btnABXY"); r.add("btnL");
            r.add("btnR"); r.add("btnSel"); r.add("btnStart");
        } else if (stage == ST_PACK) {
            if (!getPart("charger").placed) r.add("charger");
            else if (!getPart("cartridge").placed) r.add("cartridge");
            else r.add("stylus");
        }
        return r;
    }

    private String hintText() {
        if (stage == ST_DESK) return "BuyBay: купи консоль или детали";
        if (stage == ST_TEARDOWN) return "Разбор: перетащи рабочую деталь в ИНВЕНТАРЬ, битую в МУСОР";
        if (stage == ST_BUILD) {
            if (buildStage == B_BOTTOM) return "1. Нижняя часть";
            if (buildStage == B_HINGE) return "2. Шарнир";
            if (buildStage == B_TOP) return "3. Верхняя часть";
            if (buildStage == B_TOP_SCREEN) return "4. Верхний экран";
            if (buildStage == B_BOARD) return "5. Плата";
            if (buildStage == B_SCREW) return "6. Винты (" + screwsDone + "/4)";
            if (buildStage == B_BATTERY) return "7. Батарея";
            if (buildStage == B_WIRES) return "8. Провода (" + wireDone + "/2)";
            if (buildStage == B_BOTTOM_SCREEN) return "9. Нижний экран";
            if (buildStage == B_SPEAKERS) return "10. Динамики";
            if (buildStage == B_PADS) return "11. Панели";
            if (buildStage == B_BUTTONS) return "12. Кнопки";
        }
        if (stage == ST_FLASH) return "Прошивка (" + flashProgress + "/" + flashNeed + ")";
        if (stage == ST_DONE) return "Готово! ВКЛЮЧИТЬ";
        if (stage == ST_POWERED) return powered ? "Свайп листает · POWER — выкл" : "POWER — вкл · УПАКОВАТЬ";
        if (stage == ST_PACK) {
            if (!getPart("charger").placed) return "Комплект: ЗАРЯДКА";
            if (!getPart("cartridge").placed) return "Комплект: КАРТРИДЖ";
            return "Комплект: СТИЛУС";
        }
        if (stage == ST_CLOSED) return "Свайп вверх — продать";
        if (stage == ST_SOLD) return "Продано! +$100";
        return "";
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        panelRect.set(w * 0.72f, h * 0.04f, w * 0.98f, h * 0.96f);
        tableRect.set(0f, h * 0.68f, w, h);

        float cw = w * 0.46f;
        float ch = h * 0.60f;
        caseRect.set(w * 0.12f, h * 0.12f, w * 0.12f + cw, h * 0.12f + ch);

        playBtn.set(w * 0.28f, h * 0.62f, w * 0.72f, h * 0.76f);
        soundBtn.set(w * 0.90f, h * 0.04f, w * 0.97f, h * 0.12f);
        homeBtn.set(w * 0.02f, h * 0.04f, w * 0.14f, h * 0.11f);
        buyConsoleBtn.set(w * 0.06f, h * 0.58f, w * 0.44f, h * 0.66f);
        buyPartsBtn.set(w * 0.56f, h * 0.58f, w * 0.94f, h * 0.66f);
        closeMarketRect.set(w * 0.04f, h * 0.04f, w * 0.16f, h * 0.10f);
        buySelectedBtn.set(w * 0.70f, h * 0.88f, w * 0.94f, h * 0.95f);
        backToBuildBtn.set(w * 0.04f, h * 0.88f, w * 0.28f, h * 0.95f);

        bgWallShader = new LinearGradient(0, 0, 0, h * 0.68f,
                Color.rgb(168, 174, 184), Color.rgb(122, 128, 140), Shader.TileMode.CLAMP);
        bgTableShader = new LinearGradient(0, h * 0.68f, 0, h,
                Color.rgb(176, 130, 90), Color.rgb(112, 76, 48), Shader.TileMode.CLAMP);
        panelShader = new LinearGradient(panelRect.left, 0, panelRect.right, 0,
                Color.rgb(48, 52, 64), Color.rgb(28, 32, 42), Shader.TileMode.CLAMP);
        playShader = new LinearGradient(playBtn.left, playBtn.top, playBtn.right, playBtn.bottom,
                Color.rgb(70, 180, 255), Color.rgb(35, 120, 220), Shader.TileMode.CLAMP);
        btnGreenShader = new LinearGradient(0, h * 0.58f, 0, h * 0.66f,
                Color.rgb(70, 200, 120), Color.rgb(40, 150, 90), Shader.TileMode.CLAMP);
        btnBlueShader = new LinearGradient(0, h * 0.58f, 0, h * 0.66f,
                Color.rgb(70, 140, 230), Color.rgb(40, 90, 180), Shader.TileMode.CLAMP);
        btnRedShader = new LinearGradient(0, h * 0.58f, 0, h * 0.66f,
                Color.rgb(230, 90, 90), Color.rgb(160, 50, 50), Shader.TileMode.CLAMP);
        monitorShader = new LinearGradient(0, h * 0.10f, 0, h * 0.56f,
                Color.rgb(35, 40, 52), Color.rgb(20, 24, 32), Shader.TileMode.CLAMP);

        layoutReady = true;
        computeTargets();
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
        setTarget("speakerL", c.left + c.width()*0.04f, lowTop + lowH*0.30f,
                c.left + c.width()*0.24f, lowTop + lowH*0.62f);
        setTarget("speakerR", c.right - c.width()*0.24f, lowTop + lowH*0.30f,
                c.right - c.width()*0.04f, lowTop + lowH*0.62f);
        setTarget("padLeft", c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        setTarget("padRight", c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
        setTarget("btnDpad", c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        setTarget("btnABXY", c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
        setTarget("btnL", c.left + c.width()*0.16f, lowTop - lowH*0.02f,
                c.left + c.width()*0.32f, lowTop + lowH*0.10f);
        setTarget("btnR", c.right - c.width()*0.32f, lowTop - lowH*0.02f,
                c.right - c.width()*0.16f, lowTop + lowH*0.10f);
        setTarget("btnSel", c.centerX() - c.width()*0.20f, c.bottom - lowH*0.14f,
                c.centerX() - c.width()*0.02f, c.bottom - lowH*0.05f);
        setTarget("btnStart", c.centerX() + c.width()*0.02f, c.bottom - lowH*0.14f,
                c.centerX() + c.width()*0.20f, c.bottom - lowH*0.05f);

        powerBtnRect.set(c.centerX() - c.width()*0.06f, c.bottom - lowH*0.12f,
                c.centerX() + c.width()*0.06f, c.bottom - lowH*0.02f);
        packBtnRect.set(c.left + c.width()*0.20f, c.bottom - lowH*0.28f,
                c.right - c.width()*0.20f, c.bottom - lowH*0.16f);

        boxRect.set(c.left + c.width()*0.05f, lowTop + lowH*0.06f,
                c.right - c.width()*0.05f, c.bottom - lowH*0.06f);
        setTarget("charger", boxRect.left + 8f, boxRect.bottom - 60f,
                boxRect.left + boxRect.width()*0.36f, boxRect.bottom - 8f);
        setTarget("cartridge", boxRect.centerX() - 25f, boxRect.top + 8f,
                boxRect.centerX() + 25f, boxRect.top + 65f);
        setTarget("stylus", boxRect.right - boxRect.width()*0.36f, boxRect.bottom - 40f,
                boxRect.right - 8f, boxRect.bottom - 8f);

        trashRect.set(c.left + 10f, c.bottom - 90f, c.left + 80f, c.bottom - 20f);
        inventoryRect.set(w * 0.74f, h * 0.14f, w * 0.96f, h * 0.95f);
    }

    private void setTarget(String id, float l, float t, float r, float b) {
        for (DragPart p : parts) if (p.id.equals(id)) { p.target.set(l, t, r, b); return; }
    }

    private void layoutParts() {
        if (!layoutReady) return;
        float h = getHeight();
        List<String> ids = currentDragIds(stage == ST_BUILD ? buildStage : -1);
        float panelLeft = panelRect.left + 14f;
        float panelTop = panelRect.top + h * 0.10f;
        float gap = h * 0.105f;
        int idx = 0;
        for (DragPart p : parts) {
            if (!p.placed && ids.contains(p.id) && inventory.contains(p.id)) {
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

    // ================= ИСКРЫ =================
    private void spawnSparks(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            float ang = (float)(rnd.nextDouble() * Math.PI * 2);
            float spd = 60f + rnd.nextFloat() * 180f;
            sparks.add(new Spark(x, y, (float)Math.cos(ang) * spd, (float)Math.sin(ang) * spd,
                    0.35f + rnd.nextFloat() * 0.35f));
        }
        startSparkLoop();
    }

    private void startSparkLoop() {
        if (sparkLoopRunning) return;
        sparkLoopRunning = true;
        post(new Runnable() {
            @Override
            public void run() {
                if (sparks.isEmpty()) { sparkLoopRunning = false; return; }
                updateSparks(0.016f);
                invalidate();
                if (!sparks.isEmpty()) postDelayed(this, 16);
                else sparkLoopRunning = false;
            }
        });
    }

    private void updateSparks(float dt) {
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.life -= dt;
            if (s.life <= 0) { sparks.remove(i); continue; }
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += 260f * dt;
        }
    }

    private void drawSparks(Canvas canvas) {
        for (Spark s : sparks) {
            float a = Math.max(0, s.life / s.maxLife);
            paint.setColor(Color.argb((int)(255 * a), 255, 240, 120));
            canvas.drawCircle(s.x, s.y, 2.5f * a + 0.5f, paint);
            paint.setColor(Color.argb((int)(160 * a), 255, 200, 60));
            canvas.drawCircle(s.x, s.y, 1.5f, paint);
        }
    }

    // ================= ФОН =================
    private void drawDetailedBackground(Canvas canvas, float w, float h) {
        paint.setShader(bgWallShader);
        canvas.drawRect(0, 0, w, h * 0.68f, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(18, 255, 255, 255));
        for (float sx = 0; sx < w; sx += w * 0.09f) {
            canvas.drawRect(sx, 0, sx + 2f, h * 0.68f, paint);
        }
        paint.setColor(Color.rgb(90, 96, 108));
        canvas.drawRect(0, h * 0.645f, w, h * 0.68f, paint);
        paint.setColor(Color.rgb(125, 132, 146));
        canvas.drawRect(0, h * 0.645f, w, h * 0.655f, paint);
        paint.setShader(bgTableShader);
        canvas.drawRect(tableRect, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(200, 152, 108));
        canvas.drawRect(0, h * 0.68f, w, h * 0.71f, paint);
        paint.setColor(Color.argb(55, 0, 0, 0));
        canvas.drawRect(0, h * 0.71f, w * 0.72f, h * 0.72f, paint);
        paint.setColor(Color.argb(35, 60, 38, 20));
        for (int i = 0; i < 8; i++) {
            float y = h * 0.73f + i * (h * 0.03f);
            float off = (i % 3) * w * 0.07f;
            canvas.drawLine(off, y, w * 0.72f, y + 2f, stroke);
        }
    }

    private void drawSoundButton(Canvas canvas) {
        paint.setColor(soundOn ? Color.rgb(70, 180, 255) : Color.rgb(90, 96, 110));
        canvas.drawRoundRect(soundBtn, 8f, 8f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(getHeight() * 0.045f);
        canvas.drawText(soundOn ? "♪" : "✕", soundBtn.centerX() - 10f, soundBtn.centerY() + 10f, paint);
    }

    private void drawHomeButton(Canvas canvas) {
        paint.setShader(btnBlueShader);
        canvas.drawRoundRect(homeBtn, 8f, 8f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(getHeight() * 0.032f);
        String label = (stage == ST_DESK) ? "ДОМОЙ" : "К СБОРКЕ";
        canvas.drawText(label, homeBtn.left + 8f, homeBtn.centerY() + 8f, paint);
    }

    // ================= ОТРИСОВКА =================
    @Override
    protected void onDraw(Canvas canvas) {
        if (!layoutReady) return;

        if (inMenu) { drawMenu(canvas); return; }

        float w = getWidth(), h = getHeight();
        drawDetailedBackground(canvas, w, h);

        drawHomeButton(canvas);
        drawSoundButton(canvas);

        if (stage == ST_DESK) { drawDesk(canvas, w, h); return; }
        if (stage == ST_TEARDOWN) { drawTeardown(canvas, w, h); return; }

        paint.setShader(panelShader);
        canvas.drawRect(panelRect, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(90, 98, 120));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.right, panelRect.top + 3f, paint);
        paint.setColor(Color.rgb(60, 66, 84));
        canvas.drawRect(panelRect.left, panelRect.top, panelRect.left + 3f, panelRect.bottom, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.052f);
        String panelTitle = (stage == ST_PACK || stage == ST_CLOSED || stage == ST_SOLD)
                ? "КОМПЛЕКТ" : "ДЕТАЛИ";
        canvas.drawText(panelTitle, panelRect.left + 16f, panelRect.top + h * 0.075f, paint);

        paint.setColor(Color.argb(70, 120, 180, 255));
        canvas.drawRoundRect(new RectF(10f, h * 0.12f, w * 0.70f, h * 0.18f), 8f, 8f, paint);
        paint.setColor(Color.rgb(235, 240, 250));
        paint.setTextSize(h * 0.030f);
        canvas.drawText(hintText(), 22f, h * 0.16f, paint);

        if (stage == ST_PACK || stage == ST_CLOSED) { drawPackBuild(canvas, w, h); drawSparks(canvas); return; }
        if (stage == ST_SOLD) { drawSoldScene(canvas, w, h); return; }
        if (stage == ST_POWERED) { drawPowerMode(canvas, w, h); drawSparks(canvas); return; }

        drawConsoleBase(canvas, caseRect);
        drawPartIfPlaced(canvas, "topScreen");
        drawPartIfPlaced(canvas, "board");

        if (buildStage >= B_SCREW && buildStage <= B_WIRES) drawScrews(canvas);
        drawPartIfPlaced(canvas, "battery");
        if (buildStage >= B_WIRES && buildStage < B_BOTTOM_SCREEN) drawWires(canvas);
        drawPartIfPlaced(canvas, "bottomScreen");
        drawPartIfPlaced(canvas, "speakerL");
        drawPartIfPlaced(canvas, "speakerR");
        drawPartIfPlaced(canvas, "padLeft");
        drawPartIfPlaced(canvas, "padRight");
        drawPartIfPlaced(canvas, "btnDpad");
        drawPartIfPlaced(canvas, "btnABXY");
        drawPartIfPlaced(canvas, "btnL");
        drawPartIfPlaced(canvas, "btnR");
        drawPartIfPlaced(canvas, "btnSel");
        drawPartIfPlaced(canvas, "btnStart");

        if (dragging && dragIndex >= 0) {
            DragPart p = parts.get(dragIndex);
            paint.setColor(Color.argb((int)(60 + 60 * time), 120, 220, 255));
            canvas.drawRoundRect(p.target, 8f, 8f, paint);
            paint.setColor(Color.argb(220, 150, 240, 255));
            stroke.setStrokeWidth(2.5f);
            canvas.drawRoundRect(p.target, 8f, 8f, stroke);
            stroke.setStrokeWidth(3f);
        }

        List<String> ids = currentDragIds(buildStage);
        for (DragPart p : parts) if (!p.placed && ids.contains(p.id) && inventory.contains(p.id)) drawDraggable(canvas, p);

        drawSparks(canvas);
        if (stage == ST_FLASH) drawFlashOverlay(canvas, w, h);
        if (stage == ST_DONE) drawDoneButton(canvas, w, h);
    }

    private void drawMenu(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        paint.setColor(Color.rgb(16, 22, 36));
        canvas.drawRect(0, 0, w, h, paint);

        paint.setColor(Color.rgb(235, 242, 255));
        paint.setTextSize(h * 0.11f);
        canvas.drawText("ReStory", w * 0.5f - h * 0.27f, h * 0.34f, paint);

        paint.setColor(Color.rgb(120, 180, 255));
        paint.setTextSize(h * 0.045f);
        canvas.drawText("FLIPSTATION BUILD SIMULATOR", w * 0.5f - h * 0.30f, h * 0.42f, paint);

        paint.setColor(Color.argb((int)(40 + 40 * time), 70, 180, 255));
        canvas.drawRoundRect(new RectF(playBtn.left - 6f, playBtn.top - 6f,
                playBtn.right + 6f, playBtn.bottom + 6f), 16f, 16f, paint);
        paint.setShader(playShader);
        canvas.drawRoundRect(playBtn, 14f, 14f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(190, 225, 255));
        canvas.drawRoundRect(playBtn, 14f, 14f, stroke);

        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.07f);
        canvas.drawText("ИГРАТЬ", playBtn.left + h * 0.15f, playBtn.centerY() + h * 0.025f, paint);

        drawSoundButton(canvas);
    }

    // ================= КОМПЬЮТЕР / BUYBAY =================
    private void drawDesk(Canvas canvas, float w, float h) {
        RectF monitor = new RectF(w * 0.06f, h * 0.14f, w * 0.64f, h * 0.66f);
        shadow.setColor(Color.argb(100, 0, 0, 0));
        canvas.drawRoundRect(new RectF(monitor.left + 6f, monitor.top + 8f,
                monitor.right + 6f, monitor.bottom + 8f), 14f, 14f, shadow);
        paint.setShader(monitorShader);
        canvas.drawRoundRect(monitor, 14f, 14f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(70, 76, 90));
        canvas.drawRoundRect(monitor, 14f, 14f, stroke);

        RectF screen = new RectF(monitor.left + 14f, monitor.top + 14f,
                monitor.right - 14f, monitor.bottom - 40f);
        paint.setColor(Color.rgb(10, 18, 34));
        canvas.drawRoundRect(screen, 8f, 8f, paint);

        paint.setShader(new LinearGradient(screen.left, 0, screen.right, 0,
                Color.rgb(40, 110, 220), Color.rgb(25, 70, 160), Shader.TileMode.CLAMP));
        canvas.drawRect(screen.left, screen.top, screen.right, screen.top + 26f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.032f);
        canvas.drawText("BuyBay", screen.left + 12f, screen.top + 19f, paint);
        paint.setColor(Color.rgb(190, 220, 255));
        paint.setTextSize(h * 0.020f);
        canvas.drawText("Баланс: $" + balance, screen.right - 120f, screen.top + 18f, paint);

        if (marketOpen) {
            drawMarketOnScreen(canvas, screen, w, h);
        } else {
            int rows = 4;
            for (int i = 0; i < rows && i < listings.size(); i++) {
                float y = screen.top + 34f + i * (screen.height() - 44f) / rows;
                paint.setColor(Color.rgb(22, 30, 46));
                canvas.drawRect(screen.left + 6f, y, screen.right - 6f, y + 28f, paint);
                paint.setColor(Color.rgb(190, 210, 235));
                paint.setTextSize(h * 0.020f);
                canvas.drawText(listings.get(i).title, screen.left + 12f, y + 18f, paint);
                paint.setColor(Color.rgb(120, 220, 140));
                canvas.drawText("$" + listings.get(i).price, screen.right - 50f, y + 18f, paint);
            }
        }

        paint.setColor(Color.rgb(40, 44, 52));
        canvas.drawRect(monitor.centerX() - 30f, monitor.bottom - 4f, monitor.centerX() + 30f, monitor.bottom + 18f, paint);
        canvas.drawRect(monitor.centerX() - 70f, monitor.bottom + 18f, monitor.centerX() + 70f, monitor.bottom + 26f, paint);

        paint.setShader(btnGreenShader);
        canvas.drawRoundRect(buyConsoleBtn, 10f, 10f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.035f);
        canvas.drawText("КУПИТЬ КОНСОЛЬ", buyConsoleBtn.left + 20f, buyConsoleBtn.centerY() + 10f, paint);

        paint.setShader(btnGreenShader);
        canvas.drawRoundRect(buyPartsBtn, 10f, 10f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        canvas.drawText("ЗАКУПИТЬ ДЕТАЛИ", buyPartsBtn.left + 20f, buyPartsBtn.centerY() + 10f, paint);

        paint.setColor(Color.rgb(235, 240, 250));
        paint.setTextSize(h * 0.03f);
        canvas.drawText("Баланс: $" + balance, w * 0.68f, h * 0.16f, paint);
    }

    private void drawMarketOnScreen(Canvas canvas, RectF screen, float w, float h) {
        if (marketTab.equals("CONSOLES")) {
            int rows = 4;
            for (int i = 0; i < rows && i < listings.size(); i++) {
                Listing l = listings.get(i);
                float y = screen.top + 34f + i * (screen.height() - 44f) / rows;
                paint.setColor(i == selectedListing ? Color.rgb(40, 70, 120) : Color.rgb(22, 30, 46));
                canvas.drawRect(screen.left + 6f, y, screen.right - 6f, y + 28f, paint);
                paint.setColor(Color.WHITE);
                paint.setTextSize(h * 0.020f);
                canvas.drawText(l.title, screen.left + 12f, y + 18f, paint);
                paint.setColor(Color.rgb(120, 220, 140));
                canvas.drawText("$" + l.price, screen.right - 50f, y + 18f, paint);
            }
            paint.setShader(btnGreenShader);
            canvas.drawRoundRect(buySelectedBtn, 10f, 10f, paint);
            paint.setShader(null);
            paint.setColor(Color.WHITE);
            paint.setTextSize(h * 0.03f);
            canvas.drawText("КУПИТЬ", buySelectedBtn.left + 20f, buySelectedBtn.centerY() + 8f, paint);
        } else {
            int rows = 6;
            for (int i = 0; i < rows && i < PART_CATALOG.length; i++) {
                String[] item = PART_CATALOG[i];
                float y = screen.top + 30f + i * (screen.height() - 40f) / rows;
                paint.setColor(i == selectedPartIndex ? Color.rgb(40, 70, 120) : Color.rgb(22, 30, 46));
                canvas.drawRect(screen.left + 6f, y, screen.right - 6f, y + 20f, paint);
                paint.setColor(Color.rgb(190, 210, 235));
                paint.setTextSize(h * 0.018f);
                canvas.drawText(item[1], screen.left + 10f, y + 14f, paint);
                paint.setColor(Color.rgb(120, 220, 140));
                canvas.drawText("$" + item[2], screen.right - 40f, y + 14f, paint);
            }
        }
    }

    // ================= РАЗБОР (как сборка наоборот) =================
    private void drawTeardown(Canvas canvas, float w, float h) {
        drawConsoleBase(canvas, caseRect);
        drawPartIfPlaced(canvas, "topScreen");
        drawPartIfPlaced(canvas, "board");
        drawPartIfPlaced(canvas, "battery");
        drawPartIfPlaced(canvas, "bottomScreen");
        drawPartIfPlaced(canvas, "speakerL");
        drawPartIfPlaced(canvas, "speakerR");
        drawPartIfPlaced(canvas, "padLeft");
        drawPartIfPlaced(canvas, "padRight");
        drawPartIfPlaced(canvas, "btnDpad");
        drawPartIfPlaced(canvas, "btnABXY");
        drawPartIfPlaced(canvas, "btnL");
        drawPartIfPlaced(canvas, "btnR");
        drawPartIfPlaced(canvas, "btnSel");
        drawPartIfPlaced(canvas, "btnStart");

        // Панель инвентаря справа
        paint.setShader(panelShader);
        canvas.drawRect(panelRect, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.052f);
        canvas.drawText("ИНВЕНТАРЬ", panelRect.left + 16f, panelRect.top + h * 0.075f, paint);

        // Мусорка слева внизу
        paint.setColor(Color.rgb(70, 74, 84));
        canvas.drawRoundRect(trashRect, 8f, 8f, paint);
        paint.setColor(Color.rgb(120, 126, 140));
        canvas.drawRoundRect(trashRect, 8f, 8f, stroke);
        paint.setColor(Color.rgb(200, 80, 80));
        paint.setTextSize(h * 0.03f);
        canvas.drawText("МУСОР", trashRect.left + 8f, trashRect.centerY() + 8f, paint);

        // Детали на разборе
        for (int i = 0; i < teardownParts.size(); i++) {
            TeardownPart tp = teardownParts.get(i);
            if (tp.removed) continue;
            RectF r = new RectF(tp.x, tp.y, tp.x + tp.w, tp.y + tp.h);
            shadow.setColor(Color.argb(100, 0, 0, 0));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f), 8f, 8f, shadow);
            paint.setColor(tp.good ? Color.rgb(60, 160, 90) : Color.rgb(180, 60, 60));
            canvas.drawRoundRect(r, 8f, 8f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(11f);
            canvas.drawText(tp.name, r.left, r.top - 5f, paint);
        }

        // Зоны при перетаскивании
        if (dragTeardownIndex >= 0) {
            paint.setColor(Color.argb((int)(60 + 60 * time), 120, 220, 255));
            canvas.drawRoundRect(inventoryRect, 8f, 8f, paint);
            canvas.drawRoundRect(trashRect, 8f, 8f, paint);
        }

        paint.setColor(Color.argb(70, 120, 180, 255));
        canvas.drawRoundRect(new RectF(10f, h * 0.12f, w * 0.70f, h * 0.18f), 8f, 8f, paint);
        paint.setColor(Color.rgb(235, 240, 250));
        paint.setTextSize(h * 0.030f);
        canvas.drawText(hintText(), 22f, h * 0.16f, paint);
    }

    // ================= РАБОЧИЙ СТОЛ / СБОРКА =================
    private void drawPowerMode(Canvas canvas, float w, float h) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;

        RectF top = new RectF(c.left + c.width()*0.04f, c.top, c.right - c.width()*0.04f, c.top + c.height()*0.47f);
        shadow.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(top.left + 6f, top.top + 8f, top.right + 6f, top.bottom + 8f), 16f, 16f, shadow);
        paint.setColor(Color.rgb(248, 250, 253));
        canvas.drawRoundRect(top, 16f, 16f, paint);
        paint.setColor(Color.rgb(185, 190, 200));
        canvas.drawRoundRect(top, 16f, 16f, stroke);
        drawTopScreenLive(canvas, top);

        float midY = c.top + c.height() * 0.50f;
        paint.setColor(Color.rgb(200, 204, 214));
        canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.24f, midY - 6f,
                c.centerX() + c.width()*0.24f, midY + 6f), 6f, 6f, paint);

        RectF low = new RectF(c.left, lowTop, c.right, c.bottom);
        shadow.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(low.left + 6f, low.top + 10f, low.right + 6f, low.bottom + 10f), 16f, 16f, shadow);
        paint.setColor(Color.rgb(244, 246, 250));
        canvas.drawRoundRect(low, 16f, 16f, paint);
        paint.setColor(Color.rgb(180, 185, 195));
        canvas.drawRoundRect(low, 16f, 16f, stroke);

        drawSpeakersAndPadsPlaced(canvas, c, lowTop);
        drawBottomScreenLive(canvas, c, lowTop);
        drawPowerButton(canvas, powerBtnRect, powered);
        drawTriggersPlaced(canvas, c, lowTop);

        if (!powered) {
            shadow.setColor(Color.argb(80, 0, 0, 0));
            canvas.drawRoundRect(new RectF(packBtnRect.left + 3f, packBtnRect.top + 4f,
                    packBtnRect.right + 3f, packBtnRect.bottom + 4f), 9f, 9f, shadow);
            paint.setShader(btnGreenShader);
            canvas.drawRoundRect(packBtnRect, 9f, 9f, paint);
            paint.setShader(null);
            paint.setColor(Color.WHITE);
            paint.setTextSize(h * 0.036f);
            canvas.drawText("УПАКОВАТЬ", packBtnRect.centerX() - h * 0.085f,
                    packBtnRect.centerY() + h * 0.012f, paint);
        }
    }

    private void drawTriggersPlaced(Canvas canvas, RectF c, float lowTop) {
        float lowH = c.bottom - lowTop;
        RectF l = new RectF(c.left + c.width()*0.16f, lowTop + 2f,
                c.left + c.width()*0.32f, lowTop + lowH*0.12f);
        RectF r = new RectF(c.right - c.width()*0.32f, lowTop + 2f,
                c.right - c.width()*0.16f, lowTop + lowH*0.12f);
        paint.setColor(Color.rgb(210, 214, 222));
        canvas.drawRoundRect(l, 6f, 6f, paint);
        canvas.drawRoundRect(r, 6f, 6f, paint);
        paint.setColor(Color.rgb(140, 145, 158));
        stroke.setStrokeWidth(2f);
        canvas.drawRoundRect(l, 6f, 6f, stroke);
        canvas.drawRoundRect(r, 6f, 6f, stroke);
        stroke.setStrokeWidth(3f);
    }

    // ================= УПАКОВКА =================
    private void drawPackBuild(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawRoundRect(new RectF(boxRect.left + 12f, boxRect.bottom - 10f,
                boxRect.right + 16f, boxRect.bottom + 24f), 14f, 14f, paint);

        paint.setShader(new LinearGradient(boxRect.left, boxRect.top, boxRect.right, boxRect.bottom,
                Color.rgb(196, 146, 88), Color.rgb(130, 88, 46), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(boxRect, 12f, 12f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(100, 68, 36));
        canvas.drawRoundRect(boxRect, 12f, 12f, stroke);

        paint.setColor(Color.rgb(108, 74, 40));
        canvas.drawRect(boxRect.left + 8f, boxRect.top + 8f,
                boxRect.right - 8f, boxRect.bottom - 8f, paint);
        paint.setColor(Color.argb(70, 0, 0, 0));
        canvas.drawRect(boxRect.left + 8f, boxRect.top + 8f,
                boxRect.right - 8f, boxRect.top + 26f, paint);

        RectF con = new RectF(boxRect.left + 18f, boxRect.top + 26f,
                boxRect.right - 18f, boxRect.bottom - 74f);
        paint.setShader(new LinearGradient(con.left, con.top, con.left, con.bottom,
                Color.rgb(255, 255, 255), Color.rgb(220, 224, 232), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(con, 12f, 12f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(170, 175, 188));
        canvas.drawRoundRect(con, 12f, 12f, stroke);

        RectF scrTop = new RectF(con.left + 26f, con.top + 10f, con.right - 26f, con.centerY() - 2f);
        RectF scrBot = new RectF(con.left + 20f, con.centerY() + 4f, con.right - 20f, con.bottom - 10f);
        drawScreen(canvas, scrTop);
        drawScreen(canvas, scrBot);

        if (dragging && dragIndex >= 0) {
            DragPart p = parts.get(dragIndex);
            paint.setColor(Color.argb((int)(60 + 60 * time), 120, 220, 255));
            canvas.drawRoundRect(p.target, 6f, 6f, paint);
        }

        if (getPart("charger").placed) drawCharger(canvas, parts.indexOf(getPart("charger")));
        if (getPart("cartridge").placed) drawCartridge(canvas, parts.indexOf(getPart("cartridge")));
        if (getPart("stylus").placed) drawStylus(canvas, parts.indexOf(getPart("stylus")));

        if (stage == ST_CLOSED) {
            float lidH = boxRect.height() * (1f - (1f - boxLidAnim) * 0.85f);
            paint.setShader(new LinearGradient(boxRect.left, boxRect.top, boxRect.right, boxRect.top + lidH,
                    Color.rgb(214, 162, 100), Color.rgb(160, 112, 64), Shader.TileMode.CLAMP));
            canvas.drawRect(boxRect.left, boxRect.top, boxRect.right, boxRect.top + lidH, paint);
            paint.setShader(null);
            paint.setColor(Color.argb(50, 255, 255, 255));
            canvas.drawRect(boxRect.left + 6f, boxRect.top + 4f, boxRect.right - 6f, boxRect.top + 14f, paint);
            paint.setColor(Color.rgb(250, 240, 210));
            paint.setTextSize(boxRect.height() * 0.11f);
            canvas.drawText("FLIPSTATION", boxRect.centerX() - boxRect.width()*0.30f,
                    boxRect.top + lidH * 0.55f, paint);
            paint.setColor(Color.rgb(220, 190, 90));
            canvas.drawRect(boxRect.centerX() - 4f, boxRect.top, boxRect.centerX() + 4f,
                    boxRect.top + lidH, paint);
        } else {
            paint.setShader(new LinearGradient(0, boxRect.top - boxRect.height()*0.4f, 0, boxRect.top,
                    Color.rgb(180, 130, 76), Color.rgb(140, 98, 54), Shader.TileMode.CLAMP));
            canvas.drawRect(boxRect.left - 8f, boxRect.top - boxRect.height()*0.4f,
                    boxRect.right + 8f, boxRect.top, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(110, 75, 40));
            canvas.drawRect(boxRect.left - 8f, boxRect.top - boxRect.height()*0.4f,
                    boxRect.right + 8f, boxRect.top - boxRect.height()*0.4f + 5f, paint);
            paint.setColor(Color.rgb(200, 150, 92));
            Path leftFlap = new Path();
            leftFlap.moveTo(boxRect.left - 8f, boxRect.top - boxRect.height()*0.4f);
            leftFlap.lineTo(boxRect.left + boxRect.width()*0.22f, boxRect.top);
            leftFlap.lineTo(boxRect.left - 8f, boxRect.top);
            leftFlap.close();
            canvas.drawPath(leftFlap, paint);
            Path rightFlap = new Path();
            rightFlap.moveTo(boxRect.right + 8f, boxRect.top - boxRect.height()*0.4f);
            rightFlap.lineTo(boxRect.right - boxRect.width()*0.22f, boxRect.top);
            rightFlap.lineTo(boxRect.right + 8f, boxRect.top);
            rightFlap.close();
            canvas.drawPath(rightFlap, paint);
        }

        List<String> ids = currentDragIds(-1);
        for (DragPart p : parts) {
            if (!p.placed && ids.contains(p.id) && inventory.contains(p.id)) drawDraggable(canvas, p);
        }
    }

    private void drawCharger(Canvas canvas, int idx) {
        RectF r = parts.get(idx).target;
        paint.setColor(Color.rgb(36, 40, 52));
        canvas.drawRoundRect(r, 8f, 8f, paint);
        paint.setColor(Color.rgb(235, 235, 245));
        canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.left + 18f, r.bottom - 6f), 3f, 3f, paint);
        paint.setColor(Color.rgb(60, 140, 235));
        stroke.setStrokeWidth(4f);
        Path cable = new Path();
        cable.moveTo(r.left + 18f, r.centerY());
        cable.quadTo(r.centerX(), r.top, r.right - 8f, r.centerY());
        canvas.drawPath(cable, stroke);
        stroke.setStrokeWidth(3f);
    }

    private void drawCartridge(Canvas canvas, int idx) {
        RectF r = parts.get(idx).target;
        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                Color.rgb(70, 180, 100), Color.rgb(35, 120, 60), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, 6f, 6f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(240, 220, 120));
        canvas.drawRect(r.left + 6f, r.top + 8f, r.right - 6f, r.top + 26f, paint);
        paint.setColor(Color.rgb(20, 26, 40));
        canvas.drawRect(r.left + 10f, r.bottom - 16f, r.right - 10f, r.bottom - 8f, paint);
    }

    private void drawStylus(Canvas canvas, int idx) {
        RectF r = parts.get(idx).target;
        paint.setColor(Color.rgb(225, 229, 238));
        canvas.drawRoundRect(r, 4f, 4f, paint);
        paint.setColor(Color.rgb(120, 124, 136));
        canvas.drawCircle(r.right - 4f, r.centerY(), 3f, paint);
    }

    private void drawSoldScene(Canvas canvas, float w, float h) {
        float alpha = Math.min(1f, moneyAnim);
        paint.setColor(Color.argb((int)(255 * alpha), 80, 230, 120));
        paint.setTextSize(h * 0.11f);
        canvas.drawText("+$100", w * 0.22f, h * 0.32f, paint);
        paint.setColor(Color.argb((int)(200 * alpha), 255, 255, 255));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("На счету: $" + balance, w * 0.22f, h * 0.38f, paint);
        paint.setColor(Color.rgb(200, 220, 255));
        paint.setTextSize(h * 0.03f);
        canvas.drawText("Тап — вернуться к BuyBay", w * 0.22f, h * 0.45f, paint);
    }

    // ================= ДЕТАЛИ / МОДЕЛЬКИ =================
    private void drawPowerButton(Canvas canvas, RectF r, boolean on) {
        paint.setColor(on ? Color.rgb(200, 205, 215) : Color.rgb(150, 154, 164));
        canvas.drawRoundRect(r, 6f, 6f, paint);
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
            canvas.drawRect(sr.left + 4f, sr.top + 4f, sr.right - 4f, sr.top + 20f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(10f);
            canvas.drawText("FlipStation OS", sr.left + 10f, sr.top + 15f, paint);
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
            canvas.drawRect(sr.left + 3f, sr.top + 3f, sr.right - 3f, sr.top + 15f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(9f);
            canvas.drawText("Страница " + (page + 1) + "/" + totalPages, sr.left + 8f, sr.top + 12f, paint);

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
        paint.setShader(btnGreenShader);
        canvas.drawRoundRect(btn, 10f, 10f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.045f);
        canvas.drawText("ВКЛЮЧИТЬ", btn.centerX() - h * 0.10f, btn.centerY() + h * 0.015f, paint);
    }

    private void drawPartIfPlaced(Canvas canvas, String id) {
        for (DragPart p : parts) {
            if (p.id.equals(id) && p.placed) { drawPlaced(canvas, p); return; }
        }
    }

    private void drawConsoleBase(Canvas canvas, RectF r) {
        boolean bottomPlaced = getPart("bottom").placed;
        boolean hingePlaced = getPart("hinge").placed;
        boolean topPlaced = getPart("top").placed;

        if (!bottomPlaced) {
            paint.setColor(Color.rgb(210, 214, 220));
            canvas.drawRoundRect(new RectF(r.left, r.top + r.height()*0.55f, r.right, r.bottom), 14f, 14f, paint);
        } else {
            RectF low = new RectF(r.left, r.top + r.height()*0.52f, r.right, r.bottom);
            float lowH = low.height();
            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(low.left + 6f, low.top + 8f, low.right + 6f, low.bottom + 8f), 16f, 16f, shadow);
            paint.setColor(Color.rgb(248, 250, 253));
            canvas.drawRoundRect(low, 16f, 16f, paint);
            paint.setColor(Color.rgb(180, 185, 195));
            canvas.drawRoundRect(low, 16f, 16f, stroke);

            boolean boardPlaced = getPart("board").placed;
            boolean batPlaced = getPart("battery").placed;
            boolean spkLPlaced = getPart("speakerL").placed;
            boolean spkRPlaced = getPart("speakerR").placed;

            float bw = r.width() * 0.38f, bh = lowH * 0.42f;
            float bx = r.centerX() - bw / 2f, by = low.top + lowH * 0.16f;
            if (!boardPlaced) drawRecess(canvas, new RectF(bx - 4f, by - 4f, bx + bw + 4f, by + bh + 4f), 6f);

            float batW = r.width() * 0.22f, batH = lowH * 0.34f;
            float batX = r.left + r.width() * 0.06f, batY = low.top + lowH * 0.28f;
            if (!batPlaced) drawRecess(canvas, new RectF(batX - 3f, batY - 3f, batX + batW + 3f, batY + batH + 3f), 5f);

            float spkCy = low.top + lowH * 0.44f;
            if (!spkLPlaced) drawCircularRecess(canvas, r.left + r.width()*0.12f, spkCy, 15f);
            if (!spkRPlaced) drawCircularRecess(canvas, r.right - r.width()*0.12f, spkCy, 15f);

            paint.setColor(Color.rgb(120, 125, 135));
            paint.setTextSize(r.height() * 0.032f);
            canvas.drawText("FlipStation", low.left + low.width()*0.42f, low.bottom - low.height()*0.08f, paint);
        }

        if (hingePlaced) {
            float midY = r.top + r.height() * 0.50f;
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, paint);
            paint.setColor(Color.rgb(130, 135, 145));
            canvas.drawRoundRect(new RectF(r.centerX() - r.width()*0.22f, midY - 6f,
                    r.centerX() + r.width()*0.22f, midY + 6f), 6f, 6f, stroke);
        }

        if (topPlaced) {
            RectF top = new RectF(r.left + r.width()*0.04f, r.top, r.right - r.width()*0.04f, r.top + r.height()*0.47f);
            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(top.left + 6f, top.top + 8f, top.right + 6f, top.bottom + 8f), 16f, 16f, shadow);
            paint.setColor(Color.rgb(248, 250, 253));
            canvas.drawRoundRect(top, 16f, 16f, paint);
            paint.setColor(Color.rgb(185, 190, 200));
            canvas.drawRoundRect(top, 16f, 16f, stroke);

            if (!getPart("topScreen").placed) {
                RectF recess = new RectF(
                        r.left + r.width()*0.14f, r.top + r.height()*0.08f,
                        r.right - r.width()*0.14f, r.top + r.height()*0.42f);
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
        canvas.drawRect(r.left + 2f, r.top + 2f, r.right - 2f, r.top + 6f, paint);
    }

    private void drawCircularRecess(Canvas canvas, float cx, float cy, float radius) {
        paint.setColor(Color.rgb(170, 175, 188));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setColor(Color.rgb(198, 202, 212));
        canvas.drawCircle(cx, cy, radius - 2f, paint);
    }

    private DragPart getPart(String id) {
        for (DragPart p : parts) if (p.id.equals(id)) return p;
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
                canvas.drawRect(c.centerX() - c.width()*0.045f, c.top + c.height()*0.42f,
                        c.centerX() + c.width()*0.045f, lowTop + lowH*0.08f, paint);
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
        } else if (p.id.equals("battery")) {
            float batW = c.width() * 0.22f, batH = lowH * 0.34f;
            float batX = c.left + c.width() * 0.06f, batY = lowTop + lowH * 0.28f;
            paint.setShader(new LinearGradient(batX, batY, batX, batY + batH,
                    Color.rgb(70, 70, 170), Color.rgb(30, 30, 90), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(batX, batY, batX + batW, batY + batH), 5f, 5f, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(220, 220, 230));
            canvas.drawRect(batX + batW, batY + batH*0.35f, batX + batW + 5f, batY + batH*0.65f, paint);
        } else if (p.id.equals("speakerL")) {
            drawSpeaker(canvas, c.left + c.width()*0.12f, lowTop + lowH*0.44f);
        } else if (p.id.equals("speakerR")) {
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
            drawShoulder(canvas, c.left + c.width()*0.16f, lowTop + 2f,
                    c.left + c.width()*0.32f, lowTop + lowH*0.12f);
        } else if (p.id.equals("btnR")) {
            drawShoulder(canvas, c.right - c.width()*0.32f, lowTop + 2f,
                    c.right - c.width()*0.16f, lowTop + lowH*0.12f);
        } else if (p.id.equals("btnSel")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.20f, c.bottom - lowH*0.14f,
                    c.centerX() - c.width()*0.02f, c.bottom - lowH*0.05f), 4f, 4f, paint);
        } else if (p.id.equals("btnStart")) {
            paint.setColor(Color.rgb(190, 194, 204));
            canvas.drawRoundRect(new RectF(c.centerX() + c.width()*0.02f, c.bottom - lowH*0.14f,
                    c.centerX() + c.width()*0.20f, c.bottom - lowH*0.05f), 4f, 4f, paint);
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
            paint.setColor(colors[i]);
            canvas.drawCircle(pos[i][0], pos[i][1], s*0.28f, paint);
        }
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

        if (p.id.equals("charger")) {
            paint.setColor(Color.rgb(40, 44, 56));
            canvas.drawRoundRect(new RectF(r.left + 6f, r.top + 6f, r.right - 20f, r.bottom - 6f), 4f, 4f, paint);
            paint.setColor(Color.rgb(60, 140, 235));
            stroke.setStrokeWidth(3f);
            canvas.drawLine(r.left + 26f, r.centerY(), r.right - 8f, r.centerY(), stroke);
            stroke.setStrokeWidth(3f);
        } else if (p.id.equals("cartridge")) {
            paint.setColor(Color.rgb(50, 150, 80));
            canvas.drawRoundRect(new RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 4f, 4f, paint);
            paint.setColor(Color.rgb(230, 200, 90));
            canvas.drawRect(r.left + 10f, r.top + 10f, r.right - 10f, r.top + 24f, paint);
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
            boolean done = i < screwDone.length && screwDone[i];
            paint.setColor(done ? Color.rgb(50, 52, 60) : Color.rgb(235, 235, 245));
            canvas.drawCircle(x, y, 10f, paint);
            if (!done) {
                paint.setColor(Color.rgb(90, 90, 105));
                canvas.drawLine(x - 5f, y, x + 5f, y, stroke);
                canvas.drawLine(x, y - 5f, x, y + 5f, stroke);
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
        paint.setColor(Color.rgb(20, 26, 40));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, paint);
        paint.setColor(Color.rgb(80, 140, 220));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, stroke);

        paint.setColor(Color.rgb(200, 220, 255));
        paint.setTextSize(h * 0.045f);
        canvas.drawText("PORTABLESTATION SERVICE MODE", left + 24f, top + h * 0.07f, paint);

        int cols = 4, rows = 3;
        float cw = (right - left - 80f) / cols;
        float ch = (bottom - top - h * 0.22f) / rows;
        float startX = left + 40f, startY = top + h * 0.12f;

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
        canvas.drawRect(pbLeft, pbTop, pbRight, pbBottom, paint);
        paint.setColor(Color.rgb(80, 200, 120));
        float fillW = (pbRight - pbLeft) * ((float)flashProgress / (float)flashNeed);
        canvas.drawRect(pbLeft, pbTop, pbLeft + fillW, pbBottom, paint);

        paint.setColor(Color.rgb(160, 180, 220));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("ПРОШИВКА: " + flashProgress + "/" + flashNeed, pbLeft, pbTop - 10f, paint);
    }

    // ================= ВЗАИМОДЕЙСТВИЕ =================
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        curX = x; curY = y;
        int action = event.getAction();

        if (soundBtn.contains(x, y) && action == MotionEvent.ACTION_UP) {
            soundOn = !soundOn; invalidate(); return true;
        }

        if (!inMenu && homeBtn.contains(x, y) && action == MotionEvent.ACTION_UP) {
            playClick();
            if (stage == ST_DESK) {
                stage = ST_BUILD;
                layoutParts();
            } else {
                stage = ST_DESK;
                marketOpen = false;
            }
            invalidate();
            return true;
        }

        if (inMenu) {
            if (action == MotionEvent.ACTION_UP && playBtn.contains(x, y)) {
                playClick(); inMenu = false; stage = ST_DESK; invalidate();
            }
            return true;
        }

        if (stage == ST_DESK) {
            if (action == MotionEvent.ACTION_UP) {
                if (buyConsoleBtn.contains(x, y)) {
                    marketOpen = true;
                    marketTab = "CONSOLES";
                    invalidate();
                    return true;
                }
                if (buyPartsBtn.contains(x, y)) {
                    marketOpen = true;
                    marketTab = "PARTS";
                    invalidate();
                    return true;
                }
                if (marketOpen) {
                    RectF monitor = new RectF(getWidth() * 0.06f, getHeight() * 0.14f,
                            getWidth() * 0.64f, getHeight() * 0.66f);
                    RectF screen = new RectF(monitor.left + 14f, monitor.top + 14f,
                            monitor.right - 14f, monitor.bottom - 40f);
                    if (marketTab.equals("CONSOLES")) {
                        int rows = 4;
                        for (int i = 0; i < rows && i < listings.size(); i++) {
                            float cy = screen.top + 34f + i * (screen.height() - 44f) / rows;
                            RectF row = new RectF(screen.left + 6f, cy, screen.right - 6f, cy + 28f);
                            if (row.contains(x, y)) {
                                selectedListing = i; playClick(); invalidate(); return true;
                            }
                        }
                        if (selectedListing >= 0 && buySelectedBtn.contains(x, y)) {
                            Listing l = listings.get(selectedListing);
                            if (!l.bought && balance >= l.price) {
                                balance -= l.price;
                                l.bought = true;
                                hasBrokenConsole = true;
                                playBuy();
                                marketOpen = false;
                                startTeardown(l);
                            } else playError();
                            invalidate();
                            return true;
                        }
                    } else {
                        int rows = 6;
                        for (int i = 0; i < rows && i < PART_CATALOG.length; i++) {
                            String[] item = PART_CATALOG[i];
                            float cy = screen.top + 30f + i * (screen.height() - 40f) / rows;
                            RectF row = new RectF(screen.left + 6f, cy, screen.right - 6f, cy + 20f);
                            if (row.contains(x, y)) {
                                selectedPartIndex = i;
                                int price = Integer.parseInt(item[2]);
                                if (balance >= price) {
                                    balance -= price;
                                    inventory.add(item[0]);
                                    playBuy();
                                } else playError();
                                invalidate();
                                return true;
                            }
                        }
                    }
                }
            }
            return true;
        }

        // ===== РАЗБОР =====
        if (stage == ST_TEARDOWN) {
            if (action == MotionEvent.ACTION_DOWN) {
                for (int i = teardownParts.size() - 1; i >= 0; i--) {
                    TeardownPart tp = teardownParts.get(i);
                    if (tp.removed) continue;
                    RectF r = new RectF(tp.x, tp.y, tp.x + tp.w, tp.y + tp.h);
                    if (r.contains(x, y)) {
                        dragTeardownIndex = i;
                        dragTdDx = x - tp.x;
                        dragTdDy = y - tp.y;
                        break;
                    }
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (dragTeardownIndex >= 0) {
                    TeardownPart tp = teardownParts.get(dragTeardownIndex);
                    tp.x = x - dragTdDx;
                    tp.y = y - dragTdDy;
                    invalidate();
                }
            } else if (action == MotionEvent.ACTION_UP) {
                if (dragTeardownIndex >= 0) {
                    TeardownPart tp = teardownParts.get(dragTeardownIndex);
                    if (inventoryRect.contains(x, y) && tp.good) {
                        tp.removed = true;
                        inventory.add(tp.id);
                        playSilk();
                        teardownIndex++;
                    } else if (trashRect.contains(x, y) && !tp.good) {
                        tp.removed = true;
                        playTrash();
                        teardownIndex++;
                    }
                    if (teardownIndex >= teardownParts.size()) {
                        stage = ST_BUILD;
                        buildStage = B_BOTTOM;
                        layoutParts();
                    }
                    dragTeardownIndex = -1;
                    invalidate();
                }
            }
            return true;
        }

        if (stage == ST_SOLD) {
            if (action == MotionEvent.ACTION_UP) {
                stage = ST_DESK;
                marketOpen = false;
                inventory.clear();
                for (DragPart p : parts) p.placed = false;
                buildStage = B_BOTTOM;
                invalidate();
            }
            return true;
        }

        if (stage == ST_CLOSED) {
            if (action == MotionEvent.ACTION_DOWN) { swipeStartY = y; swipeStartX = x; }
            else if (action == MotionEvent.ACTION_UP) {
                if (swipeStartY - y > 40f) {
                    playSell();
                    balance += 100;
                    stage = ST_SOLD;
                    moneyAnim = 0f;
                    animateMoney();
                }
            }
            return true;
        }

        if (stage == ST_PACK) {
            if (action == MotionEvent.ACTION_DOWN) {
                List<String> ids = currentDragIds(-1);
                for (int i = parts.size() - 1; i >= 0; i--) {
                    DragPart p = parts.get(i);
                    if (p.placed || !ids.contains(p.id) || !inventory.contains(p.id)) continue;
                    if (x >= p.x - 12 && x <= p.x + p.w + 12 && y >= p.y - 12 && y <= p.y + p.h + 12) {
                        dragIndex = i; dragDx = x - p.x; dragDy = y - p.y; dragging = true; break;
                    }
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (dragging && dragIndex >= 0) {
                    DragPart p = parts.get(dragIndex);
                    p.x = x - dragDx; p.y = y - dragDy; invalidate();
                }
            } else if (action == MotionEvent.ACTION_UP) {
                if (dragging && dragIndex >= 0) {
                    DragPart p = parts.get(dragIndex);
                    float px = p.x + p.w / 2f, py = p.y + p.h / 2f;
                    RectF t = p.target;
                    if (px >= t.left - 24f && px <= t.right + 24f
                            && py >= t.top - 24f && py <= t.bottom + 24f) {
                        p.placed = true; playSilk();
                        if (getPart("charger").placed && getPart("cartridge").placed
                                && getPart("stylus").placed) {
                            playPack(); stage = ST_CLOSED; animateLid();
                        }
                    }
                    dragIndex = -1; dragging = false; invalidate();
                }
            }
            return true;
        }

        if (stage == ST_POWERED) {
            if (action == MotionEvent.ACTION_DOWN) {
                if (powerBtnRect.contains(x, y)) {
                    powered = !powered;
                    if (powered) playPowerOn(); else playPowerOff();
                    invalidate(); return true;
                }
                if (!powered && packBtnRect.contains(x, y)) {
                    playClick(); stage = ST_PACK; layoutParts(); invalidate(); return true;
                }
                swipeStartX = x; swipeStartY = y; swipeDx = 0;
            } else if (action == MotionEvent.ACTION_MOVE) {
                swipeDx = x - swipeStartX;
            } else if (action == MotionEvent.ACTION_UP) {
                if (powered && Math.abs(swipeDx) > 40f) {
                    homePage += swipeDx < 0 ? 1 : -1;
                    homePage = Math.max(0, Math.min(2, homePage));
                    playClick();
                }
                swipeDx = 0f; invalidate();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            if (stage == ST_DONE) {
                RectF btn = new RectF(getWidth() * 0.20f, getHeight() * 0.80f,
                        getWidth() * 0.60f, getHeight() * 0.88f);
                if (btn.contains(x, y)) {
                    playPowerOn(); stage = ST_POWERED; powered = true; invalidate();
                }
                return true;
            }
            List<String> ids = currentDragIds(buildStage);
            for (int i = parts.size() - 1; i >= 0; i--) {
                DragPart p = parts.get(i);
                if (p.placed || !ids.contains(p.id) || !inventory.contains(p.id)) continue;
                if (x >= p.x - 10 && x <= p.x + p.w + 10 && y >= p.y - 10 && y <= p.y + p.h + 10) {
                    dragIndex = i; dragDx = x - p.x; dragDy = y - p.y; dragging = true; break;
                }
            }
            if (stage == ST_BUILD) {
                if (buildStage == B_SCREW) {
                    for (int i = 0; i < screwPoints.size(); i++) {
                        if (screwDone[i]) continue;
                        float sx = screwPoints.get(i)[0], sy = screwPoints.get(i)[1];
                        if (Math.hypot(x - sx, y - sy) < 18f) {
                            screwDone[i] = true; screwsDone++; playScrewScrape();
                            if (screwsDone >= screwCount) { buildStage = B_BATTERY; layoutParts(); }
                            invalidate(); return true;
                        }
                    }
                } else if (buildStage == B_WIRES) {
                    for (int i = 0; i < wireCount; i++) {
                        if (i < wireDone) continue;
                        float sx = wireStart.get(i)[0], sy = wireStart.get(i)[1];
                        if (Math.hypot(x - sx, y - sy) < 30f) { activeWire = i; break; }
                    }
                }
            } else if (stage == ST_FLASH) {
                float w = getWidth(), h = getHeight();
                float left = w * 0.18f, top = h * 0.14f, right = w * 0.64f, bottom = h * 0.82f;
                int cols = 4, rows = 3;
                float cw = (right - left - 80f) / cols;
                float ch = (bottom - top - h * 0.22f) / rows;
                float startX = left + 40f, startY = top + h * 0.12f;
                int col = (int)((x - startX) / cw);
                int row = (int)((y - startY) / ch);
                if (col >= 0 && col < cols && row >= 0 && row < rows) {
                    int idx = row * cols + col;
                    if (idx == flashTargetIndex) {
                        flashProgress++; playFlash(); spawnSparks(x, y, 5);
                        if (flashProgress >= flashNeed) stage = ST_DONE;
                        else generateFlashGrid();
                        invalidate(); return true;
                    }
                }
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (dragging && dragIndex >= 0) {
                DragPart p = parts.get(dragIndex);
                p.x = x - dragDx; p.y = y - dragDy; invalidate();
            } else if (stage == ST_BUILD && buildStage == B_WIRES && activeWire >= 0) {
                invalidate();
            }
        } else if (action == MotionEvent.ACTION_UP) {
            if (dragging && dragIndex >= 0) {
                tryPlace(parts.get(dragIndex));
                dragIndex = -1; dragging = false; invalidate();
            } else if (stage == ST_BUILD && buildStage == B_WIRES && activeWire >= 0) {
                float ex = wireEnd.get(activeWire)[0], ey = wireEnd.get(activeWire)[1];
                if (Math.hypot(x - ex, y - ey) < 36f) {
                    wireDone++; playSpark(); spawnSparks(ex, ey, 14);
                    if (wireDone >= wireCount) { buildStage = B_BOTTOM_SCREEN; layoutParts(); }
                }
                activeWire = -1; invalidate();
            }
        }
        return true;
    }

    private void animateLid() {
        boxLidAnim = 0f;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(700);
        a.addUpdateListener(anim -> { boxLidAnim = (float) anim.getAnimatedValue(); invalidate(); });
        a.start();
    }

    private void animateMoney() {
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(900);
        a.addUpdateListener(anim -> { moneyAnim = (float) anim.getAnimatedValue(); invalidate(); });
        a.start();
    }

    private void tryPlace(DragPart p) {
        if (!inventory.contains(p.id)) return;
        float px = p.x + p.w / 2f, py = p.y + p.h / 2f;
        RectF t = p.target;
        boolean ok = px >= t.left - 20f && px <= t.right + 20f
                && py >= t.top - 20f && py <= t.bottom + 20f;
        if (ok) {
            p.placed = true;
            playSilk();
            List<String> ids = currentDragIds(buildStage);
            boolean anyLeft = false;
            for (DragPart q : parts) {
                if (ids.contains(q.id) && !q.placed && inventory.contains(q.id)) { anyLeft = true; break; }
            }
            if (!anyLeft) {
                if (buildStage == B_BOTTOM) buildStage = B_HINGE;
                else if (buildStage == B_HINGE) buildStage = B_TOP;
                else if (buildStage == B_TOP) buildStage = B_TOP_SCREEN;
                else if (buildStage == B_TOP_SCREEN) buildStage = B_BOARD;
                else if (buildStage == B_BOARD) buildStage = B_SCREW;
                else if (buildStage == B_BATTERY) buildStage = B_WIRES;
                else if (buildStage == B_BOTTOM_SCREEN) buildStage = B_SPEAKERS;
                else if (buildStage == B_SPEAKERS) {
                    if (getPart("speakerL").placed && getPart("speakerR").placed) buildStage = B_PADS;
                }
                else if (buildStage == B_PADS) buildStage = B_BUTTONS;
                else if (buildStage == B_BUTTONS) stage = ST_FLASH;
            }
            layoutParts();
        } else {
            layoutParts();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        musicPlaying = false;
        try { if (musicTrack != null) musicTrack.release(); } catch (Exception ignored) {}
    }
}
