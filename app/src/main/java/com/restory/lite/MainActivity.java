package com.restory.lite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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

    private Shader bgWallShader, bgTableShader, panelShader, playShader, btnGreenShader, btnBlueShader, monitorShader;

    private boolean inMenu = true;
    private final RectF playBtn = new RectF();
    private final RectF soundBtn = new RectF();
    private final RectF homeBtn = new RectF();

    private boolean soundOn = true;
    private AudioTrack musicTrack;
    private volatile boolean musicPlaying = false;
    private Thread musicThread;
    private final Random audioRnd = new Random();

    // Этапы
    private static final int ST_DESK = 0;
    private static final int ST_BUILD = 1;
    private static final int ST_MINI = 2;
    private static final int ST_FLASH = 3;
    private static final int ST_DONE = 4;
    private static final int ST_POWERED = 5;
    private static final int ST_PACK = 6;
    private static final int ST_CLOSED = 7;
    private static final int ST_TENDER = 8;
    private static final int ST_SOLD = 9;

    // Мини-игры
    private static final int MINI_NONE = -1;
    private static final int MINI_RIBBON = 0;
    private static final int MINI_SCREEN_TOP = 1;
    private static final int MINI_SCREEN_BOTTOM = 2;
    private static final int MINI_WIRE = 3;

    static class Part {
        String id, name;
        float w, h;
        Part(String id, String name, float w, float h) {
            this.id = id; this.name = name; this.w = w; this.h = h;
        }
    }

    static class License {
        String name, desc;
        int price;
        boolean bought;
    }

    static class Buyer {
        String name;
        int offer;
    }

    private final List<Part> catalog = new ArrayList<>();
    private final List<String> placedIds = new ArrayList<>();
    private final List<License> licenses = new ArrayList<>();
    private final List<Buyer> buyers = new ArrayList<>();

    private int stage = ST_DESK;
    private int buildIndex = 0;
    private int balance = 100;
    private int selectedLicense = -1;
    private int activeMini = MINI_NONE;
    private int miniProgress = 0;
    private String activePartId = null;

    private int dragIndex = -1;
    private float dragDx, dragDy;
    private boolean dragging = false;
    private float curX, curY;

    private float panelScrollY = 0f;
    private float panelScrollStart = 0f;

    private final boolean[] screwDone = new boolean[4];
    private int screwsDone = 0;
    private final int screwCount = 4;
    private int wireDone = 0;
    private final int wireCount = 2;
    private int activeWire = -1;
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
    private final RectF buyLicenseBtn = new RectF();
    private final RectF sellBuyer1 = new RectF();
    private final RectF sellBuyer2 = new RectF();
    private final RectF sellBuyer3 = new RectF();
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
    private int lastSalePrice = 100;

    // Мини-игра: ползунок
    private float sliderPos = 0.5f;
    private float sliderTarget = 0.5f;
    private float sliderDir = 1f;

    // Искры
    private static class Spark {
        float x, y, vx, vy, life, maxLife;
        Spark(float x, float y, float vx, float vy, float life) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.life = life; this.maxLife = life;
        }
    }
    private final List<Spark> sparks = new ArrayList<>();
    private boolean sparkLoopRunning = false;

    public GameView(Context ctx) {
        super(ctx);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3f);
        shadow.setColor(Color.argb(90, 0, 0, 0));
        shadow.setStyle(Paint.Style.FILL);

        // Каталог деталей — теперь всё по одной
        catalog.add(new Part("bottom_case", "НИЖНИЙ КОРПУС", 130f, 52f));
        catalog.add(new Part("top_case", "ВЕРХНИЙ КОРПУС", 130f, 60f));
        catalog.add(new Part("hinge", "ШАРНИР", 96f, 14f));
        catalog.add(new Part("dpad_panel", "ПАНЕЛЬ D-PAD", 50f, 44f));
        catalog.add(new Part("abxy_panel", "ПАНЕЛЬ ABXY", 50f, 44f));
        catalog.add(new Part("dpad_btn", "D-PAD", 40f, 40f));
        catalog.add(new Part("btn_a", "КНОПКА A", 18f, 18f));
        catalog.add(new Part("btn_b", "КНОПКА B", 18f, 18f));
        catalog.add(new Part("btn_x", "КНОПКА X", 18f, 18f));
        catalog.add(new Part("btn_y", "КНОПКА Y", 18f, 18f));
        catalog.add(new Part("btn_sel", "SELECT", 32f, 15f));
        catalog.add(new Part("btn_start", "START", 32f, 15f));
        catalog.add(new Part("btn_l", "ТРИГГЕР L", 34f, 18f));
        catalog.add(new Part("btn_r", "ТРИГГЕР R", 34f, 18f));
        catalog.add(new Part("speaker_l", "ДИНАМИК ЛЕВ", 30f, 30f));
        catalog.add(new Part("speaker_r", "ДИНАМИК ПРАВ", 30f, 30f));
        catalog.add(new Part("screen_bottom", "НИЖНИЙ ЭКРАН", 92f, 42f));
        catalog.add(new Part("board", "ПЛАТА", 110f, 48f));
        catalog.add(new Part("screw_1", "ВИНТ 1", 18f, 18f));
        catalog.add(new Part("screw_2", "ВИНТ 2", 18f, 18f));
        catalog.add(new Part("screw_3", "ВИНТ 3", 18f, 18f));
        catalog.add(new Part("screw_4", "ВИНТ 4", 18f, 18f));
        catalog.add(new Part("battery", "БАТАРЕЯ", 76f, 32f));
        catalog.add(new Part("wire_red", "КРАСНЫЙ ПРОВОД", 70f, 12f));
        catalog.add(new Part("wire_blue", "СИНИЙ ПРОВОД", 70f, 12f));
        catalog.add(new Part("screen_top", "ВЕРХНИЙ ЭКРАН", 100f, 44f));
        catalog.add(new Part("ribbon", "ШЛЕЙФ", 80f, 14f));
        catalog.add(new Part("charger", "ЗАРЯДКА", 90f, 40f));
        catalog.add(new Part("cartridge", "КАРТРИДЖ", 70f, 50f));
        catalog.add(new Part("stylus", "СТИЛУС", 90f, 10f));

        licenses.add(new License("FlipStation", "Базовая лицензия", 30));
        licenses.add(new License("FlipStation Plus", "Расширенная", 60));
        licenses.add(new License("RetroBox", "Классика 8-бит", 45));
        licenses.add(new License("PocketDS", "Двойной экран", 80));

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

    private void playClick() { playSilk(); }
    private void playFlash() { playSpark(); }
    private void playError() { playBuffer(toneBuf(180, 220), 22050); }
    private void playSuccess() { playBuffer(toneBuf(880, 180), 22050); }
    private void playPowerOn() { playBuffer(toneBuf(440, 160), 22050); }
    private void playPowerOff() { playBuffer(toneBuf(300, 180), 22050); }
    private void playPack() { playBuffer(toneBuf(260, 200), 22050); }
    private void playSell() { playBuffer(toneBuf(880, 220), 22050); }
    private void playBuy() { playBuffer(toneBuf(660, 140), 22050); }

    // ================= ПОРЯДОК СБОРКИ =================
    private List<String> order() {
        List<String> r = new ArrayList<>();
        r.add("bottom_case");
        r.add("top_case");
        r.add("hinge");
        r.add("dpad_panel");
        r.add("abxy_panel");
        r.add("dpad_btn");
        r.add("btn_a");
        r.add("btn_b");
        r.add("btn_x");
        r.add("btn_y");
        r.add("btn_sel");
        r.add("btn_start");
        r.add("btn_l");
        r.add("btn_r");
        r.add("speaker_l");
        r.add("speaker_r");
        r.add("screen_bottom");
        r.add("board");
        r.add("screw_1");
        r.add("screw_2");
        r.add("screw_3");
        r.add("screw_4");
        r.add("battery");
        r.add("wire_red");
        r.add("wire_blue");
        r.add("screen_top");
        r.add("ribbon");
        return r;
    }

    private String currentPartId() {
        List<String> o = order();
        if (buildIndex >= o.size()) return null;
        return o.get(buildIndex);
    }

    private Part getPart(String id) {
        for (Part p : catalog) if (p.id.equals(id)) return p;
        return catalog.get(0);
    }

    private boolean isPlaced(String id) {
        return placedIds.contains(id);
    }

    // ================= ГЕОМЕТРИЯ =================
    private void computeTargets() {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float topH = c.height() * 0.47f;

        caseRect = new RectF(c.left, c.top, c.right, c.bottom);

        float bw = c.width() * 0.38f, bh = lowH * 0.42f;
        float bx = c.centerX() - bw / 2f, by = lowTop + lowH * 0.16f;

        float batW = c.width() * 0.22f, batH = lowH * 0.34f;
        float batX = c.left + c.width() * 0.06f, batY = lowTop + lowH * 0.28f;

        float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
        float scrX = c.centerX() - scrW / 2f, scrY = lowTop + lowH * 0.20f;

        // Цели задаются через координаты в drawPlaced — здесь только списки
        screwPoints.clear();
        screwPoints.add(new float[]{bx + 8f, by + 8f});
        screwPoints.add(new float[]{bx + bw - 8f, by + 8f});
        screwPoints.add(new float[]{bx + 8f, by + bh - 8f});
        screwPoints.add(new float[]{bx + bw - 8f, by + bh - 8f});

        wireStart.clear();
        wireEnd.clear();
        wireStart.add(new float[]{batX + batW * 0.8f, batY + batH * 0.3f});
        wireEnd.add(new float[]{bx + 6f, by + bh * 0.4f});
        wireStart.add(new float[]{batX + batW * 0.8f, batY + batH * 0.7f});
        wireEnd.add(new float[]{bx + 6f, by + bh * 0.75f});
    }

    private RectF targetFor(String id) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float topH = c.height() * 0.47f;

        float bw = c.width() * 0.38f, bh = lowH * 0.42f;
        float bx = c.centerX() - bw / 2f, by = lowTop + lowH * 0.16f;
        float batW = c.width() * 0.22f, batH = lowH * 0.34f;
        float batX = c.left + c.width() * 0.06f, batY = lowTop + lowH * 0.28f;
        float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
        float scrX = c.centerX() - scrW / 2f, scrY = lowTop + lowH * 0.20f;

        if (id.equals("bottom_case")) return new RectF(c.left, lowTop, c.right, c.bottom);
        if (id.equals("top_case")) return new RectF(c.left + c.width()*0.04f, c.top, c.right - c.width()*0.04f, c.top + topH);
        if (id.equals("hinge")) return new RectF(c.centerX() - c.width()*0.22f, c.top + c.height()*0.48f,
                c.centerX() + c.width()*0.22f, c.top + c.height()*0.52f);
        if (id.equals("dpad_panel")) return new RectF(c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        if (id.equals("abxy_panel")) return new RectF(c.right - c.width()*0.24f, lowTop + lowH*0.16f,
                c.right - c.width()*0.04f, c.bottom - lowH*0.16f);
        if (id.equals("dpad_btn")) return new RectF(c.left + c.width()*0.04f, lowTop + lowH*0.16f,
                c.left + c.width()*0.24f, c.bottom - lowH*0.16f);
        if (id.equals("btn_a")) return new RectF(c.right - c.width()*0.17f, lowTop + lowH*0.34f,
                c.right - c.width()*0.11f, lowTop + lowH*0.40f);
        if (id.equals("btn_b")) return new RectF(c.right - c.width()*0.17f, lowTop + lowH*0.52f,
                c.right - c.width()*0.11f, lowTop + lowH*0.58f);
        if (id.equals("btn_x")) return new RectF(c.right - c.width()*0.24f, lowTop + lowH*0.43f,
                c.right - c.width()*0.18f, lowTop + lowH*0.49f);
        if (id.equals("btn_y")) return new RectF(c.right - c.width()*0.10f, lowTop + lowH*0.43f,
                c.right - c.width()*0.04f, lowTop + lowH*0.49f);
        if (id.equals("btn_sel")) return new RectF(c.centerX() - c.width()*0.20f, c.bottom - lowH*0.14f,
                c.centerX() - c.width()*0.02f, c.bottom - lowH*0.05f);
        if (id.equals("btn_start")) return new RectF(c.centerX() + c.width()*0.02f, c.bottom - lowH*0.14f,
                c.centerX() + c.width()*0.20f, c.bottom - lowH*0.05f);
        if (id.equals("btn_l")) return new RectF(c.left + c.width()*0.16f, lowTop - lowH*0.02f,
                c.left + c.width()*0.32f, lowTop + lowH*0.10f);
        if (id.equals("btn_r")) return new RectF(c.right - c.width()*0.32f, lowTop - lowH*0.02f,
                c.right - c.width()*0.16f, lowTop + lowH*0.10f);
        if (id.equals("speaker_l")) return new RectF(c.left + c.width()*0.09f, lowTop + lowH*0.36f,
                c.left + c.width()*0.15f, lowTop + lowH*0.52f);
        if (id.equals("speaker_r")) return new RectF(c.right - c.width()*0.15f, lowTop + lowH*0.36f,
                c.right - c.width()*0.09f, lowTop + lowH*0.52f);
        if (id.equals("screen_bottom")) return new RectF(scrX, scrY, scrX + scrW, scrY + scrH);
        if (id.equals("board")) return new RectF(bx, by, bx + bw, by + bh);
        if (id.equals("battery")) return new RectF(batX, batY, batX + batW, batY + batH);
        if (id.equals("screen_top")) return new RectF(c.left + c.width()*0.14f, c.top + c.height()*0.08f,
                c.right - c.width()*0.14f, c.top + c.height()*0.42f);
        if (id.equals("ribbon")) return new RectF(c.centerX() - c.width()*0.05f, c.top + c.height()*0.38f,
                c.centerX() + c.width()*0.05f, c.top + c.height()*0.50f);
        return new RectF();
    }

    // ================= РИСОВАНИЕ =================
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
        buyLicenseBtn.set(w * 0.68f, h * 0.86f, w * 0.94f, h * 0.94f);
        sellBuyer1.set(w * 0.15f, h * 0.35f, w * 0.65f, h * 0.45f);
        sellBuyer2.set(w * 0.15f, h * 0.48f, w * 0.65f, h * 0.58f);
        sellBuyer3.set(w * 0.15f, h * 0.61f, w * 0.65f, h * 0.71f);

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
        monitorShader = new LinearGradient(0, h * 0.10f, 0, h * 0.56f,
                Color.rgb(35, 40, 52), Color.rgb(20, 24, 32), Shader.TileMode.CLAMP);

        layoutReady = true;
        computeTargets();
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

    @Override
    protected void onDraw(Canvas canvas) {
        if (!layoutReady) return;
        if (inMenu) { drawMenu(canvas); return; }

        float w = getWidth(), h = getHeight();
        drawBackground(canvas, w, h);
        drawTopButtons(canvas);

        if (stage == ST_DESK) { drawDesk(canvas, w, h); return; }
        if (stage == ST_TENDER) { drawTender(canvas, w, h); return; }
        if (stage == ST_MINI) { drawMini(canvas, w, h); return; }

        drawPanel(canvas, w, h);
        drawConsole(canvas, w, h);

        if (stage == ST_PACK || stage == ST_CLOSED) drawPack(canvas, w, h);
        if (stage == ST_SOLD) drawSold(canvas, w, h);
        if (stage == ST_POWERED) drawPowered(canvas, w, h);
        if (stage == ST_FLASH) drawFlash(canvas, w, h);
        if (stage == ST_DONE) drawDoneButton(canvas, w, h);

        drawDraggable(canvas);
        drawSparks(canvas);
    }

    private void drawBackground(Canvas canvas, float w, float h) {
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

    private void drawTopButtons(Canvas canvas) {
        paint.setColor(soundOn ? Color.rgb(70, 180, 255) : Color.rgb(90, 96, 110));
        canvas.drawRoundRect(soundBtn, 8f, 8f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(getHeight() * 0.045f);
        canvas.drawText(soundOn ? "♪" : "✕", soundBtn.centerX() - 10f, soundBtn.centerY() + 10f, paint);

        paint.setShader(btnBlueShader);
        canvas.drawRoundRect(homeBtn, 8f, 8f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(getHeight() * 0.030f);
        canvas.drawText(stage == ST_DESK ? "К СБОРКЕ" : "ДОМОЙ", homeBtn.left + 6f, homeBtn.centerY() + 8f, paint);
    }

    private void drawPanel(Canvas canvas, float w, float h) {
        paint.setShader(panelShader);
        canvas.drawRect(panelRect, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.045f);
        canvas.drawText("ДЕТАЛИ (" + buildIndex + "/" + order().size() + ")", panelRect.left + 12f, panelRect.top + h * 0.07f, paint);

        // Отрисовка текущей детали в панели
        String curId = currentPartId();
        if (curId != null && !isPlaced(curId)) {
            Part p = getPart(curId);
            float px = panelRect.left + 14f;
            float py = panelRect.top + h * 0.12f;
            drawPartIcon(canvas, p.id, px, py, p.w, p.h);
            paint.setColor(Color.WHITE);
            paint.setTextSize(12f);
            canvas.drawText(p.name, px, py - 6f, paint);
            if (!dragging) {
                activePartId = curId;
                dragDx = curX - px;
                dragDy = curY - py;
            }
        }
    }

    private void drawConsole(Canvas canvas, float w, float h) {
        RectF c = caseRect;
        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float topH = c.height() * 0.47f;

        // Нижняя часть
        if (isPlaced("bottom_case")) {
            RectF low = new RectF(c.left, lowTop, c.right, c.bottom);
            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(low.left + 6f, low.top + 10f, low.right + 6f, low.bottom + 10f), 16f, 16f, shadow);
            paint.setColor(Color.rgb(248, 250, 253));
            canvas.drawRoundRect(low, 16f, 16f, paint);
            paint.setColor(Color.rgb(180, 185, 195));
            canvas.drawRoundRect(low, 16f, 16f, stroke);
        }

        // Верхняя часть
        if (isPlaced("top_case")) {
            RectF top = new RectF(c.left + c.width()*0.04f, c.top, c.right - c.width()*0.04f, c.top + topH);
            shadow.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawRoundRect(new RectF(top.left + 6f, top.top + 8f, top.right + 6f, top.bottom + 8f), 16f, 16f, shadow);
            paint.setColor(Color.rgb(248, 250, 253));
            canvas.drawRoundRect(top, 16f, 16f, paint);
            paint.setColor(Color.rgb(185, 190, 200));
            canvas.drawRoundRect(top, 16f, 16f, stroke);
        }

        if (isPlaced("hinge")) {
            float midY = c.top + c.height() * 0.50f;
            paint.setColor(Color.rgb(200, 204, 214));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.22f, midY - 6f,
                    c.centerX() + c.width()*0.22f, midY + 6f), 6f, 6f, paint);
            paint.setColor(Color.rgb(130, 135, 145));
            canvas.drawRoundRect(new RectF(c.centerX() - c.width()*0.22f, midY - 6f,
                    c.centerX() + c.width()*0.22f, midY + 6f), 6f, 6f, stroke);
        }

        drawPlacedIf(canvas, "board");
        drawPlacedIf(canvas, "battery");
        drawPlacedIf(canvas, "screen_bottom");
        drawPlacedIf(canvas, "speaker_l");
        drawPlacedIf(canvas, "speaker_r");
        drawPlacedIf(canvas, "screen_top");
        drawPlacedIf(canvas, "ribbon");
        drawPlacedIf(canvas, "dpad_panel");
        drawPlacedIf(canvas, "abxy_panel");
        drawPlacedIf(canvas, "dpad_btn");
        drawPlacedIf(canvas, "btn_a");
        drawPlacedIf(canvas, "btn_b");
        drawPlacedIf(canvas, "btn_x");
        drawPlacedIf(canvas, "btn_y");
        drawPlacedIf(canvas, "btn_sel");
        drawPlacedIf(canvas, "btn_start");
        drawPlacedIf(canvas, "btn_l");
        drawPlacedIf(canvas, "btn_r");

        if (isPlaced("board") && !allScrewsDone()) drawScrews(canvas);
        if (isPlaced("board") && isPlaced("battery") && (isPlaced("wire_red") || isPlaced("wire_blue"))) drawWires(canvas);

        if (powered) drawScreensPowered(canvas);
    }

    private void drawPlacedIf(Canvas canvas, String id) {
        if (isPlaced(id)) drawPartIcon(canvas, id, targetFor(id).left, targetFor(id).top,
                targetFor(id).width(), targetFor(id).height());
    }

    private void drawPartIcon(Canvas canvas, String id, float x, float y, float w, float h) {
        RectF r = new RectF(x, y, x + w, y + h);
        shadow.setColor(Color.argb(70, 0, 0, 0));
        canvas.drawRoundRect(new RectF(r.left + 3f, r.top + 5f, r.right + 3f, r.bottom + 5f), 8f, 8f, shadow);

        paint.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                Color.rgb(220, 224, 232), Color.rgb(180, 186, 196), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, 8f, 8f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(120, 126, 140));
        canvas.drawRoundRect(r, 8f, 8f, stroke);

        if (id.startsWith("btn_") && !id.equals("btn_sel") && !id.equals("btn_start") && !id.equals("btn_l") && !id.equals("btn_r")) {
            int[] colors = {Color.rgb(90,170,240), Color.rgb(230,90,90), Color.rgb(90,200,120), Color.rgb(240,200,90)};
            int idx = id.equals("btn_a") ? 0 : id.equals("btn_b") ? 1 : id.equals("btn_x") ? 2 : 3;
            paint.setColor(colors[idx]);
            canvas.drawCircle(r.centerX(), r.centerY(), Math.min(w, h) * 0.35f, paint);
        } else if (id.equals("dpad_btn")) {
            paint.setColor(Color.rgb(60, 64, 72));
            canvas.drawRect(r.left + w*0.35f, r.top + h*0.10f, r.left + w*0.65f, r.top + h*0.90f, paint);
            canvas.drawRect(r.left + w*0.10f, r.top + h*0.35f, r.left + w*0.90f, r.top + h*0.65f, paint);
        } else if (id.equals("board")) {
            paint.setColor(Color.rgb(30, 130, 65));
            canvas.drawRoundRect(r, 4f, 4f, paint);
            paint.setColor(Color.rgb(210, 210, 90));
            canvas.drawRect(r.left + 7f, r.top + 6f, r.left + 21f, r.top + 20f, paint);
        } else if (id.equals("screen_bottom") || id.equals("screen_top")) {
            paint.setColor(Color.rgb(12, 18, 30));
            canvas.drawRoundRect(new RectF(r.left+4, r.top+4, r.right-4, r.bottom-4), 4f, 4f, paint);
        } else if (id.equals("speaker_l") || id.equals("speaker_r")) {
            paint.setColor(Color.rgb(40, 44, 50));
            canvas.drawCircle(r.centerX(), r.centerY(), Math.min(w, h) * 0.3f, paint);
        }
    }

    private boolean allScrewsDone() {
        for (boolean b : screwDone) if (!b) return false;
        return true;
    }

    private void drawScrews(Canvas canvas) {
        for (int i = 0; i < screwPoints.size(); i++) {
            float x = screwPoints.get(i)[0], y = screwPoints.get(i)[1];
            paint.setColor(screwDone[i] ? Color.rgb(50, 52, 60) : Color.rgb(235, 235, 245));
            canvas.drawCircle(x, y, 10f, paint);
        }
    }

    private void drawWires(Canvas canvas) {
        for (int i = 0; i < wireCount; i++) {
            float sx = wireStart.get(i)[0], sy = wireStart.get(i)[1];
            float ex = wireEnd.get(i)[0], ey = wireEnd.get(i)[1];
            paint.setColor(Color.rgb(220, 220, 230));
            canvas.drawCircle(sx, sy, 6f, paint);
            canvas.drawCircle(ex, ey, 6f, paint);
            boolean done = (i == 0 && isPlaced("wire_red")) || (i == 1 && isPlaced("wire_blue"));
            if (done) {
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

    private void drawScreensPowered(Canvas canvas) {
        // Рабочий стол на экранах
        RectF c = caseRect;
        RectF sr = new RectF(c.left + c.width()*0.14f, c.top + c.height()*0.08f,
                c.right - c.width()*0.14f, c.top + c.height()*0.42f);
        paint.setColor(Color.rgb(25, 90, 180));
        canvas.drawRect(sr.left + 4f, sr.top + 4f, sr.right - 4f, sr.top + 20f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(12f);
        canvas.drawText("FlipStation OS", sr.left + 10f, sr.top + 16f, paint);

        float lowTop = c.top + c.height() * 0.52f;
        float lowH = c.bottom - lowTop;
        float scrW = c.width() * 0.50f, scrH = lowH * 0.50f;
        RectF sr2 = new RectF(c.centerX() - scrW/2f, lowTop + lowH*0.20f,
                c.centerX() + scrW/2f, lowTop + lowH*0.20f + scrH);
        paint.setColor(Color.rgb(25, 90, 180));
        canvas.drawRect(sr2.left + 3f, sr2.top + 3f, sr2.right - 3f, sr2.top + 15f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(9f);
        canvas.drawText("Страница " + (homePage + 1) + "/3", sr2.left + 8f, sr2.top + 12f, paint);
        int cols = 4, rows = 2;
        float cw = (sr2.width() - 16f) / cols;
        float ch = (sr2.height() - 30f) / rows;
        for (int i = 0; i < cols * rows; i++) {
            int row = i / cols, col = i % cols;
            float x = sr2.left + 8f + col * cw + cw/2f - 10f;
            float y = sr2.top + 22f + row * ch + ch/2f - 10f;
            paint.setColor(Color.rgb(70, 120, 220));
            canvas.drawRoundRect(new RectF(x, y, x + 20f, y + 20f), 5f, 5f, paint);
        }
    }

    private void drawPack(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(120, 0, 0, 0));
        canvas.drawRoundRect(new RectF(boxRect.left + 8f, boxRect.bottom - 6f, boxRect.right + 12f, boxRect.bottom + 20f), 12f, 12f, paint);
        paint.setShader(new LinearGradient(boxRect.left, boxRect.top, boxRect.right, boxRect.bottom,
                Color.rgb(196, 146, 88), Color.rgb(130, 88, 46), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(boxRect, 12f, 12f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(100, 68, 36));
        canvas.drawRoundRect(boxRect, 12f, 12f, stroke);

        paint.setColor(Color.rgb(108, 74, 40));
        canvas.drawRect(boxRect.left + 8f, boxRect.top + 8f, boxRect.right - 8f, boxRect.bottom - 8f, paint);
        paint.setColor(Color.rgb(244, 246, 250));
        canvas.drawRoundRect(new RectF(boxRect.left+20, boxRect.top+24, boxRect.right-20, boxRect.bottom-70), 10f, 10f, paint);

        if (isPlaced("charger")) drawPartIcon(canvas, "charger", boxRect.left+16, boxRect.bottom-66, 90, 40);
        if (isPlaced("cartridge")) drawPartIcon(canvas, "cartridge", boxRect.centerX()-30, boxRect.top+14, 60, 50);
        if (isPlaced("stylus")) drawPartIcon(canvas, "stylus", boxRect.right-100, boxRect.bottom-40, 90, 10);

        if (stage == ST_CLOSED) {
            float lidH = boxRect.height() * (1f - (1f - boxLidAnim) * 0.85f);
            paint.setShader(new LinearGradient(boxRect.left, boxRect.top, boxRect.right, boxRect.top + lidH,
                    Color.rgb(214, 162, 100), Color.rgb(160, 112, 64), Shader.TileMode.CLAMP));
            canvas.drawRect(boxRect.left, boxRect.top, boxRect.right, boxRect.top + lidH, paint);
            paint.setShader(null);
            paint.setColor(Color.rgb(250, 240, 210));
            paint.setTextSize(24f);
            canvas.drawText("FLIPSTATION", boxRect.centerX() - 70f, boxRect.top + lidH * 0.55f, paint);
        }
    }

    private void drawSold(Canvas canvas, float w, float h) {
        float alpha = Math.min(1f, moneyAnim);
        paint.setColor(Color.argb((int)(255 * alpha), 80, 230, 120));
        paint.setTextSize(h * 0.11f);
        canvas.drawText("+$" + lastSalePrice, w * 0.22f, h * 0.32f, paint);
        paint.setColor(Color.argb((int)(200 * alpha), 255, 255, 255));
        paint.setTextSize(h * 0.04f);
        canvas.drawText("На счету: $" + balance, w * 0.22f, h * 0.38f, paint);
    }

    private void drawPowered(Canvas canvas, float w, float h) {
        if (!powered) return;
        drawPowerButton(canvas);
    }

    private void drawPowerButton(Canvas canvas) {
        RectF r = new RectF(caseRect.centerX()-18, caseRect.bottom-40, caseRect.centerX()+18, caseRect.bottom-10);
        paint.setColor(Color.rgb(200, 205, 215));
        canvas.drawRoundRect(r, 6f, 6f, paint);
        paint.setColor(Color.rgb(90, 94, 106));
        canvas.drawRoundRect(r, 6f, 6f, stroke);
    }

    private void drawFlash(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(210, 0, 0, 0));
        canvas.drawRect(0f, 0f, w, h, paint);
        float left = w * 0.18f, top = h * 0.14f, right = w * 0.64f, bottom = h * 0.82f;
        paint.setColor(Color.rgb(20, 26, 40));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, paint);
        paint.setColor(Color.rgb(80, 140, 220));
        canvas.drawRoundRect(new RectF(left, top, right, bottom), 16f, 16f, stroke);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.045f);
        canvas.drawText("ПРОШИВКА " + flashProgress + "/" + flashNeed, left + 20f, top + h * 0.07f, paint);
        int cols = 4, rows = 3;
        float cw = (right - left - 60f) / cols;
        float ch = (bottom - top - h * 0.20f) / rows;
        float startX = left + 30f, startY = top + h * 0.12f;
        for (int i = 0; i < flashSymbols.size(); i++) {
            int row = i / cols, col = i % cols;
            float x = startX + col * cw, y = startY + row * ch;
            RectF r = new RectF(x + 4f, y + 4f, x + cw - 4f, y + ch - 4f);
            paint.setColor(i == flashTargetIndex ? Color.rgb(90, 160, 240) : Color.rgb(30, 36, 52));
            canvas.drawRoundRect(r, 8f, 8f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(18f);
            canvas.drawText(String.valueOf(flashSymbols.get(i)), r.centerX() - 5f, r.centerY() + 5f, paint);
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

    private void drawDraggable(Canvas canvas) {
        if (!dragging) return;
        String id = currentPartId();
        if (id == null) return;
        Part p = getPart(id);
        drawPartIcon(canvas, id, curX - dragDx, curY - dragDy, p.w, p.h);
        RectF t = targetFor(id);
        paint.setColor(Color.argb((int)(60 + 60 * time), 120, 220, 255));
        canvas.drawRoundRect(t, 8f, 8f, paint);
        paint.setColor(Color.argb(220, 150, 240, 255));
        stroke.setStrokeWidth(2.5f);
        canvas.drawRoundRect(t, 8f, 8f, stroke);
        stroke.setStrokeWidth(3f);
    }

    private void drawSparks(Canvas canvas) {
        for (Spark s : sparks) {
            float a = Math.max(0, s.life / s.maxLife);
            paint.setColor(Color.argb((int)(255 * a), 255, 240, 120));
            canvas.drawCircle(s.x, s.y, 2.5f * a + 0.5f, paint);
        }
    }

    private void drawDesk(Canvas canvas, float w, float h) {
        RectF monitor = new RectF(w * 0.06f, h * 0.14f, w * 0.64f, h * 0.66f);
        shadow.setColor(Color.argb(100, 0, 0, 0));
        canvas.drawRoundRect(new RectF(monitor.left+6, monitor.top+8, monitor.right+6, monitor.bottom+8), 14f, 14f, shadow);
        paint.setShader(monitorShader);
        canvas.drawRoundRect(monitor, 14f, 14f, paint);
        paint.setShader(null);
        paint.setColor(Color.rgb(70, 76, 90));
        canvas.drawRoundRect(monitor, 14f, 14f, stroke);

        RectF screen = new RectF(monitor.left+14, monitor.top+14, monitor.right-14, monitor.bottom-40);
        paint.setColor(Color.rgb(10, 18, 34));
        canvas.drawRoundRect(screen, 8f, 8f, paint);
        paint.setColor(Color.rgb(50, 90, 200));
        canvas.drawRect(screen.left, screen.top, screen.right, screen.top + 26f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.032f);
        canvas.drawText("LicBuy", screen.left + 12f, screen.top + 19f, paint);

        int rows = licenses.size();
        for (int i = 0; i < rows; i++) {
            License l = licenses.get(i);
            float y = screen.top + 34f + i * (screen.height() - 44f) / rows;
            paint.setColor(i == selectedLicense ? Color.rgb(40, 70, 120) : Color.rgb(22, 30, 46));
            canvas.drawRect(screen.left + 6f, y, screen.right - 6f, y + 32f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(h * 0.022f);
            canvas.drawText(l.name, screen.left + 12f, y + 20f, paint);
            paint.setColor(l.bought ? Color.rgb(80, 220, 120) : Color.rgb(255, 220, 100));
            canvas.drawText(l.bought ? "КУПЛЕНО" : "$" + l.price, screen.right - 80f, y + 20f, paint);
        }

        paint.setShader(btnGreenShader);
        canvas.drawRoundRect(buyLicenseBtn, 10f, 10f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.03f);
        canvas.drawText("КУПИТЬ ЛИЦЕНЗИЮ", buyLicenseBtn.left + 6f, buyLicenseBtn.centerY() + 8f, paint);
    }

    private void drawTender(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(210, 10, 14, 22));
        canvas.drawRoundRect(new RectF(w * 0.10f, h * 0.25f, w * 0.68f, h * 0.78f), 14f, 14f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.05f);
        canvas.drawText("ПОКУПАТЕЛИ", w * 0.14f, h * 0.31f, paint);
        for (int i = 0; i < buyers.size(); i++) {
            Buyer b = buyers.get(i);
            RectF r = i == 0 ? sellBuyer1 : (i == 1 ? sellBuyer2 : sellBuyer3);
            paint.setColor(i == 0 ? Color.rgb(50, 110, 60) : Color.rgb(40, 60, 100));
            canvas.drawRoundRect(r, 10f, 10f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(h * 0.035f);
            canvas.drawText(b.name, r.left + 16f, r.centerY() + 4f, paint);
            paint.setColor(Color.rgb(255, 220, 100));
            canvas.drawText("$" + b.offer, r.right - 90f, r.centerY() + 6f, paint);
        }
    }

    private void drawMini(Canvas canvas, float w, float h) {
        paint.setColor(Color.argb(220, 10, 14, 22));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.05f);
        String title = activeMini == MINI_RIBBON ? "ВЫРОВНЯЙ ШЛЕЙФ" :
                activeMini == MINI_SCREEN_TOP ? "ПОДКЛЮЧИ ВЕРХНИЙ ЭКРАН" :
                activeMini == MINI_SCREEN_BOTTOM ? "ПОДКЛЮЧИ НИЖНИЙ ЭКРАН" : "ПРОВЕДИ ПРОВОД";
        canvas.drawText(title, w * 0.1f, h * 0.15f, paint);

        if (activeMini == MINI_RIBBON) {
            float barX = w * 0.15f, barY = h * 0.45f, barW = w * 0.70f, barH = h * 0.08f;
            paint.setColor(Color.rgb(60, 70, 90));
            canvas.drawRoundRect(new RectF(barX, barY, barX + barW, barY + barH), 10f, 10f, paint);
            paint.setColor(Color.rgb(80, 220, 120));
            float targetX = barX + barW * sliderTarget - 20f;
            canvas.drawRoundRect(new RectF(targetX, barY, targetX + 40f, barY + barH), 8f, 8f, paint);
            paint.setColor(Color.WHITE);
            float sx = barX + barW * sliderPos - 8f;
            canvas.drawCircle(sx, barY - 24f, 18f, paint);
            paint.setColor(Color.rgb(70, 140, 230));
            canvas.drawRect(sx, barY - 24f, sx + 8f, barY + barH, paint);
        } else if (activeMini == MINI_SCREEN_TOP || activeMini == MINI_SCREEN_BOTTOM) {
            paint.setColor(Color.rgb(30, 40, 60));
            canvas.drawRoundRect(new RectF(w*0.25f, h*0.25f, w*0.75f, h*0.70f), 12f, 12f, paint);
            paint.setColor(Color.rgb(90, 160, 240));
            canvas.drawRect(w*0.30f, h*0.30f, w*0.70f, h*0.36f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(h * 0.035f);
            canvas.drawText("Тапни по контактам в порядке 1 → 2 → 3", w*0.28f, h*0.42f, paint);
            for (int i = 0; i < 3; i++) {
                float cx = w * 0.35f + i * w * 0.15f;
                float cy = h * 0.55f;
                paint.setColor(i <= miniProgress ? Color.rgb(80, 220, 120) : Color.rgb(60, 70, 90));
                canvas.drawCircle(cx, cy, 24f, paint);
                paint.setColor(Color.WHITE);
                canvas.drawText(String.valueOf(i + 1), cx - 6f, cy + 8f, paint);
            }
        } else if (activeMini == MINI_WIRE) {
            paint.setColor(Color.rgb(220, 220, 230));
            canvas.drawCircle(w*0.20f, h*0.55f, 20f, paint);
            canvas.drawCircle(w*0.80f, h*0.55f, 20f, paint);
            paint.setColor(Color.rgb(235, 60, 60));
            canvas.drawLine(w*0.20f, h*0.55f, curX, curY, stroke);
        }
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
        paint.setShader(playShader);
        canvas.drawRoundRect(playBtn, 14f, 14f, paint);
        paint.setShader(null);
        paint.setColor(Color.WHITE);
        paint.setTextSize(h * 0.07f);
        canvas.drawText("ИГРАТЬ", playBtn.left + h * 0.15f, playBtn.centerY() + h * 0.025f, paint);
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
            stage = (stage == ST_DESK) ? ST_BUILD : ST_DESK;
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
                RectF monitor = new RectF(getWidth() * 0.06f, getHeight() * 0.14f,
                        getWidth() * 0.64f, getHeight() * 0.66f);
                RectF screen = new RectF(monitor.left + 14f, monitor.top + 14f,
                        monitor.right - 14f, monitor.bottom - 40f);
                int rows = licenses.size();
                for (int i = 0; i < rows; i++) {
                    float cy = screen.top + 34f + i * (screen.height() - 44f) / rows;
                    RectF row = new RectF(screen.left + 6f, cy, screen.right - 6f, cy + 32f);
                    if (row.contains(x, y)) { selectedLicense = i; playClick(); invalidate(); return true; }
                }
                if (selectedLicense >= 0 && buyLicenseBtn.contains(x, y)) {
                    License l = licenses.get(selectedLicense);
                    if (!l.bought && balance >= l.price) { balance -= l.price; l.bought = true; playBuy(); }
                    else playError();
                    invalidate(); return true;
                }
            }
            return true;
        }

        if (stage == ST_MINI) {
            if (action == MotionEvent.ACTION_MOVE) {
                if (activeMini == MINI_RIBBON) {
                    sliderPos = Math.max(0f, Math.min(1f, (x - getWidth()*0.15f) / (getWidth()*0.70f)));
                    if (Math.abs(sliderPos - sliderTarget) < 0.08f) {
                        sliderPos = sliderTarget;
                        completeMini();
                    }
                    invalidate();
                } else if (activeMini == MINI_WIRE) {
                    invalidate();
                }
            } else if (action == MotionEvent.ACTION_UP) {
                if (activeMini == MINI_SCREEN_TOP || activeMini == MINI_SCREEN_BOTTOM) {
                    float w = getWidth(), h = getHeight();
                    for (int i = 0; i < 3; i++) {
                        float cx = w * 0.35f + i * w * 0.15f;
                        float cy = h * 0.55f;
                        if (Math.hypot(x - cx, y - cy) < 30f && i == miniProgress) {
                            miniProgress++;
                            playFlash();
                            if (miniProgress >= 3) completeMini();
                            invalidate();
                            return true;
                        }
                    }
                } else if (activeMini == MINI_WIRE) {
                    float ex = getWidth() * 0.80f, ey = getHeight() * 0.55f;
                    if (Math.hypot(x - ex, y - ey) < 40f) {
                        playSpark(); spawnSparks(ex, ey, 14);
                        completeMini();
                    }
                }
            }
            return true;
        }

        if (stage == ST_PACK) {
            if (action == MotionEvent.ACTION_DOWN) {
                // Проверяем, что тащим комплект
                if (isPlaced("charger") && !isPlaced("cartridge")) dragging = true;
                else if (isPlaced("cartridge") && !isPlaced("stylus")) dragging = true;
                else if (!isPlaced("charger")) dragging = true;
            } else if (action == MotionEvent.ACTION_UP) {
                if (dragging) {
                    if (!isPlaced("charger")) { placedIds.add("charger"); playSilk(); }
                    else if (!isPlaced("cartridge")) { placedIds.add("cartridge"); playSilk(); }
                    else if (!isPlaced("stylus")) { placedIds.add("stylus"); playSilk(); }
                    if (isPlaced("charger") && isPlaced("cartridge") && isPlaced("stylus")) {
                        stage = ST_CLOSED;
                        animateLid();
                    }
                    dragging = false;
                    invalidate();
                }
            }
            return true;
        }

        if (stage == ST_CLOSED) {
            if (action == MotionEvent.ACTION_DOWN) { swipeStartY = y; }
            else if (action == MotionEvent.ACTION_UP) {
                if (swipeStartY - y > 40f) {
                    generateBuyers();
                    stage = ST_TENDER;
                    invalidate();
                }
            }
            return true;
        }

        if (stage == ST_TENDER) {
            if (action == MotionEvent.ACTION_UP) {
                int chosen = -1;
                if (sellBuyer1.contains(x, y)) chosen = 0;
                else if (sellBuyer2.contains(x, y)) chosen = 1;
                else if (sellBuyer3.contains(x, y)) chosen = 2;
                if (chosen >= 0 && chosen < buyers.size()) {
                    lastSalePrice = buyers.get(chosen).offer;
                    balance += lastSalePrice;
                    playSell();
                    stage = ST_SOLD;
                    moneyAnim = 0f;
                    animateMoney();
                }
            }
            return true;
        }

        if (stage == ST_SOLD) {
            if (action == MotionEvent.ACTION_UP) {
                stage = ST_DESK;
                placedIds.clear();
                buildIndex = 0;
                invalidate();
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
                    playClick(); stage = ST_PACK; invalidate(); return true;
                }
                swipeStartX = x;
            } else if (action == MotionEvent.ACTION_MOVE) {
                swipeDx = x - swipeStartX;
            } else if (action == MotionEvent.ACTION_UP) {
                if (powered && Math.abs(swipeDx) > 40f) {
                    homePage = (homePage + (swipeDx < 0 ? 1 : 2)) % 3;
                }
                swipeDx = 0; invalidate();
            }
            return true;
        }

        // ===== СБОРКА =====
        if (stage == ST_BUILD) {
            if (action == MotionEvent.ACTION_DOWN) {
                // Проверка на винты/провода/шлейф/экраны
                String cur = currentPartId();
                if (cur == null) return true;

                if (cur.startsWith("screw_")) {
                    int idx = Integer.parseInt(cur.substring(6)) - 1;
                    float sx = screwPoints.get(idx)[0], sy = screwPoints.get(idx)[1];
                    if (Math.hypot(x - sx, y - sy) < 24f) {
                        screwDone[idx] = true;
                        placedIds.add(cur);
                        buildIndex++;
                        playScrewScrape();
                        invalidate();
                    }
                    return true;
                }

                if (cur.equals("wire_red") || cur.equals("wire_blue")) {
                    int idx = cur.equals("wire_red") ? 0 : 1;
                    activeWire = idx;
                    dragging = true;
                    return true;
                }

                if (cur.equals("screen_top") || cur.equals("screen_bottom")) {
                    // Мини-игра на подключение экрана
                    activeMini = cur.equals("screen_top") ? MINI_SCREEN_TOP : MINI_SCREEN_BOTTOM;
                    miniProgress = 0;
                    stage = ST_MINI;
                    invalidate();
                    return true;
                }

                if (cur.equals("ribbon")) {
                    activeMini = MINI_RIBBON;
                    sliderPos = 0.1f;
                    sliderTarget = 0.3f + rnd.nextFloat() * 0.5f;
                    stage = ST_MINI;
                    invalidate();
                    return true;
                }

                // Обычная деталь — тащим
                dragging = true;
                dragDx = curX - (panelRect.left + 14f);
                dragDy = curY - (panelRect.top + getHeight() * 0.12f);
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (dragging && (activeWire >= 0 || activePartId != null)) {
                    invalidate();
                }
            } else if (action == MotionEvent.ACTION_UP) {
                if (dragging && activeWire >= 0) {
                    float ex = wireEnd.get(activeWire)[0], ey = wireEnd.get(activeWire)[1];
                    if (Math.hypot(x - ex, y - ey) < 40f) {
                        placedIds.add(activeWire == 0 ? "wire_red" : "wire_blue");
                        buildIndex++;
                        playSpark();
                        spawnSparks(ex, ey, 14);
                    }
                    activeWire = -1;
                    dragging = false;
                    invalidate();
                    return true;
                }
                if (dragging) {
                    String cur = currentPartId();
                    if (cur != null) {
                        RectF t = targetFor(cur);
                        if (t.contains(x, y)) {
                            placedIds.add(cur);
                            buildIndex++;
                            playSilk();
                        }
                    }
                    dragging = false;
                    invalidate();
                }
            }
            return true;
        }

        if (stage == ST_FLASH) {
            if (action == MotionEvent.ACTION_DOWN) {
                float w = getWidth(), h = getHeight();
                float left = w * 0.18f, top = h * 0.14f, right = w * 0.64f, bottom = h * 0.82f;
                int cols = 4, rows = 3;
                float cw = (right - left - 60f) / cols;
                float ch = (bottom - top - h * 0.20f) / rows;
                float startX = left + 30f, startY = top + h * 0.12f;
                int col = (int)((x - startX) / cw);
                int row = (int)((y - startY) / ch);
                if (col >= 0 && col < cols && row >= 0 && row < rows) {
                    int idx = row * cols + col;
                    if (idx == flashTargetIndex) {
                        flashProgress++;
                        playFlash();
                        spawnSparks(x, y, 5);
                        if (flashProgress >= flashNeed) stage = ST_DONE;
                        else generateFlashGrid();
                        invalidate();
                        return true;
                    }
                }
            }
            return true;
        }

        if (stage == ST_DONE) {
            if (action == MotionEvent.ACTION_UP) {
                RectF btn = new RectF(getWidth() * 0.20f, getHeight() * 0.80f,
                        getWidth() * 0.60f, getHeight() * 0.88f);
                if (btn.contains(x, y)) {
                    playPowerOn();
                    stage = ST_POWERED;
                    powered = true;
                    invalidate();
                }
            }
            return true;
        }
        return true;
    }

    private void completeMini() {
        if (activeMini == MINI_RIBBON) placedIds.add("ribbon");
        else if (activeMini == MINI_SCREEN_TOP) placedIds.add("screen_top");
        else if (activeMini == MINI_SCREEN_BOTTOM) placedIds.add("screen_bottom");
        buildIndex++;
        activeMini = MINI_NONE;
        stage = ST_BUILD;
        playSuccess();
        invalidate();
    }

    private void generateFlashGrid() {
        flashSymbols.clear();
        String chars = "ABCDEF0123456789";
        for (int i = 0; i < 12; i++) flashSymbols.add(chars.charAt(rnd.nextInt(chars.length())));
        flashTargetIndex = rnd.nextInt(flashSymbols.size());
    }

    private void generateBuyers() {
        buyers.clear();
        String[] names = {"Иван", "МегаЛомбард", "retro_king", "DS_master", "Скупка_БУ"};
        int base = 100 + rnd.nextInt(40);
        for (int i = 0; i < 3; i++) {
            Buyer b = new Buyer();
            b.name = names[rnd.nextInt(names.length)] + "_" + (10 + rnd.nextInt(90));
            b.offer = base + rnd.nextInt(30) - 10;
            buyers.add(b);
        }
        Collections.sort(buyers, new Comparator<Buyer>() {
            @Override
            public int compare(Buyer a, Buyer b) {
                return Integer.compare(b.offer, a.offer);
            }
        });
    }

    private void animateLid() {
        boxLidAnim = 0f;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(700);
        a.addUpdateListener(anim -> { boxLidAnim = (float) anim.getAnimatedValue(); invalidate(); });
        a.start();
    }

    private void animateMoney() {
        moneyAnim = 0f;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(900);
        a.addUpdateListener(anim -> { moneyAnim = (float) anim.getAnimatedValue(); invalidate(); });
        a.start();
    }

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

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        musicPlaying = false;
        try { if (musicTrack != null) musicTrack.release(); } catch (Exception ignored) {}
    }
}
