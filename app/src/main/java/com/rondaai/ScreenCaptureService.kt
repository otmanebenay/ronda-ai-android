    private fun monitorForegroundApp(handler: Handler) {
        handler.postDelayed({
            try {
                val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val access = appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    packageName
                ) == AppOpsManager.MODE_ALLOWED
                if (access) {
                    val usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
                    val now = System.currentTimeMillis()
                    val events = usageStats.queryEvents(lastUsageQueryTime, now)
                    val event = android.app.usage.UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event)
                        when (event.eventType) {
                            android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED,
                            android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                                currentForegroundPackage = event.packageName
                            }
                            android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                            android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED,
                            android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                                if (currentForegroundPackage == event.packageName) currentForegroundPackage = null
                            }
                        }
                    }
                    lastUsageQueryTime = now
                    val shouldSave = currentForegroundPackage == TARGET_GAME_PACKAGE
                    if (saveFramesEnabled != shouldSave) {
                        saveFramesEnabled = shouldSave
                        writeCaptureStatus(
                            if (shouldSave) "تم اكتشاف لعبة Ronda؛ بدأ حفظ صور اللعب تلقائياً"
                            else "اللعبة Ronda ليست في المقدمة؛ تم إيقاف حفظ الصور مع الاحتفاظ بآخر صورة"
                        )
                    }
                } else {
                    saveFramesEnabled = false
                    writeCaptureStatus("يلزم تفعيل صلاحية الوصول إلى بيانات الاستخدام لتحديد فتح لعبة Ronda")
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to detect foreground app", error)
                saveFramesEnabled = false
                writeCaptureStatus("تعذر تحديد التطبيق المفتوح: ${error.message ?: "خطأ غير معروف"}")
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
        private const val TAG = "RondaScreenCapture"
        private const val NOTIFICATION_ID = 4101
    }

    private object ActivityResultCode {
        const val OK = -1
        const val CANCELED = 0
    }
}
