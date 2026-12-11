package com.rondaai

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Process
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var isStopping = false
    private var lastSavedAt = 0L
    @Volatile private var saveFramesEnabled = false
    private var lastUsageQueryTime = 0L
    private var currentForegroundPackage: String? = null
    @Volatile private var manuallyPaused = false
    private var floatingOverlay: FloatingOverlayController? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCapture()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_SAVING -> {
                saveFramesEnabled = false
                writeCaptureStatus("تم إيقاف حفظ الإطارات مؤقتاً أثناء عرض RONDA AI")
                return START_STICKY
            }
            ACTION_RESUME_SAVING -> {
                manuallyPaused = false
                lastSavedAt = 0L
                writeCaptureStatus("استؤنف حفظ إطارات اللعبة")
                return START_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                manuallyPaused = !manuallyPaused
                if (!manuallyPaused) lastSavedAt = 0L
                floatingOverlay?.setPaused(manuallyPaused)
                writeCaptureStatus(if (manuallyPaused) "أوقف المستخدم حفظ الصور مؤقتاً" else "استأنف المستخدم حفظ الصور")
                return START_STICKY
            }
        }

        if (mediaProjection != null) return START_STICKY

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, ActivityResultCode.CANCELED)
            ?: ActivityResultCode.CANCELED
        val resultData = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != ActivityResultCode.OK || resultData == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        try {
            startAsForeground()
            writeCaptureStatus("الخدمة بدأت، جارٍ تهيئة التقاط الشاشة")
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = manager.getMediaProjection(resultCode, resultData)
            startScreenCapture()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to start screen capture", error)
            stopCapture()
        }

        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        val channelId = "ronda_screen_capture"
        val notificationManager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "RONDA AI screen capture",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val stopIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1001,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("RONDA AI")
            .setContentText("مشاركة الشاشة نشطة")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startScreenCapture() {
        val projection = mediaProjection ?: return
        val metrics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val windowManager = getSystemService(WindowManager::class.java)
            val bounds = windowManager.maximumWindowMetrics.bounds
            DisplayMetrics().apply {
                widthPixels = bounds.width()
                heightPixels = bounds.height()
                densityDpi = resources.displayMetrics.densityDpi
            }
        } else {
            @Suppress("DEPRECATION")
            resources.displayMetrics
        }

        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        captureThread = HandlerThread("RondaScreenCapture").apply { start() }
        val captureHandler = Handler(captureThread!!.looper)
        lastUsageQueryTime = System.currentTimeMillis() - 10_000L
        monitorForegroundApp(captureHandler)

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3).also { reader ->
            reader.setOnImageAvailableListener({ source ->
                val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (saveFramesEnabled && now - lastSavedAt >= 1500L) {
                        saveLatestFrame(image)
                        lastSavedAt = now
                        writeCaptureStatus("تم استقبال إطار وحفظ الصورة بنجاح")
                    }
                    Log.d(TAG, "Screen frame received: ${image.width}x${image.height}")
                } catch (error: Exception) {
                    Log.e(TAG, "Unable to save screen frame", error)
                    writeCaptureStatus("خطأ أثناء حفظ الإطار: ${error.message ?: error.javaClass.simpleName}")
                } finally {
                    image.close()
                }
            }, captureHandler)
        }

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "System stopped screen sharing")
                releaseCapture(stopProjection = false)
            }
        }, captureHandler)

        virtualDisplay = projection.createVirtualDisplay(
            "RONDA-AI-Screen",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            captureHandler
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && android.provider.Settings.canDrawOverlays(this)) {
            floatingOverlay = FloatingOverlayController(this) {
                manuallyPaused = !manuallyPaused
                if (!manuallyPaused) lastSavedAt = 0L
                floatingOverlay?.setPaused(manuallyPaused)
                writeCaptureStatus(if (manuallyPaused) "أوقف المستخدم حفظ الصور مؤقتاً من الأيقونة العائمة" else "استأنف المستخدم حفظ الصور من الأيقونة العائمة")
            }.also { it.show() }
        }
        writeCaptureStatus("تم إنشاء شاشة الالتقاط ${width}x${height}، في انتظار أول إطار")
        Log.i(TAG, "Screen capture started: ${width}x${height}")
    }

    private fun monitorForegroundApp(handler: Handler) {
        handler.postDelayed({
            try {
                val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val access = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED
                if (access) {
                    val usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
                    val now = System.currentTimeMillis()
                    val events = usageStats.queryEvents(lastUsageQueryTime, now)
                    val event = android.app.usage.UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event)
                        when (event.eventType) {
                            android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED,
                            android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> currentForegroundPackage = event.packageName
                            android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                            android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED,
                            android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> if (currentForegroundPackage == event.packageName) currentForegroundPackage = null
                        }
                    }
                    lastUsageQueryTime = now
                    val shouldSave = currentForegroundPackage == TARGET_GAME_PACKAGE && !manuallyPaused
                    if (saveFramesEnabled != shouldSave) {
                        saveFramesEnabled = shouldSave
                        writeCaptureStatus(if (shouldSave) "تم اكتشاف لعبة Ronda؛ بدأ حفظ صور اللعب تلقائياً" else "اللعبة Ronda ليست في المقدمة؛ توقف حفظ الصور مع الاحتفاظ بآخر صورة")
                    }
                } else {
                    saveFramesEnabled = false
                    writeCaptureStatus("يلزم تفعيل صلاحية الوصول إلى بيانات الاستخدام لتحديد فتح لعبة Ronda")
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to detect foreground app", error)
                saveFramesEnabled = false
                writeCaptureStatus("تعذر تحديد التطبيق المفتوح")
            }
            if (!isStopping) monitorForegroundApp(handler)
        }, 700L)
    }
    private fun saveLatestFrame(image: android.media.Image) {
        val plane = image.planes.firstOrNull() ?: return
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val pixels = IntArray(image.width * image.height)

        for (y in 0 until image.height) {
            val rowStart = y * rowStride
            for (x in 0 until image.width) {
                val offset = rowStart + x * pixelStride
                val r = buffer.get(offset).toInt() and 0xFF
                val g = buffer.get(offset + 1).toInt() and 0xFF
                val b = buffer.get(offset + 2).toInt() and 0xFF
                val a = buffer.get(offset + 3).toInt() and 0xFF
                pixels[y * image.width + x] = android.graphics.Color.argb(a, r, g, b)
            }
        }

        val original = Bitmap.createBitmap(
            pixels,
            image.width,
            image.height,
            Bitmap.Config.ARGB_8888
        )
        val maxDimension = 1280
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(image.width, image.height))
        val output = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (image.width * scale).toInt().coerceAtLeast(1),
                (image.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            original
        }

        val target = File(filesDir, "latest_capture.jpg")
        val temporary = File(filesDir, "latest_capture.tmp")
        FileOutputStream(temporary).use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            stream.flush()
        }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }

        if (output !== original) output.recycle()
        original.recycle()
        Log.i(TAG, "Saved latest screen frame: ${target.length()} bytes")
    }

    private fun writeCaptureStatus(message: String) {
        try {
            File(filesDir, "capture_status.txt").writeText(message)
        } catch (error: Exception) {
            Log.w(TAG, "Unable to write capture status", error)
        }
    }

    private fun stopCapture() {
        releaseCapture(stopProjection = true)
    }

    private fun releaseCapture(stopProjection: Boolean) {
        if (isStopping) return
        isStopping = true

        val projection = mediaProjection
        mediaProjection = null

        try {
            floatingOverlay?.hide()
            floatingOverlay = null
            virtualDisplay?.release()
            virtualDisplay = null
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
            imageReader = null
            captureThread?.quitSafely()
            captureThread = null
        } catch (error: Exception) {
            Log.w(TAG, "Error while releasing screen capture resources", error)
        }

        if (stopProjection) {
            try {
                projection?.stop()
            } catch (error: Exception) {
                Log.w(TAG, "Error while stopping media projection", error)
            }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseCapture(stopProjection = true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_RESULT_CODE = "ronda.extra.RESULT_CODE"
        const val EXTRA_RESULT_DATA = "ronda.extra.RESULT_DATA"
        const val ACTION_STOP = "com.rondaai.action.STOP_CAPTURE"
        const val ACTION_PAUSE_SAVING = "com.rondaai.action.PAUSE_SAVING"
        const val ACTION_RESUME_SAVING = "com.rondaai.action.RESUME_SAVING"
        const val ACTION_TOGGLE_PAUSE = "com.rondaai.action.TOGGLE_PAUSE"
        private const val TAG = "RondaScreenCapture"
        private const val TARGET_GAME_PACKAGE = "com.sandukhan.ronda"
        private const val NOTIFICATION_ID = 4101
    }

    private object ActivityResultCode {
        const val OK = -1
        const val CANCELED = 0
    }
}
