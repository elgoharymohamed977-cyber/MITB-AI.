package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class KeyboardLang {
    ARABIC,
    ENGLISH
}

@Composable
fun BilingualKeyboard(
    onKeyPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onHide: () -> Unit,
    onSwitchToSystemKeyboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeLang by remember { mutableStateOf(KeyboardLang.ARABIC) }
    var isSymbolsMode by remember { mutableStateOf(false) }
    var isUpperCase by remember { mutableStateOf(false) }

    val arabicDigits = remember {
        listOf("١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٠")
    }
    val latinDigits = remember {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    }

    val arabicLetterRows = remember {
        listOf(
            listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
            listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
            listOf("ذ", "ء", "ؤ", "ر", "ى", "ة", "و", "ز", "ظ", "د")
        )
    }
    val arabicQuickVariants = remember {
        listOf("أ", "إ", "آ", "ئ", "لا", "؟")
    }

    val englishLetterRows = remember {
        listOf(
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            listOf("z", "x", "c", "v", "b", "n", "m")
        )
    }

    val symbolRows = remember {
        listOf(
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"),
            listOf("*", "\"", "'", ":", ";", "!", "؟", "?", "%", "="),
            listOf("~", "\\", "|", "×", "÷", "[", "]", "{", "}")
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 6.dp,
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 7.dp)
            ) {
                // Compact Gboard-like utility toolbar (Arabic Hamza helpers + system/hide controls)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeLang == KeyboardLang.ARABIC && !isSymbolsMode) {
                            arabicQuickVariants.forEach { ch ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onKeyPress(ch) }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 9.dp)
                                    ) {
                                        Text(
                                            text = ch,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = if (isSymbolsMode) "الرموز والأرقام" else "English (QWERTY)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onSwitchToSystemKeyboard != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onSwitchToSystemKeyboard)
                                    .testTag("switch_to_system_keyboard_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = "النظام",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .size(width = 36.dp, height = 30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onHide)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardHide,
                                    contentDescription = "إخفاء الكيبورد",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Top Number Row (just like Gboard screenshot)
                val topNumbers = if (activeLang == KeyboardLang.ARABIC && !isSymbolsMode) {
                    arabicDigits
                } else {
                    latinDigits
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    topNumbers.forEach { digit ->
                        KeyCap(
                            label = digit,
                            onClick = { onKeyPress(digit) },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        )
                    }
                }

                // Main Letter / Symbol Rows
                val rows = when {
                    isSymbolsMode -> symbolRows
                    activeLang == KeyboardLang.ARABIC -> arabicLetterRows
                    else -> englishLetterRows
                }

                rows.forEachIndexed { rowIdx, keys ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (rowIdx == 2 && !isSymbolsMode && activeLang == KeyboardLang.ENGLISH) {
                            Surface(
                                color = if (isUpperCase) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { isUpperCase = !isUpperCase }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowUp,
                                        contentDescription = "Shift",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (rowIdx == 1 && !isSymbolsMode && activeLang == KeyboardLang.ENGLISH) {
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        keys.forEach { key ->
                            val displayKey = if (!isSymbolsMode && activeLang == KeyboardLang.ENGLISH && isUpperCase) {
                                key.uppercase()
                            } else {
                                key
                            }
                            KeyCap(
                                label = displayKey,
                                onClick = { onKeyPress(displayKey) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            )
                        }

                        if (rowIdx == 1 && !isSymbolsMode && activeLang == KeyboardLang.ENGLISH) {
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        if (rowIdx == 2) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(if (activeLang == KeyboardLang.ENGLISH && !isSymbolsMode) 1.35f else 1.25f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(onClick = onBackspace)
                                    .testTag("keyboard_backspace_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "مسح",
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Gboard Row: [؟٣٢١]  [،]  [🌐 Globe]  [ العربية / English Space ]  [.]  [→ Enter]
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Symbols / Letters Toggle Pill
                    Surface(
                        color = if (isSymbolsMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { isSymbolsMode = !isSymbolsMode }
                            .testTag("keyboard_symbols_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when {
                                    isSymbolsMode && activeLang == KeyboardLang.ARABIC -> "أ ب ج"
                                    isSymbolsMode -> "ABC"
                                    activeLang == KeyboardLang.ARABIC -> "؟٣٢١"
                                    else -> "?123"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Comma Key
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onKeyPress(if (activeLang == KeyboardLang.ARABIC) "،" else ",")
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (activeLang == KeyboardLang.ARABIC) "،" else ",",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Globe Button (Planet Earth icon) — Toggles Arabic <-> English!
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable {
                                activeLang = if (activeLang == KeyboardLang.ARABIC) {
                                    KeyboardLang.ENGLISH
                                } else {
                                    KeyboardLang.ARABIC
                                }
                                isSymbolsMode = false
                            }
                            .testTag("keyboard_globe_language_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = "تغيير اللغة عربي / إنجليزي",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Wide Spacebar showing current active language ("العربية" / "English")
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .weight(3.5f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onKeyPress(" ") }
                            .testTag("keyboard_space_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (activeLang == KeyboardLang.ARABIC) "العربية" else "English",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Period Key
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onKeyPress(".") }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = ".",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Primary Pill Enter / Send Button
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(23.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .clickable(onClick = onEnter)
                            .testTag("keyboard_enter_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                                contentDescription = "إرسال",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCap(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(9.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
