package a

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.concurrent.thread
import kotlin.math.abs

class LogService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var rootView: LinearLayout
    private lateinit var logPanel: LinearLayout
    private lateinit var logText: TextView
    private lateinit var scroll: ScrollView
    private lateinit var bubbleBtn: TextView

    @Volatile private var running = false
    private var proc: Process? = null
    private var isExpanded = false

    override fun onCreate() {
        super.onCreate()
        startNotif()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 250
        }

        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Плавающий круглый значок
        val circleBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E61E1E1E"))
            setStroke(4, Color.parseColor("#00FF66"))
        }

        bubbleBtn = TextView(this).apply {
            text = "LOG"
            setTextColor(Color.parseColor("#00FF66"))
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = circleBg
            layoutParams = LinearLayout.LayoutParams(130, 130)
        }

        // Перетаскивание значка и открытие/скрытие логов по нажатию
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f

        bubbleBtn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    wm.updateViewLayout(rootView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(event.rawX - touchX) < 15 && abs(event.rawY - touchY) < 15) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        // Выпадающее окно с логами
        logPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(225, 15, 15, 15))
            setPadding(16, 16, 16, 16)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(820, 620)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val btnClear = Button(this).apply {
            text = "Очистить"
            textSize = 11f
            setOnClickListener { logText.text = "" }
        }

        val btnHide = Button(this).apply {
            text = "Свернуть"
            textSize = 11f
            setOnClickListener { togglePanel() }
        }

        topBar.addView(btnClear)
        topBar.addView(btnHide)

        scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -1)
        }

        logText = TextView(this).apply {
            setTextColor(Color.parseColor("#00FF66"))
            textSize = 10f
            typeface = Typeface.MONOSPACE
            text = "Ожидание логов...\n"
        }

        scroll.addView(logText)
        logPanel.addView(topBar)
        logPanel.addView(scroll)

        rootView.addView(bubbleBtn)
        rootView.addView(logPanel)

        wm.addView(rootView, params)
        startLogcat()
    }

    private fun togglePanel() {
        isExpanded = !isExpanded
        logPanel.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    private fun startLogcat() {
        running = true
        val useShizuku = try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }

        thread {
            try {
                proc = if (useShizuku) {
                    Shizuku.newProcess(arrayOf("logcat", "-v", "time"), null, null)
                } else {
                    Runtime.getRuntime().exec("logcat -v time")
                }
                val r = BufferedReader(InputStreamReader(proc!!.inputStream))
                while (running) {
                    val line = r.readLine() ?: break
                    logText.post {
                        if (logText.text.length > 12000) {
                            logText.text = logText.text.takeLast(6000)
                        }
                        logText.append("$line\n")
                        if (isExpanded) {
                            scroll.fullScroll(ScrollView.FOCUS_DOWN)
                        }
                    }
                }
            } catch (e: Exception) {
                logText.post { logText.append("Ошибка: ${e.message}\n") }
            }
        }
    }

    private fun startNotif() {
        val id = "screen_log_oneui"
        val ch = NotificationChannel(id, "ScreenLog Overlay", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        val n = Notification.Builder(this, id)
            .setContentTitle("ScreenLog активен")
            .setContentText("Нажмите на значок LOG на экране")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(1, n)
    }

    override fun onDestroy() {
        running = false
        proc?.destroy()
        if (::rootView.isInitialized) wm.removeView(rootView)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
