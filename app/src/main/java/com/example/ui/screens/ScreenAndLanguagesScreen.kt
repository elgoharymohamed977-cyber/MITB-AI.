package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.system.HomePinHelper
import com.example.system.MitbLanguages

@Composable
fun ScreenAndLanguagesScreen(
    isScreenShareActive: Boolean,
    lastCaptureUri: Uri?,
    screenShareStatus: String?,
    selectedLangCode: String,
    installedLanguages: Set<String>,
    isVoicePackAvailable: (String) -> Boolean,
    onCreateInstallTtsIntent: () -> Intent,
    onStartScreenShare: (Int, Intent) -> Unit,
    onTriggerDelayedCapture: () -> Unit,
    onStopScreenShare: () -> Unit,
    onSolveCapturedScreen: (Uri) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onInstallLanguage: (String) -> Unit,
    hasNotificationPermission: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            onStartScreenShare(result.resultCode, result.data!!)
        } else {
            Toast.makeText(context, "تم إلغاء إذن مشاركة الشاشة", Toast.LENGTH_SHORT).show()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
        } else {
            Toast.makeText(context, "يرجى السماح بالإشعارات لإظهار زر التقاط الشاشة", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            item {
                Text(
                    text = "مشاركة الشاشة واللغات والتثبيت",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ثبّت MITB على الشاشة الرئيسية، فعّل الشير سكرين لحل الأسئلة، وحمّل اللغات الإضافية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pin MITB to Home Screen Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddToHomeScreen,
                            contentDescription = "تثبيت على الشاشة الرئيسية",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تثبيت MITB على الشاشة الرئيسية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "أضف أيقونة الروبوت مباشرة إلى شاشة هاتفك الرئيسية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val msg = HomePinHelper.pinMitbToHomeScreen(context)
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.testTag("pin_to_home_button")
                        ) {
                            Text("تثبيت")
                        }
                    }
                }
            }

            // 1. Screen Share Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isScreenShareActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isScreenShareActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isScreenShareActive) Icons.Filled.ScreenShare else Icons.Filled.StopScreenShare,
                                contentDescription = "مشاركة الشاشة",
                                tint = if (isScreenShareActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isScreenShareActive) "مشاركة الشاشة: مفعلة" else "مشاركة الشاشة (Screen Share)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "افتح منصة الاختبار ثم اضغط «التقاط وحل الشاشة» من الإشعار أو استخدم الالتقاط التلقائي بعد 5 ثوانٍ.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!screenShareStatus.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = screenShareStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (!isScreenShareActive) {
                            Button(
                                onClick = {
                                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_screen_share_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تفعيل الشير سكرين الآن")
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onTriggerDelayedCapture,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("delayed_capture_button")
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("التقاط بعد 5 ثوانٍ")
                                }
                                OutlinedButton(
                                    onClick = onStopScreenShare,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("stop_screen_share_button")
                                ) {
                                    Text("إيقاف")
                                }
                            }
                        }

                        if (lastCaptureUri != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            AsyncImage(
                                model = lastCaptureUri,
                                contentDescription = "آخر لقطة شاشة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Button(
                                onClick = { onSolveCapturedScreen(lastCaptureUri) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("حل السؤال في لقطة الشاشة الآن")
                            }
                        }
                    }
                }
            }

            // 2. Languages & Downloadable Language Packs
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "اللغات المدعومة والتحميل",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "العربية والإنجليزية مدمجتان افتراضياً، ويمكنك تحميل وتفعيل أي لغة إضافية للحديث والترجمة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(MitbLanguages.ALL, key = { it.code }) { lang ->
                val isInstalled = lang.isBuiltIn || lang.code in installedLanguages
                val isSelected = selectedLangCode == lang.code
                val ttsReady = isVoicePackAvailable(lang.code)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(enabled = isInstalled) { onSelectLanguage(lang.code) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lang.arabicName} (${lang.nativeName})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    isSelected -> "اللغة النشطة حالياً للمحادثة والصوت"
                                    isInstalled && ttsReady -> "مثبتة وجاهزة للنطق والترجمة"
                                    isInstalled -> "مفعلة في MITB (حزمة الصوت النظامية اختيارية)"
                                    else -> "متاحة للتحميل وإضافتها للتطبيق"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!isInstalled) {
                            OutlinedButton(
                                onClick = {
                                    onInstallLanguage(lang.code)
                                    if (!ttsReady) {
                                        try {
                                            context.startActivity(onCreateInstallTtsIntent())
                                        } catch (_: Exception) {
                                        }
                                    }
                                    Toast.makeText(context, "تم تفعيل وتحميل لغة ${lang.arabicName}", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("download_lang_${lang.code}")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحميل")
                            }
                        } else if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "نشطة",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            OutlinedButton(onClick = { onSelectLanguage(lang.code) }) {
                                Text("تفعيل")
                            }
                        }
                    }
                }
            }
        }
    }
}
