package com.ilyasavelev12122spec.lastwagon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameRenderer implements GLSurfaceView.Renderer {
    private final float[] proj = new float[16];
    private final float[] view = new float[16];
    private final float[] mvp = new float[16];

    private int program;
    private int uMvp;
    private FloatBuffer cubeVerts;
    private FloatBuffer cubeColors;

    // Состояние
    private float balance = 0f;
    private float time = 0f;
    private float speed = 0f;
    private float progress = 0f;
    private float turnProgress = 0f;
    private boolean turnStarted = false;
    private boolean gameOver = false;
    private int grabs = 0;

    private long lastTime = 0;
    private float touchX = 0f;
    private boolean touching = false;
    private float windTimer = 0f;

    // Лес
    private static class Tree {
        float x, z, scale;
    }
    private final ArrayList<Tree> trees = new ArrayList<>();
    private final Random rnd = new Random();

    // Кнопки (в экранных координатах, 0..1)
    private static class GrabBtn {
        float x, y, life, maxLife;
        boolean alive;
    }
    private final ArrayList<GrabBtn> buttons = new ArrayList<>();
    private float spawnTimer = 0f;

    // Контекст для HUD
    private Context context;
    private int hudTex = 0;

    public GameRenderer(Context ctx) {
        this.context = ctx;
    }

    public void onTouch(float x, float y, boolean down) {
        touchX = x;
        touching = down;

        // Проверка нажатия кнопок (в экранных координатах)
        if (down) {
            for (GrabBtn b : buttons) {
                if (b.alive) {
                    float dx = Math.abs(x / 1080f - b.x);
                    float dy = Math.abs(y / 1920f - b.y);
                    if (dx < 0.12f && dy < 0.06f) {
                        b.alive = false;
                        grabs++;
                        balance *= 0.7f;
                        return;
                    }
                }
            }
        }
    }

    public void resume() {}
    public void pause() {}

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.04f, 0.06f, 0.12f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);

        initCube();
        initProgram();
        initTrees();

        // HUD текстура
        hudTex = createHudTexture();
    }

    private void initProgram() {
        String vs =
            "uniform mat4 uMvp;" +
            "attribute vec3 aPos;" +
            "attribute vec3 aCol;" +
            "varying vec3 vCol;" +
            "void main() {" +
            "  gl_Position = uMvp * vec4(aPos, 1.0);" +
            "  vCol = aCol;" +
            "}";
        String fs =
            "precision mediump float;" +
            "varying vec3 vCol;" +
            "void main() {" +
            "  gl_FragColor = vec4(vCol, 1.0);" +
            "}";

        int vsh = compile(GLES20.GL_VERTEX_SHADER, vs);
        int fsh = compile(GLES20.GL_FRAGMENT_SHADER, fs);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vsh);
        GLES20.glAttachShader(program, fsh);
        GLES20.glLinkProgram(program);
        uMvp = GLES20.glGetUniformLocation(program, "uMvp");
    }

    private int compile(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    private void initCube() {
        float[] v = {
            // Куб (36 вершин, 2 треугольника на грань) — упрощённо: 2 куба (вагон, борт)
            -1,-1, 1,  1,-1, 1,  1, 1, 1,  -1,-1, 1,  1, 1, 1, -1, 1, 1,
            -1,-1,-1,  1, 1,-1,  1,-1,-1,  -1,-1,-1, -1, 1,-1,  1, 1,-1,
            -1, 1, 1,  -1, 1,-1, -1,-1,-1,  -1, 1, 1, -1,-1,-1, -1,-1, 1,
             1, 1, 1,   1,-1,-1,  1, 1,-1,   1, 1, 1,  1,-1, 1,  1,-1,-1,
            -1, 1, 1,   1, 1, 1,  1, 1,-1,  -1, 1, 1,  1, 1,-1, -1, 1,-1,
            -1,-1, 1,  -1,-1,-1,  1,-1,-1,  -1,-1, 1,  1,-1,-1,  1,-1, 1
        };
        float[] c = new float[v.length];
        for (int i = 0; i < v.length; i += 3) {
            c[i] = 0.3f; c[i+1] = 0.7f; c[i+2] = 0.4f;
        }
        cubeVerts = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cubeVerts.put(v).position(0);
        cubeColors = ByteBuffer.allocateDirect(c.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cubeColors.put(c).position(0);
    }

    private void initTrees() {
        for (int z = -65; z < 12; z += 5) {
            for (int side = -1; side <= 1; side += 2) {
                if (rnd.nextFloat() > 0.15f) {
                    Tree t = new Tree();
                    t.x = side * (4.5f + rnd.nextFloat() * 9f);
                    t.z = z + rnd.nextFloat() * 2f;
                    t.scale = 0.8f + rnd.nextFloat() * 0.8f;
                    trees.add(t);
                }
            }
        }
    }

    private int createHudTexture() {
        Bitmap bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.TRANSPARENT);
        Paint p = new Paint();
        p.setColor(Color.WHITE);
        p.setTextSize(40);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("Скорость: " + (int)speed + " км/ч", 20, 50, p);
        c.drawText("Успел: " + grabs, 20, 110, p);

        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
        bmp.recycle();
        return tex[0];
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float ratio = (float) width / height;
        Matrix.perspectiveM(proj, 0, 60f, ratio, 0.1f, 100f);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.currentTimeMillis();
        float delta = (now - lastTime) / 1000f;
        lastTime = now;
        if (delta > 0.1f) delta = 0.1f;

        if (!gameOver) {
            time += delta;
            progress = Math.min(time / 20f, 1f);
            speed = Math.min(20f + time * 5.5f, 120f);

            // Управление
            float input = 0f;
            if (touching) {
                input = (touchX / 1080f - 0.5f) * 2f;
            }
            float control = 1f - progress * 0.88f;
            float wind = ((float)Math.random() * 2f - 1f) * progress * 0.9f;
            balance += (input * control * 2.5f + wind) * delta;
            balance = Math.max(-1f, Math.min(1f, balance));

            // Поворот
            if (time > 17f && !turnStarted) turnStarted = true;
            if (turnStarted) turnProgress += delta * 0.85f;

            // Кнопки
            spawnTimer -= delta;
            float interval = Math.max(0.28f, 2.5f - progress * 2.2f);
            if (spawnTimer <= 0f) {
                spawnTimer = interval;
                GrabBtn b = new GrabBtn();
                b.x = 0.15f + rnd.nextFloat() * 0.7f;
                b.y = 0.2f + rnd.nextFloat() * 0.6f;
                b.maxLife = Math.max(0.08f, 1.2f - progress * 1.1f);
                b.life = b.maxLife;
                b.alive = true;
                buttons.add(b);
            }
            for (int i = buttons.size() - 1; i >= 0; i--) {
                GrabBtn b = buttons.get(i);
                b.life -= delta;
                if (b.life <= 0f) {
                    if (b.alive) {
                        balance += (rnd.nextBoolean() ? 1f : -1f) * 0.25f;
                    }
                    buttons.remove(i);
                }
            }

            // Проигрыш
            if (Math.abs(balance) >= 0.99f || turnProgress > 0.75f || time > 23f) {
                gameOver = true;
            }
        }

        // Камера
        Matrix.setLookAtM(view, 0,
            balance * 0.9f, 1.35f, 2f,
            0f, 0.5f, 0f,
            0f, 1f, 0f);
        Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        // Рисуем вагон (куб)
        drawCube(0f, 0f, 0f, 2.4f, 0.2f, 16f, 0.3f, 0.42f, 0.31f);
        // Лес
        for (Tree t : trees) {
            drawCube(t.x, 1.5f, t.z, 0.8f * t.scale, 3f * t.scale, 0.8f * t.scale, 0.12f, 0.3f, 0.15f);
        }
    }

    private void drawCube(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b) {
        float[] model = new float[16];
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, sx, sy, sz);
        float[] m = new float[16];
        Matrix.multiplyMM(m, 0, mvp, 0, model, 0);

        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, m, 0);

        int aPos = GLES20.glGetAttribLocation(program, "aPos");
        int aCol = GLES20.glGetAttribLocation(program, "aCol");
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aCol);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, cubeVerts);
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, 0, cubeColors);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }
}
