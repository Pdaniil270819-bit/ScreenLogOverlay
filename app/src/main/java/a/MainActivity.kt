package a

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private lateinit var infoText: TextView

    private val permListener = Shizuku.OnRequestPermissionResultListener { code, res ->
        if (code == 100 && res == PackageManager.PERMISSION_GRANTED) {
            updateStatus("Shizuku: Разрешено (системные логи)")
        } else {
            updateStatus("Shizuku: Отклонено")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permListener)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "ScreenLog для One UI"
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 24)
        }

        infoText = TextView(this).apply {
            text = "Нажмите «Включить значок»"
            textSize = 14f
            setTextColor(Color.parseColor("#00FF66"))
            setPadding(0, 0, 0, 32)
        }

        val btnShizuku = Button(this).apply {
            text = "1. Запросить доступ Shizuku"
            setOnClickListener {
                if (Shizuku.pingBinder()) {
                    if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                        updateStatus("Shizuku уже активен")
                    } else {
                        Shizuku.requestPermission(100)
                    }
                } else {
                    updateStatus("Shizuku не запущен")
                }
            }
        }

        val btnStart = Button(this).apply {
            text = "2. Включить значок на экране"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                    updateStatus("Разрешите «Поверх других окон» и нажмите снова")
                } else {
                    startForegroundService(Intent(this@MainActivity, LogService::class.java))
                    updateStatus("Значок запущен поверх экрана")
                }
            }
        }

        val btnStop = Button(this).apply {
            text = "3. Отключить значок и логи"
            setOnClickListener {
                stopService(Intent(this@MainActivity, LogService::class.java))
                updateStatus("Остановлено")
            }
        }

        root.addView(title)
        root.addView(infoText)
        root.addView(btnShizuku)
        root.addView(btnStart)
        root.addView(btnStop)
        setContentView(root)
    }

    private fun updateStatus(msg: String) {
        infoText.text = msg
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }
}
