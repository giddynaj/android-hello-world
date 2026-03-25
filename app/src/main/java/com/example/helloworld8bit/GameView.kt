package com.example.helloworld8bit

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private var thread: GameThread? = null

    // -------------------------------------------------------------------------
    // Virtual 8-bit canvas: everything is drawn at 320x180 and scaled up.
    // With isFilterBitmap = false, each virtual pixel becomes a crispy block.
    // -------------------------------------------------------------------------
    private val vw = 320
    private val vh = 180
    private val virtualBitmap = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
    private val vCanvas = Canvas(virtualBitmap)
    private val pixelPaint = Paint().apply { isFilterBitmap = false }
    private val paint = Paint().apply { isAntiAlias = false }

    // -------------------------------------------------------------------------
    // 8-bit color palette
    // -------------------------------------------------------------------------
    private val C_SKY    = Color.rgb(  0,   0,  48)
    private val C_GROUND = Color.rgb( 34,  85,  34)
    private val C_GRASS  = Color.rgb( 68, 170,  68)
    private val C_YELLOW = Color.rgb(255, 255,   0)
    private val C_WHITE  = Color.rgb(255, 255, 255)
    private val C_LTBLUE = Color.rgb(100, 200, 255)
    private val C_MOON   = Color.rgb(255, 255, 200)
    private val C_CLOUD  = Color.rgb(180, 180, 220)

    // -------------------------------------------------------------------------
    // Stars
    // -------------------------------------------------------------------------
    private val numStars = 40
    private val starX = FloatArray(numStars) { (Math.random() * vw).toFloat() }
    private val starY = FloatArray(numStars) { (Math.random() * (vh * 0.65)).toFloat() }

    // -------------------------------------------------------------------------
    // Ground & world
    // -------------------------------------------------------------------------
    private val groundY = vh - 28f

    private val cloudX = floatArrayOf(20f, 130f, 240f)
    private val cloudY = floatArrayOf(35f,  48f,  28f)

    // -------------------------------------------------------------------------
    // Character pixel sprites — 8 wide x 16 tall
    // 0=transparent, 1=blue body, 2=skin, 3=dark blue, 4=white highlight
    // -------------------------------------------------------------------------
    private val sprites = arrayOf(
        // Frame 0: feet planted
        arrayOf(
            intArrayOf(0,0,1,1,1,1,0,0),
            intArrayOf(0,1,1,1,1,1,1,0),
            intArrayOf(0,1,3,3,3,3,1,0),
            intArrayOf(0,2,2,2,2,2,2,0),
            intArrayOf(0,2,3,2,2,3,2,0),
            intArrayOf(0,2,2,2,3,2,2,0),
            intArrayOf(0,2,3,2,2,3,2,0),
            intArrayOf(1,1,1,1,1,1,1,1),
            intArrayOf(1,4,1,1,1,1,4,1),
            intArrayOf(1,1,1,1,1,1,1,1),
            intArrayOf(0,1,1,0,0,1,1,0),
            intArrayOf(0,1,1,0,0,1,1,0),
            intArrayOf(0,3,1,0,0,1,3,0),
            intArrayOf(0,3,3,0,0,3,3,0),
            intArrayOf(0,3,0,0,0,0,3,0),
            intArrayOf(0,0,0,0,0,0,0,0),
        ),
        // Frame 1: mid-stride
        arrayOf(
            intArrayOf(0,0,1,1,1,1,0,0),
            intArrayOf(0,1,1,1,1,1,1,0),
            intArrayOf(0,1,3,3,3,3,1,0),
            intArrayOf(0,2,2,2,2,2,2,0),
            intArrayOf(0,2,3,2,2,3,2,0),
            intArrayOf(0,2,2,2,3,2,2,0),
            intArrayOf(0,2,3,2,2,3,2,0),
            intArrayOf(1,1,1,1,1,1,1,1),
            intArrayOf(1,4,1,1,1,1,4,1),
            intArrayOf(1,1,1,1,1,1,1,1),
            intArrayOf(0,1,1,0,0,1,1,0),
            intArrayOf(0,0,1,0,0,1,0,0),
            intArrayOf(0,0,3,0,0,3,0,0),
            intArrayOf(0,3,3,0,0,0,3,0),
            intArrayOf(0,3,0,0,0,0,0,3),
            intArrayOf(0,0,0,0,0,0,0,0),
        ),
    )

    private val spriteColors = mapOf(
        1 to Color.rgb( 50, 120, 220),
        2 to Color.rgb(255, 200, 150),
        3 to Color.rgb( 20,  50, 100),
        4 to Color.rgb(200, 230, 255),
    )

    // -------------------------------------------------------------------------
    // Game state
    // -------------------------------------------------------------------------
    private var charX = vw / 2f - 4
    private var charY = groundY - 16
    private var velX = 1.2f
    private var velY = 0f
    private val gravity = 0.4f
    private var onGround = true
    private var facing = 1  // 1 = right, -1 = left

    private var animFrame = 0
    private var animTimer = 0
    private val animSpeed = 6  // ticks between frame flips

    private var score = 0
    private var flashTimer = 0
    private var tick = 0

    private var paused = false

    // -------------------------------------------------------------------------
    init {
        holder.addCallback(this)
        isFocusable = true
    }

    // -------------------------------------------------------------------------
    // Game loop callbacks
    // -------------------------------------------------------------------------

    fun update() {
        if (paused) return
        tick++

        // Physics
        velY += gravity
        charY += velY
        charX += velX

        // Wall bounce
        if (charX + 8 >= vw) {
            charX = vw - 8f
            velX = -abs(velX)
            facing = -1
        } else if (charX < 0) {
            charX = 0f
            velX = abs(velX)
            facing = 1
        }

        // Ground collision
        if (charY + 16 >= groundY) {
            charY = groundY - 16
            velY = 0f
            onGround = true
        } else {
            onGround = false
        }

        // Walk animation (only when on ground)
        if (onGround) {
            animTimer++
            if (animTimer >= animSpeed) {
                animTimer = 0
                animFrame = (animFrame + 1) % 2
            }
        } else {
            animFrame = 0  // freeze at frame 0 in air
        }

        // Clouds drift left
        for (i in cloudX.indices) {
            cloudX[i] -= 0.3f
            if (cloudX[i] < -30f) cloudX[i] = vw + 20f
        }

        if (flashTimer > 0) flashTimer--
    }

    fun draw(canvas: Canvas) {
        drawVirtual()
        // Scale the 320x180 bitmap to fill the real screen — no filtering = pixel-perfect
        val dst = Rect(0, 0, canvas.width, canvas.height)
        canvas.drawBitmap(virtualBitmap, null, dst, pixelPaint)
    }

    // -------------------------------------------------------------------------
    // All rendering at virtual resolution
    // -------------------------------------------------------------------------

    private fun drawVirtual() {
        val c = vCanvas

        // Sky
        c.drawColor(C_SKY)

        // Stars (twinkle via tick)
        paint.color = C_WHITE
        for (i in 0 until numStars) {
            if ((tick + i * 13) % 20 < 15) {
                c.drawPoint(starX[i], starY[i], paint)
            }
        }

        // Moon (crescent via overlap)
        paint.color = C_MOON
        c.drawRect(284f, 8f, 296f, 20f, paint)
        paint.color = C_SKY
        c.drawRect(288f, 8f, 300f, 18f, paint)

        // Clouds
        for (i in cloudX.indices) {
            drawCloud(c, cloudX[i].toInt(), cloudY[i].toInt())
        }

        // Ground
        paint.color = C_GRASS
        c.drawRect(0f, groundY, vw.toFloat(), groundY + 2f, paint)
        paint.color = C_GROUND
        c.drawRect(0f, groundY + 2f, vw.toFloat(), vh.toFloat(), paint)

        // Grass tufts
        paint.color = C_GRASS
        var gx = 0f
        while (gx < vw) {
            c.drawRect(gx, groundY - 1f, gx + 2f, groundY, paint)
            gx += 6f
        }

        // "HELLO WORLD!" title — flashes white on score
        val titleColor = if (flashTimer > 0 && flashTimer % 4 < 2) C_WHITE else C_YELLOW
        paint.color = titleColor
        paint.typeface = Typeface.MONOSPACE
        paint.textSize = 14f
        paint.textAlign = Paint.Align.CENTER
        paint.style = Paint.Style.FILL
        c.drawText("* HELLO WORLD! *", vw / 2f, 18f, paint)

        // HUD: score (top-left)
        paint.color = C_WHITE
        paint.textSize = 7f
        paint.textAlign = Paint.Align.LEFT
        c.drawText("SCORE:${score.toString().padStart(5, '0')}", 3f, 10f, paint)

        // HUD: instruction (top-right, blinking)
        if ((tick / 15) % 2 == 0) {
            paint.color = C_LTBLUE
            paint.textAlign = Paint.Align.RIGHT
            c.drawText("TAP=JUMP", vw - 3f, 10f, paint)
        }

        // Character sprite
        drawSprite(c, charX.toInt(), charY.toInt(), sprites[animFrame], facing < 0)

        // Score popup bubble
        if (flashTimer > 0) {
            paint.color = C_YELLOW
            paint.textSize = 7f
            paint.textAlign = Paint.Align.CENTER
            c.drawText("+1!", charX + 4, charY - 4, paint)
        }

        // Scanlines (CRT feel)
        paint.color = Color.argb(28, 0, 0, 0)
        var sy = 0f
        while (sy < vh) {
            c.drawRect(0f, sy, vw.toFloat(), sy + 1f, paint)
            sy += 2f
        }

        // Side vignette
        paint.color = Color.argb(60, 0, 0, 0)
        c.drawRect(0f, 0f, 6f, vh.toFloat(), paint)
        c.drawRect(vw - 6f, 0f, vw.toFloat(), vh.toFloat(), paint)
    }

    private fun drawCloud(c: Canvas, x: Int, y: Int) {
        paint.color = C_CLOUD
        c.drawRect(x + 4f, y.toFloat(),      x + 18f, y + 4f,  paint)
        c.drawRect(x.toFloat(), y + 4f,       x + 22f, y + 8f,  paint)
        c.drawRect(x + 2f, y + 8f,            x + 20f, y + 10f, paint)
    }

    private fun drawSprite(
        c: Canvas,
        x: Int,
        y: Int,
        sprite: Array<IntArray>,
        flipH: Boolean
    ) {
        for (row in sprite.indices) {
            for (col in sprite[row].indices) {
                val key = sprite[row][col]
                if (key == 0) continue
                paint.color = spriteColors[key] ?: continue
                val dc = if (flipH) 7 - col else col
                c.drawRect(
                    (x + dc).toFloat(),
                    (y + row).toFloat(),
                    (x + dc + 1).toFloat(),
                    (y + row + 1).toFloat(),
                    paint
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Input
    // -------------------------------------------------------------------------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            if (onGround) velY = -7f
            score++
            flashTimer = 25
        }
        return true
    }

    // -------------------------------------------------------------------------
    // Surface lifecycle
    // -------------------------------------------------------------------------

    override fun surfaceCreated(holder: SurfaceHolder) {
        startThread()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopThread()
    }

    fun pauseGame() {
        paused = true
        stopThread()
    }

    fun resumeGame() {
        paused = false
        if (holder.surface.isValid) startThread()
    }

    private fun startThread() {
        if (thread?.running == true) return
        thread = GameThread(holder, this).also {
            it.running = true
            it.start()
        }
    }

    private fun stopThread() {
        val t = thread ?: return
        t.running = false
        try { t.join(500) } catch (_: InterruptedException) {}
        thread = null
    }
}
