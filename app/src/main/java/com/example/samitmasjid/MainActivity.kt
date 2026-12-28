package com.example.samitmasjid

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 40)
        }
        layout.addView(TextView(this).apply {
            text = "صامت المسجد\n\nيصمت الهاتف عند الاقتراب من مسجد ضمن 500 متر، ويعيد وضع الصوت السابق عند المغادرة."
            textSize = 22f
        })
        statusText = TextView(this).apply {
            text = "الحالة: غير معروف"
            textSize = 18f
            setPadding(0, 24, 0, 24)
        }
        layout.addView(statusText)
        layout.addView(Button(this).apply {
            text = "منح صلاحية عدم الإزعاج"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        })
        layout.addView(Button(this).apply {
            text = "تشغيل التطبيق"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 23 &&
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 10)
                } else {
                    startMonitor()
                }
            }
        })
        layout.addView(Button(this).apply {
            text = "إيقاف التطبيق"
            setOnClickListener {
                stopService(Intent(this@MainActivity, MosqueMonitorService::class.java))
                statusText.text = "الحالة: التطبيق متوقف"
            }
        })
        setContentView(layout)
    }

    private fun startMonitor() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            statusText.text = "الحالة: بانتظار صلاحية عدم الإزعاج"
            return
        }
        val intent = Intent(this, MosqueMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        statusText.text = "الحالة: التطبيق يعمل"
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startMonitor()
        } else if (requestCode == 10) {
            statusText.text = "الحالة: صلاحية الموقع مرفوضة"
        }
    }

    override fun onResume() {
        super.onResume()
    }
}
