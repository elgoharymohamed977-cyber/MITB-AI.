package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ai.AssistantMode
import com.example.data.local.ChatMessageEntity
import com.example.system.ImportedDocumentResult
import com.example.ui.components.BilingualKeyboard
import com.example.ui.components.InAppCameraDialog
import com.example.ui.components.MitbRobotAvatar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    streamingReply: String,
    isGenerating: Boolean,
    selectedMode: AssistantMode,
    attachedImageUri: String?,
    attachedDocument: ImportedDocumentResult?,
    speakingMessageId: Long?,
    isSpeaking: Boolean,
    isListening: Boolean,
    isScreenShareActive: Boolean,
    selectedVoiceLang: String,
    isDarkTheme: Boolean,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenLiveVoice: () -> Unit,
    onOpenScreenShareTab: () -> Unit,
    onOpenDocsStudio: () -> Unit,
    onOpenPrivacyVault: () -> Unit,
    onSelectMode: (AssistantMode) -> Unit,
    onAttachImage: (Uri?) -> Unit,
    onImportDocument: (Uri) -> Unit,
    onClearDocument: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakMessage: (Long?, String) -> Unit,
    onExportMessageAsPdf: (String, String) -> Unit,
    onStartVoiceAndAutoReply: () -> Unit,
    hasPermission: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val softwareKeyboard = LocalSoftwareKeyboardController.current
    var inputText by rememberSaveable { mutableStateOf("") }
    var showInAppCamera by remember { mutableStateOf(false) }
    var useBuiltInKeyboardMode by rememberSaveable { mutableStateOf(true) }
    var showBuiltInKeyboard by rememberSaveable { mutableStateOf(false) }
    var showAttachStrip by rememberSaveable { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showInstallOnPhoneDialog by remember { mutableStateOf(false) }
    val textFieldInteraction = remember { MutableInteractionSource() }
    val listState = rememberLazyListState()

    LaunchedEffect(textFieldInteraction, useBuiltInKeyboardMode) {
        if (useBuiltInKeyboardMode) {
            textFieldInteraction.interactions.collect { interaction ->
                if (interaction is PressInteraction.Release) {
                    showBuiltInKeyboard = true
                    softwareKeyboard?.hide()
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
            onSelectMode(AssistantMode.EXAM_SOLVER)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDocument(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "يمكنك تفعيل الكاميرا أو اختيار صورة من الجهاز",
                Toast.LENGTH_SHORT
            ).show()
        }
        showInAppCamera = true
    }

    val micAutoReplyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceAndAutoReply()
        } else {
            Toast.makeText(context, "يرجى السماح بصلاحية الميكروفون للتحدث مع MITB", Toast.LENGTH_SHORT).show()
        }
    }

    val liveVoiceMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onOpenLiveVoice()
        } else {
            Toast.makeText(context, "يتطلب وضع المحادثة الصوتية صلاحية الميكروفون", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty() || streamingReply.isNotBlank()) {
            val target = (messages.size + if (streamingReply.isNotBlank()) 1 else 0) - 1
            if (target >= 0) {
                listState.animateScrollToItem(target)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal ChatGPT-style Top Bar with 3-dots menu
        Surface(
            color = MaterialTheme.colorScheme.background
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                MitbRobotAvatar(size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MITB",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (selectedMode != AssistantMode.GENERAL || isScreenShareActive) {
                        Text(
                            text = if (isScreenShareActive) "${selectedMode.labelAr} • مشاركة الشاشة نشطة" else selectedMode.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Direct Arabic / English Keyboard Switcher Pill
                Surface(
                    color = if (showBuiltInKeyboard) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            if (!useBuiltInKeyboardMode || !showBuiltInKeyboard) {
                                useBuiltInKeyboardMode = true
                                showBuiltInKeyboard = true
                                softwareKeyboard?.hide()
                            } else {
                                showBuiltInKeyboard = false
                            }
                        }
                        .testTag("toggle_bilingual_keyboard_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Keyboard,
                            contentDescription = "تبديل الكيبورد عربي / إنجليزي",
                            tint = if (showBuiltInKeyboard) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ع / EN",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (showBuiltInKeyboard) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(Icons.Filled.AddComment, contentDescription = "محادثة جديدة")
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("more_options_menu_button")
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "المزيد من الخيارات")
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("المحادثات السابقة والذاكرة") },
                            leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenDrawer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("وضع الذكاء (${selectedMode.labelAr})") },
                            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                showModeDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("ملفات PDF وإنشاء الصور") },
                            leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenDocsStudio()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("مشاركة الشاشة واللغات") },
                            leadingIcon = { Icon(Icons.Filled.ScreenShare, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenScreenShareTab()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("خزنة الخصوصية السرية") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenPrivacyVault()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("تثبيت MITB على هاتفك (APK)") },
                            leadingIcon = { Icon(Icons.Filled.AddToHomeScreen, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                showInstallOnPhoneDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isDarkTheme) "المظهر النهاري الساطع" else "المظهر الداكن") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onToggleTheme()
                            }
                        )
                    }
                }
            }
        }

        // Main Chat Area — Clean, Spacious, Simple
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (messages.isEmpty() && streamingReply.isBlank()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                ) {
                    MitbRobotAvatar(size = 82.dp)
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "مرحباً، كيف أساعدك اليوم؟",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اسألني بالكتابة أو اضغط أيقونة الصوت للتحدث مباشرة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val quickPills = listOf(
                            "اشرح لي خطوة بخطوة" to AssistantMode.GENERAL,
                            "ساعدني في حل مسألة" to AssistantMode.EXAM_SOLVER,
                            "ترجم نصاً بدقة" to AssistantMode.TRANSLATOR,
                            "اكتب لي كوداً برمجياً" to AssistantMode.PROGRAMMER
                        )
                        quickPills.forEach { (label, mode) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable {
                                        onSelectMode(mode)
                                        inputText = "$label: "
                                        if (useBuiltInKeyboardMode) {
                                            showBuiltInKeyboard = true
                                            softwareKeyboard?.hide()
                                        }
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatMessageBubble(
                            message = msg,
                            isCurrentlySpeaking = isSpeaking && speakingMessageId == msg.id,
                            onSpeakClick = { onSpeakMessage(msg.id, msg.text) },
                            onExportPdfClick = {
                                onExportMessageAsPdf("رد MITB", msg.text)
                            },
                            onCopyClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("MITB", msg.text))
                                Toast.makeText(context, "تم نسخ الرسالة", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    if (isGenerating || streamingReply.isNotBlank()) {
                        item {
                            ChatMessageBubble(
                                message = ChatMessageEntity(
                                    id = -1L,
                                    conversationId = -1L,
                                    role = "assistant",
                                    text = streamingReply.ifBlank { "MITB يفكر..." }
                                ),
                                isCurrentlySpeaking = false,
                                isStreaming = true,
                                onSpeakClick = {},
                                onExportPdfClick = {},
                                onCopyClick = {}
                            )
                        }
                    }
                }
            }
        }

        // ChatGPT-style Bottom Composer + Built-in Arabic/English Keyboard
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = 8.dp)
        ) {
            if (attachedDocument != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${attachedDocument.displayName} (${attachedDocument.pageCount} صفحة)",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearDocument, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "إزالة الملف", modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (attachedImageUri != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp)
                ) {
                    AsyncImage(
                        model = attachedImageUri,
                        contentDescription = "الصورة المرفقة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "صورة مرفقة للتحليل",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onAttachImage(null) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة")
                    }
                }
            }

            AnimatedVisibility(visible = showAttachStrip) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showAttachStrip = false
                                    if (hasPermission(Manifest.permission.CAMERA)) {
                                        showInAppCamera = true
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                                .testTag("chat_camera_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("عدسة MITB", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showAttachStrip = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("chat_gallery_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("صورة", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showAttachStrip = false
                                    documentPickerLauncher.launch(
                                        arrayOf("application/pdf", "text/plain", "text/*", "application/json")
                                    )
                                }
                                .testTag("chat_pdf_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ملف PDF", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showAttachStrip = false
                                    onOpenScreenShareTab()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.ScreenShare, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("شير سكرين", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Rounded Pill Composer Row
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        RoundedCornerShape(28.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = { showAttachStrip = !showAttachStrip },
                        modifier = Modifier.testTag("chat_attach_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showAttachStrip) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = "إرفاق",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        readOnly = useBuiltInKeyboardMode,
                        interactionSource = textFieldInteraction,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            textDirection = TextDirection.Content
                        ),
                        placeholder = {
                            Text(
                                text = if (showBuiltInKeyboard) {
                                    "اكتب بالعربية أو English..."
                                } else {
                                    "اسأل MITB..."
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )

                    IconButton(
                        onClick = {
                            if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
                                onStartVoiceAndAutoReply()
                            } else {
                                micAutoReplyLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                            contentDescription = "إملاء صوتي",
                            tint = if (isListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val hasContentToSend = inputText.isNotBlank() || attachedImageUri != null || attachedDocument != null
                    if (hasContentToSend) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !isGenerating) {
                                    val toSend = inputText
                                    inputText = ""
                                    onSendMessage(toSend)
                                }
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        // ChatGPT-style circular Voice Chat icon when input is empty
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
                                        onOpenLiveVoice()
                                    } else {
                                        liveVoiceMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag("live_voice_header_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = "محادثة صوتية مباشرة",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showBuiltInKeyboard) {
                BilingualKeyboard(
                    onKeyPress = { ch -> inputText += ch },
                    onBackspace = {
                        if (inputText.isNotEmpty()) {
                            inputText = inputText.dropLast(1)
                        }
                    },
                    onEnter = {
                        if (!isGenerating && (inputText.isNotBlank() || attachedImageUri != null || attachedDocument != null)) {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    },
                    onHide = { showBuiltInKeyboard = false },
                    onSwitchToSystemKeyboard = {
                        useBuiltInKeyboardMode = false
                        showBuiltInKeyboard = false
                        Toast.makeText(
                            context,
                            "تم التبديل لكيبورد النظام — يمكنك العودة للعربية من زر ع / EN بالأعلى",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }

    if (showModeDialog) {
        AlertDialog(
            onDismissRequest = { showModeDialog = false },
            title = { Text("اختر تخصص MITB") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistantMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectMode(mode)
                                    showModeDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = mode.labelAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.descriptionAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModeDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }

    if (showInstallOnPhoneDialog) {
        AlertDialog(
            onDismissRequest = { showInstallOnPhoneDialog = false },
            title = { Text("تثبيت MITB على هاتفك الحقيقي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "شاشة المعاينة (Preview) هي محاكي داخل المتصفح فقط، ولذلك لا يمكنها تثبيت التطبيق مباشرة على هاتفك من هنا.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "لتثبيت MITB على هاتفك مثل الكاميرا واليوتيوب وتيك توك:\n1. اضغط على (⋯) في شريط AI Studio.\n2. اختر تنزيل أو إنشاء ملف التطبيق (APK).\n3. افتح ملف APK على هاتفك واضغط «تثبيت» ليظهر على شاشتك الرئيسية ويعمل دائماً حتى بدون فتح جوجل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInstallOnPhoneDialog = false }) {
                    Text("فهمت")
                }
            }
        )
    }

    if (showInAppCamera) {
        InAppCameraDialog(
            onCaptured = { uri ->
                showInAppCamera = false
                onAttachImage(uri)
                onSelectMode(AssistantMode.EXAM_SOLVER)
            },
            onDismiss = { showInAppCamera = false }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    isCurrentlySpeaking: Boolean,
    isStreaming: Boolean = false,
    onSpeakClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val isUser = message.role == "user"

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                MitbRobotAvatar(size = 24.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MITB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(
                topStart = if (isUser) 18.dp else 6.dp,
                topEnd = if (isUser) 6.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp
            ),
            tonalElevation = if (isUser) 0.dp else 2.dp,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .then(
                    if (!isUser) {
                        Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp)
                        )
                    } else Modifier
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.documentName != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = message.documentName,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (message.imageUri != null) {
                    AsyncImage(
                        model = message.imageUri,
                        contentDescription = "صورة مرفقة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDirection = TextDirection.Content
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (!isUser && !isStreaming) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Surface(
                    color = if (isCurrentlySpeaking) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onSpeakClick)
                        .testTag("read_aloud_message_${message.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = if (isCurrentlySpeaking) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            contentDescription = "قراءة الرسالة صوتياً",
                            tint = if (isCurrentlySpeaking) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isCurrentlySpeaking) "إيقاف" else "اقرأ الرسالة",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onExportPdfClick)
                        .testTag("export_pdf_message_${message.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "حفظ كملف PDF",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "حفظ PDF",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onCopyClick)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "نسخ الرسالة",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "نسخ",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
