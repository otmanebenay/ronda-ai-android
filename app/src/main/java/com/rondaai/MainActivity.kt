package com.rondaai

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.net.Uri
import android.os.Process
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File

class MainActivity : ComponentActivity() {
    private var assistantStatus by mutableStateOf("النسخة الأولية قيد التطوير")
    private var isCapturing by mutableStateOf(false)
    private var latestCapture by mutableStateOf<Bitmap?>(null)
    private var recognizedValues by mutableStateOf<List<String>>(emptyList())
    private var isAnalyzing by mutableStateOf(false)
    private val cardValueRecognizer by lazy { CardValueRecognizer() }
    private var awaitingUsageAccess = false
    private var awaitingOverlayAccess = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                launchScreenCapture()
            } else {
                assistantStatus = "يجب السماح بإشعارات RONDA AI حتى يظهر إشعار التقاط الشاشة."
            }
        }

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                try {
                    val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                        putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                        putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
                    }
                    startForegroundService(serviceIntent)
                    isCapturing = true
                    assistantStatus = "تم منح الإذن. جارٍ بدء التقاط الشاشة..."
                } catch (error: Exception) {
                    isCapturing = false
                    assistantStatus = "تعذر بدء التقاط الشاشة: ${error.localizedMessage ?: "خطأ غير معروف"}"
                }
            } else {
                isCapturing = false
                assistantStatus = "لم يتم منح إذن مشاركة الشاشة. يمكنك المحاولة مرة أخرى."
            }
        }

    private fun launchScreenCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    private fun requestCapturePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchScreenCapture()
        }
    }

    private fun startAssistant() {
        if (!hasUsageAccess()) {
            awaitingUsageAccess = true
            assistantStatus = "فعّل صلاحية الوصول إلى بيانات الاستخدام، ثم ارجع إلى RONDA AI."
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }
        requestOverlayPermission()
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            awaitingOverlayAccess = true
            assistantStatus = "اسمح لـ RONDA AI بالظهور فوق التطبيقات لتفعيل الأيقونة العائمة."
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        requestCapturePermission()
    }

    override fun onResume() {
        super.onResume()
        if (awaitingUsageAccess && hasUsageAccess()) {
            awaitingUsageAccess = false
            assistantStatus = "تم تفعيل مراقبة اللعبة. نحتاج الآن إذن الأيقونة العائمة."
            requestOverlayPermission()
        } else if (awaitingOverlayAccess && Settings.canDrawOverlays(this)) {
            awaitingOverlayAccess = false
            assistantStatus = "تم السماح بالأيقونة العائمة. وافق الآن على مشاركة الشاشة."
            requestCapturePermission()
        }
    }

    private fun analyzeLatestCapture() {
        val imageFile = File(filesDir, "latest_capture.jpg")
        val bitmap = latestCapture ?: if (imageFile.exists()) BitmapFactory.decodeFile(imageFile.absolutePath) else null
        if (bitmap == null) {
            assistantStatus = "لا توجد صورة لتحليلها. افتح لعبة RONDA وانتظر التقاط صورة."
            return
        }
        isAnalyzing = true
        assistantStatus = "جارٍ قراءة أرقام الأوراق من الصورة على الجهاز..."
        cardValueRecognizer.recognize(bitmap) { values, error ->
            isAnalyzing = false
            if (error != null) {
                assistantStatus = "تعذرت قراءة الصورة: $error"
                recognizedValues = emptyList()
            } else {
                recognizedValues = values
                assistantStatus = if (values.isEmpty()) {
                    "لم أتعرف على أرقام واضحة. جرّب صورة أوضح تظهر فيها الأوراق كاملة."
                } else {
                    "انتهى التحليل الأولي. راجع القيم؛ قد تحتوي القراءة على أخطاء."
                }
            }
        }
    }

    override fun onDestroy() {
        cardValueRecognizer.close()
        super.onDestroy()
    }

    private fun showLatestCapture() {
        val imageFile = File(filesDir, "latest_capture.jpg")
        val bitmap = if (imageFile.exists()) BitmapFactory.decodeFile(imageFile.absolutePath) else null
        latestCapture = bitmap
        assistantStatus = if (bitmap != null) {
            "تم تحميل آخر صورة ملتقطة من الشاشة."
        } else {
            val diagnostic = File(filesDir, "capture_status.txt")
                .takeIf { it.exists() }
                ?.readText()
                ?.trim()
            if (diagnostic.isNullOrBlank()) {
                "لم تصل أي صورة بعد. حالة الالتقاط غير متوفرة؛ أعد بدء المساعد وافتح لعبة RONDA."
            } else {
                "لم تُحفظ صورة بعد. حالة الالتقاط: $diagnostic"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RondaHome(
                        status = assistantStatus,
                        isCapturing = isCapturing,
                        latestCapture = latestCapture,
                        onStartAssistant = { startAssistant() },
                        onShowLatestCapture = { showLatestCapture() },
                        onAnalyzeLatestCapture = { analyzeLatestCapture() },
                        recognizedValues = recognizedValues,
                        isAnalyzing = isAnalyzing,
                        onStopAssistant = {
                            stopService(Intent(this, ScreenCaptureService::class.java))
                            isCapturing = false
                            assistantStatus = "تم إيقاف التقاط الشاشة."
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RondaHome(
    status: String,
    isCapturing: Boolean,
    latestCapture: Bitmap?,
    onStartAssistant: () -> Unit,
    onShowLatestCapture: () -> Unit,
    onAnalyzeLatestCapture: () -> Unit,
    recognizedValues: List<String>,
    isAnalyzing: Boolean,
    onStopAssistant: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(
                stringResource(R.string.home_subtitle),
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
            )
            Button(onClick = if (isCapturing) onStopAssistant else onStartAssistant) {
                Text(if (isCapturing) "إيقاف المساعد" else stringResource(R.string.start_assistant))
            }
            Button(
                onClick = onShowLatestCapture,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Text("عرض آخر صورة ملتقطة")
            }
            Button(
                onClick = onAnalyzeLatestCapture,
                enabled = !isAnalyzing,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Text(if (isAnalyzing) "جارٍ تحليل الأوراق..." else "تحليل قيم الأوراق")
            }
            Text(status, modifier = Modifier.padding(top = 16.dp))
            if (recognizedValues.isNotEmpty()) {
                Text(
                    "القيم التي قرأها التطبيق: " + recognizedValues.joinToString("، "),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (latestCapture != null) {
                Image(
                    bitmap = latestCapture.asImageBitmap(),
                    contentDescription = "آخر صورة ملتقطة من لعبة RONDA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .padding(top = 16.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}
