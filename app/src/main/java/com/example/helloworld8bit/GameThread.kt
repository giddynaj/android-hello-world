package com.example.helloworld8bit

import android.graphics.Canvas
import android.view.SurfaceHolder

class GameThread(
    private val holder: SurfaceHolder,
    private val gameView: GameView
) : Thread() {

    @Volatile var running = false

    // 30 fps for authentic 8-bit feel
    private val targetFrameMillis = 1000L / 30

    override fun run() {
        while (running) {
            val frameStart = System.currentTimeMillis()

            gameView.update()

            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    synchronized(holder) {
                        gameView.draw(canvas)
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }

            val elapsed = System.currentTimeMillis() - frameStart
            val sleepTime = targetFrameMillis - elapsed
            if (sleepTime > 0) {
                try {
                    sleep(sleepTime)
                } catch (_: InterruptedException) {}
            }
        }
    }
}
