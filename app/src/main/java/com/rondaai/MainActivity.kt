package com.rondaai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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

class MainActivity : ComponentActivity() {
    private var assistantStatus by mutableStateOf("النسخة الأولية قيد التطوير")
    private var isCapturing by mutableStateOf(false)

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

    private fun startAssistant() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchScreenCapture()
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
                        onStartAssistant = { startAssistant() },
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
    onStartAssistant: () -> Unit,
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
            Text(
                status,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}
