package com.example.samitmasjid

import android.app.*
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MosqueMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val channelId = "mosque_monitor"
    private var silentByApp = false
    private var previousRingerMode = AudioManager.RINGER_MODE_NORMAL
    private var lastNotice = 0L

    private val task = object : Runnable {
        override fun run() {
            checkNearbyMosque()
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(7, notification("مراقبة المساجد تعمل"))
        handler.post(task)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun checkNearbyMosque() {
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) ?: return
            val mosque = nearestMosque(loc.latitude, loc.longitude)
            val near = mosque != null && mosque <= 500.0
            if (near && !silentByApp) {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                previousRingerMode = audio.ringerMode
                audio.ringerMode = AudioManager.RINGER_MODE_SILENT
                silentByApp = true
                alert("تم وضع الهاتف صامتًا")
            } else if (!near && silentByApp) {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.ringerMode = previousRingerMode
                silentByApp = false
                alert("تمت إعادة وضع الصوت السابق")
            }
        } catch (_: SecurityException) { }
        catch (_: Exception) { }
    }

    private fun nearestMosque(lat: Double, lon: Double): Double? {
        val query = "[out:json];(node(around:500,$lat,$lon)[amenity=place_of_worship][religion=muslim];way(around:500,$lat,$lon)[amenity=place_of_worship][religion=muslim];);out center;"
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val conn = URL("https://overpass-api.de/api/interpreter?data=$encoded").openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", "SamitAlMasjid/1.0")
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val elements = JSONObject(body).getJSONArray("elements")
        var best: Double? = null
        for (i in 0 until elements.length()) {
            val e = elements.getJSONObject(i)
            val elat = if (e.has("lat")) e.getDouble("lat") else e.optJSONObject("center")?.optDouble("lat") ?: continue
            val elon = if (e.has("lon")) e.getDouble("lon") else e.optJSONObject("center")?.optDouble("lon") ?: continue
            val result = FloatArray(1)
            Location.distanceBetween(lat, lon, elat, elon, result)
            if (best == null || result[0] < best!!) best = result[0].toDouble()
        }
        return best
    }

    private fun alert(message: String) {
        val now = System.currentTimeMillis()
        if (now - lastNotice < 30_000) return
        lastNotice = now
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(8, notification(message))
        try {
            val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") vibrator.vibrate(180)
        } catch (_: Exception) {}
    }

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder.setContentTitle("صامت المسجد").setContentText(message)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode).setOngoing(message == "مراقبة المساجد تعمل").build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(channelId, "تنبيهات صامت المسجد", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(task)
        if (silentByApp) {
            try { (getSystemService(AUDIO_SERVICE) as AudioManager).ringerMode = previousRingerMode } catch (_: Exception) {}
        }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
```[cite: 1]
