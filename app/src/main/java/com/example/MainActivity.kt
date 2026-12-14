package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.system.ScreenShareService
import com.example.system.ScreenShareState
import com.example.system.configureAppCheck
import com.example.ui.components.DrawerConversationsContent
import com.example.ui.components.LiveVoiceChatSheet
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DocsAndImageStudioScreen
import com.example.ui.screens.PrivacyVaultScreen
import com.example.ui.screens.ScreenAndLanguagesScreen
import com.example.ui.theme.MitbTheme
import com.example.ui.viewmodel.MitbTab
import com.example.ui.viewmodel.MitbViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val viewModel: MitbViewModel = viewModel()
            val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MitbTheme(darkTheme = isDarkTheme) {
                    MitbAppRoot(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ScreenShareService.EXTRA_SOLVE_SCREEN_CAPTURE, false)) {
            ScreenShareState.lastCaptureUri.value
        }
    }
}

private data class NavItemData(
    val tab: MitbTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MitbAppRoot(viewModel: MitbViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val currentConvId by viewModel.currentConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingReply by viewModel.isGeneratingReply.collectAsStateWithLifecycle()
    val attachedImageUri by viewModel.attachedImageUri.collectAsStateWithLifecycle()
    val attachedDocument by viewModel.attachedDocument.collectAsStateWithLifecycle()
    val createdPdfs by viewModel.createdPdfs.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val vaultSecrets by viewModel.vaultSecrets.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val studioStatus by viewModel.studioStatus.collectAsStateWithLifecycle()
    val isLiveVoiceOpen by viewModel.isLiveVoiceChatOpen.collectAsStateWithLifecycle()
    val hasPinConfigured by viewModel.hasPinConfigured.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val vaultError by viewModel.vaultError.collectAsStateWithLifecycle()
    val isShareLocked by viewModel.isShareLocked.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val showFirebaseNotice by viewModel.showFirebaseNotice.collectAsStateWithLifecycle()

    val isScreenShareActive by viewModel.isScreenShareActive.collectAsStateWithLifecycle()
    val lastScreenCaptureUri by viewModel.lastScreenCaptureUri.collectAsStateWithLifecycle()
    val screenShareStatus by viewModel.screenShareStatus.collectAsStateWithLifecycle()

    val speakingMessageId by viewModel.speechController.speakingMessageId.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speechController.isSpeaking.collectAsStateWithLifecycle()
    val isListening by viewModel.speechController.isListening.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.speechController.liveTranscript.collectAsStateWithLifecycle()
    val speechError by viewModel.speechController.speechError.collectAsStateWithLifecycle()
    val autoSpeakVoiceChat by viewModel.autoSpeakVoiceChat.collectAsStateWithLifecycle()
    val selectedVoiceLang by viewModel.selectedVoiceLang.collectAsStateWithLifecycle()
    val installedLanguages by viewModel.installedLanguages.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val navItems = listOf(
        NavItemData(
            tab = MitbTab.CHAT,
            labelRes = R.string.nav_chat,
            selectedIcon = Icons.Filled.ChatBubble,
            unselectedIcon = Icons.Outlined.ChatBubbleOutline,
            testTag = "nav_tab_chat"
        ),
        NavItemData(
            tab = MitbTab.DOCS_STUDIO,
            labelRes = R.string.nav_docs_studio,
            selectedIcon = Icons.Filled.PictureAsPdf,
            unselectedIcon = Icons.Outlined.PictureAsPdf,
            testTag = "nav_tab_docs_studio"
        ),
        NavItemData(
            tab = MitbTab.SCREEN_LANG,
            labelRes = R.string.nav_screen_lang,
            selectedIcon = Icons.Filled.ScreenShare,
            unselectedIcon = Icons.Outlined.ScreenShare,
            testTag = "nav_tab_screen_lang"
        ),
        NavItemData(
            tab = MitbTab.PRIVACY_VAULT,
            labelRes = R.string.nav_privacy,
            selectedIcon = Icons.Filled.Lock,
            unselectedIcon = Icons.Outlined.Lock,
            testTag = "nav_tab_privacy"
        )
    )

    BackHandler(enabled = selectedTab != MitbTab.CHAT) {
        viewModel.selectTab(MitbTab.CHAT)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            DrawerConversationsContent(
                conversations = conversations,
                currentConversationId = currentConvId,
                memories = memories,
                selectedTabLabel = selectedTab.name,
                onNavigateTab = { key ->
                    val target = MitbTab.entries.firstOrNull { it.name == key } ?: MitbTab.CHAT
                    viewModel.selectTab(target)
                    scope.launch { drawerState.close() }
                },
                onNewChat = {
                    viewModel.startNewChat()
                    viewModel.selectTab(MitbTab.CHAT)
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    viewModel.selectTab(MitbTab.CHAT)
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = viewModel::deleteConversation,
                onDeleteMemory = viewModel::deleteMemory
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { item ->
                                val selected = selectedTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (!useRail && selectedTab != MitbTab.CHAT) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Filled.Menu, contentDescription = "القائمة")
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clickable { viewModel.selectTab(MitbTab.CHAT) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "العودة للمحادثة الذكية",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "العودة لمحادثة MITB",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        when (selectedTab) {
                            MitbTab.CHAT -> ChatScreen(
                                messages = messages,
                                streamingReply = streamingReply,
                                isGenerating = isGeneratingReply,
                                selectedMode = selectedMode,
                                attachedImageUri = attachedImageUri,
                                attachedDocument = attachedDocument,
                                speakingMessageId = speakingMessageId,
                                isSpeaking = isSpeaking,
                                isListening = isListening,
                                isScreenShareActive = isScreenShareActive,
                                selectedVoiceLang = selectedVoiceLang,
                                isDarkTheme = isDarkTheme,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNewChat = { viewModel.startNewChat() },
                                onToggleTheme = viewModel::toggleDarkTheme,
                                onOpenLiveVoice = viewModel::openLiveVoiceChat,
                                onOpenScreenShareTab = { viewModel.selectTab(MitbTab.SCREEN_LANG) },
                                onOpenDocsStudio = { viewModel.selectTab(MitbTab.DOCS_STUDIO) },
                                onOpenPrivacyVault = { viewModel.selectTab(MitbTab.PRIVACY_VAULT) },
                                onSelectMode = viewModel::selectMode,
                                onAttachImage = viewModel::attachImageUri,
                                onImportDocument = { uri -> viewModel.importDocument(uri, sendToChat = true) },
                                onClearDocument = viewModel::clearAttachedDocument,
                                onSendMessage = { text -> viewModel.sendMessage(text, speakReplyAfter = false) },
                                onSpeakMessage = { id, text ->
                                    viewModel.speechController.speakMessage(id, text, selectedVoiceLang)
                                },
                                onExportMessageAsPdf = { title, body ->
                                    viewModel.createPdfFromText(title, body) {
                                        viewModel.selectTab(MitbTab.DOCS_STUDIO)
                                    }
                                },
                                onStartVoiceAndAutoReply = viewModel::startVoiceAndAutoReply,
                                hasPermission = viewModel::hasPermission,
                                modifier = Modifier.weight(1f)
                            )

                            MitbTab.DOCS_STUDIO -> DocsAndImageStudioScreen(
                                attachedDocument = attachedDocument,
                                createdPdfs = createdPdfs,
                                generatedImages = generatedImages,
                                isGeneratingImage = isGeneratingImage,
                                studioStatus = studioStatus,
                                showFirebaseNotice = showFirebaseNotice,
                                onImportDocument = { uri -> viewModel.importDocument(uri, sendToChat = false) },
                                onAnalyzeDocInChat = { viewModel.selectTab(MitbTab.CHAT) },
                                onCreatePdf = { title, body -> viewModel.createPdfFromText(title, body) },
                                onSavePdfToUri = viewModel::exportPendingPdfToUri,
                                onGenerateImage = viewModel::generateImage,
                                onDeleteImage = viewModel::deleteGeneratedImage,
                                onDismissFirebaseNotice = viewModel::dismissFirebaseNotice,
                                modifier = Modifier.weight(1f)
                            )

                            MitbTab.SCREEN_LANG -> ScreenAndLanguagesScreen(
                                isScreenShareActive = isScreenShareActive,
                                lastCaptureUri = lastScreenCaptureUri,
                                screenShareStatus = screenShareStatus,
                                selectedLangCode = selectedVoiceLang,
                                installedLanguages = installedLanguages,
                                isVoicePackAvailable = viewModel.speechController::isVoicePackAvailable,
                                onCreateInstallTtsIntent = viewModel.speechController::createInstallTtsDataIntent,
                                onStartScreenShare = viewModel::startScreenShareService,
                                onTriggerDelayedCapture = { viewModel.triggerDelayedScreenCapture(5000L) },
                                onStopScreenShare = viewModel::stopScreenShare,
                                onSolveCapturedScreen = viewModel::solveScreenCaptureNow,
                                onSelectLanguage = viewModel::setVoiceLanguage,
                                onInstallLanguage = viewModel::installLanguagePack,
                                hasNotificationPermission = viewModel.hasPermission(Manifest.permission.POST_NOTIFICATIONS),
                                modifier = Modifier.weight(1f)
                            )

                            MitbTab.PRIVACY_VAULT -> PrivacyVaultScreen(
                                hasPinConfigured = hasPinConfigured,
                                isUnlocked = isVaultUnlocked,
                                vaultError = vaultError,
                                secrets = vaultSecrets,
                                isShareLocked = isShareLocked,
                                onSetupPin = viewModel::setupPrivacyPin,
                                onUnlock = viewModel::unlockPrivacyVault,
                                onLockNow = viewModel::lockPrivacyVault,
                                onToggleShareLock = viewModel::setShareLocked,
                                onAddSecret = viewModel::addVaultSecret,
                                onDeleteSecret = viewModel::deleteVaultSecret,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (isLiveVoiceOpen) {
        LiveVoiceChatSheet(
            isListening = isListening,
            isSpeaking = isSpeaking,
            isGenerating = isGeneratingReply,
            transcript = liveTranscript,
            speechError = speechError,
            autoSpeak = autoSpeakVoiceChat,
            selectedLang = selectedVoiceLang,
            installedLanguages = installedLanguages,
            onToggleAutoSpeak = viewModel::setAutoSpeakVoiceChat,
            onSelectLang = viewModel::setVoiceLanguage,
            onStartListening = viewModel::startVoiceChatTurn,
            onStopAll = {
                viewModel.speechController.stopListening()
                viewModel.speechController.stopSpeaking()
            },
            onDismiss = viewModel::closeLiveVoiceChat
        )
    }
}
