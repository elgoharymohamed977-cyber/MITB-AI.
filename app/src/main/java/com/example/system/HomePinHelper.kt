package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.MitbCubeWidgetProvider

object HomePinHelper {

    fun pinMitbToHomeScreen(context: Context): String {
        // 1. Try pinning Home Screen Shortcut with the MITB Robot icon
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "mitb_home_pin")
                .setShortLabel("MITB")
                .setLongLabel("MITB AI")
                .setIcon(IconCompat.createWithResource(context, R.drawable.img_mitb_robot_1797206854090))
                .setIntent(launchIntent)
                .build()

            val pinned = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            if (pinned) {
                return "سيظهر لك طلب تثبيت أيقونة MITB على الشاشة الرئيسية الآن."
            }
        }

        // 2. Fallback: Pin AppWidget on Android 8.0+ (API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val widgetManager = context.getSystemService(AppWidgetManager::class.java)
            if (widgetManager != null && widgetManager.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(context, MitbCubeWidgetProvider::class.java)
                val callbackIntent = Intent(context, MainActivity::class.java)
                val successCallback = PendingIntent.getActivity(
                    context,
                    701,
                    callbackIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val requested = widgetManager.requestPinAppWidget(provider, null, successCallback)
                if (requested) {
                    return "اختر «إضافة» لتثبيت أداة MITB على الشاشة الرئيسية."
                }
            }
        }

        return "يمكنك تثبيت MITB بسحب أيقونته من قائمة التطبيقات إلى الشاشة الرئيسية."
    }
}
