package com.emil.whalemaidoverlay

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.io.File
import kotlin.math.abs

class PetOverlayService : Service() {

    companion object {
        var isRunning = false
        private const val CHANNEL_ID = "whalemaid_overlay_channel"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var rootView: FrameLayout
    private lateinit var petImage: ImageView
    private lateinit var bubbleText: TextView
    private lateinit var params: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private val phrases = listOf(
        "Я рядом в DeepSeek~ 💙",
        "Хе-хе, погладь меня! 🐳",
        "Не прокрастинируй, работаем! ✨",
        "Китёнок следит за кодом~",
        "Мур-р~ 💙"
    )

    private val hideBubbleRunnable = Runnable {
        bubbleText.visibility = View.GONE
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        startForeground(101, buildNotification())

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        setupOverlayView()
    }

    private fun setupOverlayView() {
        val density = resources.displayMetrics.density
        val petSizePx = (130 * density).toInt()

        rootView = FrameLayout(this)

        petImage = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(petSizePx, petSizePx).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(loadAndCutoutSkin())
        }

        bubbleText = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                bottomMargin = (4 * density).toInt()
            }
            setBackgroundColor(Color.parseColor("#EE0F172A"))
            setTextColor(Color.WHITE)
            textSize = 11f
            setPadding((10 * density).toInt(), (5 * density).toInt(), (10 * density).toInt(), (5 * density).toInt())
            visibility = View.GONE
        }

        val container = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                petSizePx + (36 * density).toInt()
            )
            addView(bubbleText)
            addView(petImage)
        }
        rootView.addView(container)

        // Плавная анимация дыхания/покачивания
        ObjectAnimator.ofFloat(petImage, "translationY", 0f, -6 * density).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (20 * density).toInt()
            y = (220 * density).toInt()
        }

        // Перетаскивание пальцем + тап для реплики и прыжка
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        rootView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        isDragging = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(rootView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        onPetTapped(density)
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(rootView, params)
        say("Я здесь! Открывай DeepSeek 💙")
    }

    private fun onPetTapped(density: Float) {
        petImage.animate()
            .translationY(-22 * density)
            .setDuration(140)
            .withEndAction {
                petImage.animate().translationY(0f).setDuration(160).start()
            }.start()
        say(phrases.random())
    }

    private fun say(text: String) {
        bubbleText.text = text
        bubbleText.visibility = View.VISIBLE
        handler.removeCallbacks(hideBubbleRunnable)
        handler.postDelayed(hideBubbleRunnable, 2400)
    }

    // Автоматически вырезает белый фон у загруженного чиби-спрайта
    private fun loadAndCutoutSkin(): Bitmap {
        val customFile = File(filesDir, "custom_pet.png")
        val raw = if (customFile.exists()) {
            BitmapFactory.decodeFile(customFile.absolutePath)
        } else {
            // Запасной синий круг с китёнком если скин ещё не выбран
            Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.parseColor("#38BDF8"))
            }
        } ?: return Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

        val scaled = Bitmap.createScaledBitmap(raw, 420, 420, true)
        val out = scaled.copy(Bitmap.Config.ARGB_8888, true)
        val width = out.width
        val height = out.height
        val pixels = IntArray(width * height)
        out.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            if (r > 240 && g > 240 && b > 240) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WhaleMaid Overlay Pet",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WhaleMaid Pet активен")
            .setContentText("Персонаж отображается поверх приложений")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        if (::rootView.isInitialized) {
            windowManager.removeView(rootView)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
