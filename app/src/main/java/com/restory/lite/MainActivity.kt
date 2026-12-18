package com.restory.lite

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GameView(this))
    }
}

class GameView(ctx: Context) : View(ctx) {
    private val paint = Paint()
    private var cursor = 0
    private val parts = listOf("Корпус", "Экран", "Плата", "Аккумулятор", "D-pad", "Кнопки")

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.rgb(25, 27, 34))

        paint.color = Color.rgb(64, 51, 38)
        canvas.drawRect(0f, 380f, 960f, 540f, paint)

        paint.color = Color.WHITE
        paint.textSize = 32f
        canvas.drawText("Детали:", 700f, 40f, paint)
        for (i in cursor until parts.size) {
            val y = 60f + i * 60f
            paint.color = Color.rgb(45, 48, 58)
            canvas.drawRect(700f, y, 900f, y + 45f, paint)
            paint.color = Color.WHITE
            paint.textSize = 28f
            canvas.drawText(parts[i], 710f, y + 32f, paint)
        }

        if (cursor > 0) {
            paint.color = Color.rgb(70, 74, 86)
            canvas.drawRoundRect(300f, 140f, 660f, 440f, 12f, 12f, paint)
            paint.color = Color.rgb(35, 38, 45)
            canvas.drawRoundRect(310f, 150f, 650f, 430f, 8f, 8f, paint)
        }
        if (cursor > 1) {
            paint.color = Color.rgb(15, 20, 30)
            canvas.drawRect(360f, 190f, 600f, 350f, paint)
        }
        if (cursor > 2) {
            paint.color = Color.rgb(20, 90, 40)
            canvas.drawRect(320f, 170f, 640f, 370f, paint)
        }
        if (cursor > 3) {
            paint.color = Color.rgb(40, 40, 120)
            canvas.drawRect(330f, 390f, 480f, 420f, paint)
        }
        if (cursor > 4) {
            paint.color = Color.rgb(30, 30, 35)
            canvas.drawCircle(190f, 300f, 30f, paint)
        }
        if (cursor > 5) {
            paint.color = Color.rgb(30, 30, 35)
            canvas.drawCircle(770f, 300f, 30f, paint)
        }

        paint.color = Color.WHITE
        paint.textSize = 32f
        canvas.drawText("Собрано: $cursor/${parts.size}", 20f, 40f, paint)
        if (cursor >= parts.size) {
            canvas.drawText("PortableStation собрана!", 20f, 80f, paint)
        } else {
            canvas.drawText("Тапай по деталям справа", 20f, 80f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN && cursor < parts.size) {
            val x = event.x
            val y = event.y
            val iy = 60f + cursor * 60f
            if (x in 700f..900f && y in iy..(iy + 45f)) {
                cursor++
                invalidate()
            }
        }
        return true
    }
}
