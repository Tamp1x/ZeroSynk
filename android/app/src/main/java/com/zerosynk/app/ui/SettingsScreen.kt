package com.zerosynk.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zerosynk.app.BuildConfig
import com.zerosynk.app.data.Prefs
import com.zerosynk.app.service.Conn
import com.zerosynk.app.service.ServiceState
import com.zerosynk.app.update.ReleaseUpdater
import com.zerosynk.app.update.UpdateCheck
import kotlinx.coroutines.launch

/**
 * Apple-style settings: a home list of labelled categories (icon + label →
 * chevron) that open a sub-screen with the toggles themselves. The section
 * bodies live in SettingsSections.kt; this file is the router plus the
 * shared dialogs (diagnostics / update / what's new).
 */
@Composable
fun SettingsScreen(onRepaired: () -> Unit, onLanguageChanged: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val conn by ServiceState.conn.collectAsState()
    val lastEvent by ServiceState.lastEvent.collectAsState()
    val pingMs by ServiceState.pingMs.collectAsState()

    // "" = category home; otherwise the id of the open sub-screen.
    var section by rememberSaveable { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(prefs.lastWhatsNewVersion != BuildConfig.VERSION_NAME) }
    var language by remember { mutableStateOf(prefs.language) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var updateRelease by remember { mutableStateOf<com.zerosynk.app.update.ReleaseInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(52.dp))

        if (section.isEmpty()) {
            UiText("Настройки", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(16.dp))
            SectionCard {
                SettingsCategories.forEach { category ->
                    CategoryRow(category) { section = category.id }
                }
            }
        } else {
            val category = SettingsCategories.firstOrNull { it.id == section }
            if (category == null) {
                section = ""
            } else {
                SectionHeader(category.title) { section = "" }
                Spacer(Modifier.height(8.dp))
                when (category.id) {
                    "connect" -> ConnectSection(onRepaired)
                    "buffer" -> BufferSection()
                    "files" -> FilesSection()
                    "notifs" -> NotificationsSection()
                    "media" -> MediaSection()
                    "sound" -> SoundSection()
                    "system" -> SystemSection()
                    "design" -> DesignSection()
                    else -> AboutSection(
                        language = language,
                        onLanguageChanged = { code ->
                            language = code
                            prefs.language = code
                            onLanguageChanged(code == "en")
                        },
                        checkingUpdate = checkingUpdate,
                        onCheckUpdate = {
                            checkingUpdate = true
                            scope.launch {
                                when (val result = ReleaseUpdater.check()) {
                                    is UpdateCheck.Available -> {
                                        updateRelease = result.release
                                        updateMessage = if (result.release.apkUrl == null)
                                            "Найдена версия ${result.release.version}, но в релизе нет APK. Открыть страницу релиза?"
                                        else "Доступна версия ${result.release.version}. Скачать и установить?"
                                    }
                                    UpdateCheck.UpToDate -> updateMessage = "Установлена последняя версия."
                                    is UpdateCheck.Error -> updateMessage = result.message
                                }
                                checkingUpdate = false
                            }
                        },
                        onShowDiagnostics = { showDiagnostics = true },
                        onShowWhatsNew = { showWhatsNew = true },
                    )
                }
            }
        }

        if (showDiagnostics) {
            AlertDialog(
                onDismissRequest = { showDiagnostics = false },
                title = { UiText("Диагностика ZeroSynk") },
                text = {
                    UiText(
                        "Соединение: ${when (conn) {
                            is Conn.Connected -> "подключено"
                            is Conn.Connecting -> "подключение"
                            is Conn.AuthFailed -> "ошибка авторизации"
                            else -> "нет соединения"
                        }}\nПК: ${prefs.host ?: "—"}:${prefs.port}\n" +
                            "Протокол: v1\nПинг: ${pingMs?.let { "$it мс" } ?: "—"}\nПоследнее событие: ${lastEvent ?: "—"}",
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { showDiagnostics = false }) {
                        UiText("Закрыть")
                    }
                },
            )
        }
        if (updateMessage != null) {
            val release = updateRelease
            AlertDialog(
                onDismissRequest = { updateMessage = null; updateRelease = null },
                title = { UiText(if (release == null) "Обновление" else "ZeroSynk ${release.version}") },
                text = { UiText(updateMessage.orEmpty()) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        updateMessage = null
                        if (release != null) scope.launch {
                            if (release.apkUrl == null) {
                                context.startActivity(android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(release.pageUrl),
                                ))
                            } else {
                                val downloaded = ReleaseUpdater.download(context, release)
                                downloaded.onSuccess { ReleaseUpdater.install(context, it) }
                                    .onFailure { updateMessage = it.message ?: "Не удалось скачать APK." }
                            }
                            updateRelease = null
                        }
                    }) { UiText(if (release == null) "Закрыть" else if (release.apkUrl == null) "Открыть релиз" else "Установить") }
                },
                dismissButton = if (release != null) ({
                    androidx.compose.material3.TextButton(onClick = { updateMessage = null; updateRelease = null }) { UiText("Отмена") }
                }) else null,
            )
        }
        if (showWhatsNew) {
            AlertDialog(
                onDismissRequest = {
                    showWhatsNew = false
                    prefs.lastWhatsNewVersion = BuildConfig.VERSION_NAME
                },
                title = { UiText("Что нового · ${BuildConfig.VERSION_NAME}") },
                text = {
                    UiText("Звук телефона на ПК, история буфера и уведомлений, файловый менеджер ПК, " +
                        "возобновление передач, управление медиа с телефона, экранные фильтры уведомлений, " +
                        "виджет и быстрая плитка.")
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        showWhatsNew = false
                        prefs.lastWhatsNewVersion = BuildConfig.VERSION_NAME
                    }) { UiText("Понятно") }
                },
            )
        }

        Spacer(Modifier.height(110.dp))
    }
}
