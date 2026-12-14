package com.example.system

import android.app.Activity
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
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

object ScreenShareState {
    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _lastCaptureUri = MutableStateFlow<Uri?>(null)
    val lastCaptureUri: StateFlow<Uri?> = _lastCaptureUri.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    internal fun setActive(active: Boolean) {
        _isActive.value = active
    }

    internal fun setCapturedUri(uri: Uri?) {
        _lastCaptureUri.value = uri
    }

    internal fun setStatus(message: String?) {
        _statusMessage.value = message
    }

    fun clearCapturedUri() {
        _lastCaptureUri.value = null
    }
}

class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopScreenShare()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && data != null) {
                    startProjectionForeground(resultCode, data)
                } else {
                    stopSelf()
                }
            }

            ACTION_CAPTURE_NOW -> captureSingleFrame(openAppAfter = true)

            ACTION_CAPTURE_DELAYED -> {
                val delayMs = intent.getLongExtra(EXTRA_DELAY_MS, 5000L)
                ScreenShareState.setStatus("انتقل الآن إلى الاختبار أو المنصة، سيتم التقاط الشاشة خلال ${delayMs / 1000} ثوانٍ...")
                mainHandler.postDelayed({
                    captureSingleFrame(openAppAfter = true)
                }, delayMs)
            }

            ACTION_STOP -> stopScreenShare()
        }
        return START_NOT_STICKY
    }

    private fun startProjectionForeground(resultCode: Int, data: Intent) {
        ensureChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = manager.getMediaProjection(resultCode, data)?.apply {
            registerCallback(projectionCallback, mainHandler)
        }
        ScreenShareState.setActive(mediaProjection != null)
        ScreenShareState.setStatus("مشاركة الشاشة مفعلة. افتح الاختبار واضغط «التقاط وحل الشاشة» من الإشعار.")
    }

    private fun captureSingleFrame(openAppAfter: Boolean) {
        val projection = mediaProjection ?: run {
            ScreenShareState.setStatus("مشاركة الشاشة غير نشطة.")
            return
        }

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(720)
        val height = metrics.heightPixels.coerceAtLeast(1280)
        val density = metrics.densityDpi

        virtualDisplay?.release()
        imageReader?.close()

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        virtualDisplay = projection.createVirtualDisplay(
            "MitbScreenCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )

        mainHandler.postDelayed({
            try {
                val image = reader.acquireLatestImage()
                if (image != null) {
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val fullBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    fullBitmap.copyPixelsFromBuffer(buffer)
                    image.close()

                    val cropped = Bitmap.createBitmap(fullBitmap, 0, 0, width, height)
                    val dir = File(cacheDir, "screen_captures").apply { mkdirs() }
                    val outFile = File(dir, "screen_${System.currentTimeMillis()}.png")
                    FileOutputStream(outFile).use { fos ->
                        cropped.compress(Bitmap.CompressFormat.PNG, 90, fos)
                    }
                    val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", outFile)
                    ScreenShareState.setCapturedUri(uri)
                    ScreenShareState.setStatus("تم التقاط الشاشة بنجاح وجارٍ حل السؤال...")

                    if (openAppAfter) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(EXTRA_SOLVE_SCREEN_CAPTURE, true)
                        }
                        startActivity(openIntent)
                    }
                } else {
                    ScreenShareState.setStatus("تعذر التقاط إطار الشاشة، حاول مرة أخرى.")
                }
            } catch (e: Exception) {
                ScreenShareState.setStatus("حدث خطأ أثناء التقاط الشاشة: ${e.localizedMessage}")
            } finally {
                virtualDisplay?.release()
                virtualDisplay = null
                imageReader?.close()
                imageReader = null
            }
        }, 280L)
    }

    private fun stopScreenShare() {
        mainHandler.removeCallbacksAndMessages(null)
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
        ScreenShareState.setActive(false)
        ScreenShareState.setStatus("تم إيقاف مشاركة الشاشة.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.screen_share_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.screen_share_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
        val captureIntent = Intent(this, ScreenShareService::class.java).apply {
            action = ACTION_CAPTURE_NOW
        }
        val capturePending = PendingIntent.getService(
            this,
            101,
            captureIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenShareService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            103,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MITB • مشاركة الشاشة نشطة")
            .setContentText("افتح الاختبار ثم اضغط «التقاط وحل الشاشة»")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "التقاط وحل الشاشة", capturePending)
            .addAction(0, "إيقاف", stopPending)
            .build()
    }

    override fun onDestroy() {
        stopScreenShare()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mitb_screen_share"
        const val NOTIFICATION_ID = 4401
        const val ACTION_START = "com.example.ACTION_START_SCREEN_SHARE"
        const val ACTION_CAPTURE_NOW = "com.example.ACTION_CAPTURE_SCREEN_NOW"
        const val ACTION_CAPTURE_DELAYED = "com.example.ACTION_CAPTURE_SCREEN_DELAYED"
        const val ACTION_STOP = "com.example.ACTION_STOP_SCREEN_SHARE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_DELAY_MS = "extra_delay_ms"
        const val EXTRA_SOLVE_SCREEN_CAPTURE = "extra_solve_screen_capture"
    }
}
