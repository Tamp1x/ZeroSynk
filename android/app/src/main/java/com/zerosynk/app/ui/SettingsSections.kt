package com.zerosynk.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.zerosynk.app.BuildConfig
import com.zerosynk.app.audio.AudioStreamService
import com.zerosynk.app.data.Prefs
import com.zerosynk.app.data.SaveFolder
import com.zerosynk.app.design.Design
import com.zerosynk.app.net.PairingCtl
import com.zerosynk.app.net.Protocol
import com.zerosynk.app.send.ScreenshotSyncService
import com.zerosynk.app.service.Conn
import com.zerosynk.app.service.ServiceState
import com.zerosynk.app.service.SyncService
import com.zerosynk.app.util.Xiaomi

// ---- category glyphs -------------------------------------------------------
// material-icons-core ships only ~50 icons (no Folder, no Volume, no Link),
// so the missing ones are drawn here on the 24dp grid — same approach as Root.kt.

/** Folder glyph — files. */
val FolderGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Folder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color(0xFF000000))) {
            moveTo(3f, 6f)
            lineTo(9f, 6f)
            lineTo(11f, 8f)
            lineTo(21f, 8f)
            lineTo(21f, 19f)
            lineTo(3f, 19f)
            close()
        }
    }.build()
}

/** Monitor glyph — pairing / connection to the PC. */
private val MonitorGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Monitor",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Screen outline: even-odd punches the inner rect out of the outer one.
        path(fill = SolidColor(Color(0xFF000000)), pathFillType = PathFillType.EvenOdd) {
            moveTo(3f, 4f)
            lineTo(21f, 4f)
            lineTo(21f, 16f)
            lineTo(3f, 16f)
            close()
            moveTo(5f, 6f)
            lineTo(19f, 6f)
            lineTo(19f, 14f)
            lineTo(5f, 14f)
            close()
        }
        path(fill = SolidColor(Color(0xFF000000))) {
            moveTo(10f, 16f)
            lineTo(14f, 16f)
            lineTo(16f, 21f)
            lineTo(8f, 21f)
            close()
        }
    }.build()
}

/** Clipboard glyph — buffer management. */
private val ClipboardGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Clipboard",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color(0xFF000000)), pathFillType = PathFillType.EvenOdd) {
            moveTo(5f, 4f)
            lineTo(19f, 4f)
            lineTo(19f, 21f)
            lineTo(5f, 21f)
            close()
            moveTo(7f, 8f)
            lineTo(17f, 8f)
            lineTo(17f, 19f)
            lineTo(7f, 19f)
            close()
        }
        // Clip on top of the board.
        path(fill = SolidColor(Color(0xFF000000))) {
            moveTo(9f, 2f)
            lineTo(15f, 2f)
            lineTo(15f, 6f)
            lineTo(9f, 6f)
            close()
        }
    }.build()
}

/** Speaker glyph — sound to the PC. */
private val SpeakerGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "Speaker",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color(0xFF000000))) {
            moveTo(4f, 9f)
            lineTo(8f, 9f)
            lineTo(13f, 4f)
            lineTo(13f, 20f)
            lineTo(8f, 15f)
            lineTo(4f, 15f)
            close()
        }
        path(
            stroke = SolidColor(Color(0xFF000000)),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(16f, 9f)
            quadTo(18.5f, 12f, 16f, 15f)
        }
    }.build()
}

// ---- category list (Apple-style home: icon + label → sub-screen) -----------

data class SettingsCategory(val id: String, val title: String, val icon: ImageVector)

val SettingsCategories = listOf(
    SettingsCategory("connect", "Подключение", MonitorGlyph),
    SettingsCategory("buffer", "Управление буфером", ClipboardGlyph),
    SettingsCategory("files", "Файлы", FolderGlyph),
    SettingsCategory("notifs", "Уведомления", Icons.Default.Notifications),
    SettingsCategory("media", "Медиа", Icons.Default.PlayArrow),
    SettingsCategory("sound", "Звук на ПК", SpeakerGlyph),
    SettingsCategory("system", "Система", Icons.Default.Build),
    SettingsCategory("design", "Оформление", Icons.Default.Star),
    SettingsCategory("about", "О приложении", Icons.Default.Info),
)

@Composable
fun CategoryRow(category: SettingsCategory, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        UiText(
            category.title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

/** Sub-screen header: back arrow + section title. */
@Composable
fun SectionHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
        }
        UiText(title, style = MaterialTheme.typography.headlineSmall)
    }
}

internal fun isNotificationListenerEnabled(context: Context): Boolean {
    val cn = android.content.ComponentName(context, com.zerosynk.app.notif.NotifListenerService::class.java)
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
    return flat.contains(cn.flattenToString())
}

// ---- sections --------------------------------------------------------------

@Composable
fun ConnectSection(onRepaired: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val conn by ServiceState.conn.collectAsState()
    var pwText by remember { mutableStateOf(prefs.transferPassword ?: "") }
    var pwVisible by remember { mutableStateOf(false) }

    SectionCard {
        ValueRow("ПК", prefs.pcName ?: "—")
        ValueRow("Адрес", prefs.host?.let { "$it:${prefs.port}" } ?: "—")
        ValueRow(
            "Статус",
            when (conn) {
                is Conn.Connected -> "подключено"
                is Conn.Connecting -> "подключение…"
                is Conn.AuthFailed -> "ошибка авторизации"
                Conn.Disconnected -> "нет подключения"
            },
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Session password from the PC: normally delivered by QR/PIN, editable
            // here when it was set on the PC after pairing. Dots by default.
            OutlinedTextField(
                value = pwText,
                onValueChange = { pwText = it },
                label = { UiText("Пароль на передачу") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (pwVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { pwVisible = !pwVisible }) {
                        PasswordEyeIcon(visible = pwVisible)
                    }
                },
            )
            UiText(
                "Пусто — без пароля. Пароль задаётся на ПК и приходит вместе с подключением.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            OutlinedButton(
                onClick = {
                    prefs.transferPassword = pwText.trim().ifEmpty { null }
                    toast(
                        context,
                        if (pwText.isBlank()) "Пароль отключён" else "Пароль сохранён",
                    )
                    // Reconnect so the new password is used on the next handshake.
                    SyncService.stop(context)
                    SyncService.start(context)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText("Сохранить пароль")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    SaveFolder.reset(context) // don't leak the SAF grant across re-pairing
                    prefs.clear()
                    SyncService.stop(context)
                    PairingCtl.reset()
                    onRepaired()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText("Переподключиться к другому ПК")
            }
        }
    }
}

@Composable
fun BufferSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var autoApply by remember { mutableStateOf(prefs.autoApplyClipboard) }

    SectionCard {
        SwitchRow(
            title = "Применять буфер с ПК",
            subtitle = "Копирование на ПК появится в буфере телефона",
            checked = autoApply,
            onCheckedChange = { autoApply = it; prefs.autoApplyClipboard = it },
        )
        UiText(
            "Буфер синхронизируется в обе стороны: что скопировано на ПК, доступно " +
                "на телефоне, и наоборот.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun FilesSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var autoDownload by remember { mutableStateOf(prefs.autoDownloadFiles) }
    var screenshotSync by remember { mutableStateOf(prefs.screenshotSync) }
    var saveFolderLabel by remember { mutableStateOf(SaveFolder.statusLabel(context)) }
    var saveFolderCustom by remember { mutableStateOf(SaveFolder.isCustom(context)) }

    // SAF folder picker: choose where files sent from the PC are saved.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            saveFolderLabel = SaveFolder.adopt(context, uri)
            saveFolderCustom = true
            toast(context, "Файлы с ПК будут сохраняться в «$saveFolderLabel»")
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val capture = android.content.Intent(context, ScreenshotSyncService::class.java).apply {
                putExtra(ScreenshotSyncService.EXTRA_RESULT, result.resultCode)
                putExtra(ScreenshotSyncService.EXTRA_DATA, result.data)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, capture)
            screenshotSync = true
            prefs.screenshotSync = true
        } else {
            screenshotSync = false
            prefs.screenshotSync = false
        }
    }

    SectionCard {
        SwitchRow(
            title = "Автоскачивать файлы",
            subtitle = "Файлы, отправленные с ПК, сохраняются в $saveFolderLabel",
            checked = autoDownload,
            onCheckedChange = { autoDownload = it; prefs.autoDownloadFiles = it },
        )
        SwitchRow(
            title = "Отправлять скриншоты на ПК",
            subtitle = "Выкл. по умолчанию · Android спросит разрешение на захват экрана; " +
                "снимок отправляется раз в 10 минут",
            checked = screenshotSync,
            onCheckedChange = { enabled ->
                if (enabled) {
                    val manager = context.getSystemService(MediaProjectionManager::class.java)
                    screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
                } else {
                    context.stopService(android.content.Intent(context, ScreenshotSyncService::class.java))
                    screenshotSync = false
                    prefs.screenshotSync = false
                }
            },
        )
        ValueRow("Папка для файлов с ПК", saveFolderLabel)
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            OutlinedButton(
                onClick = { folderPicker.launch(null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText(if (saveFolderCustom) "Выбрать другую папку" else "Выбрать папку")
            }
            if (saveFolderCustom) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        SaveFolder.reset(context)
                        saveFolderLabel = SaveFolder.DEFAULT_LABEL
                        saveFolderCustom = false
                        toast(context, "Папка сброшена: ${SaveFolder.DEFAULT_LABEL}")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    UiText("Вернуть Download/ZeroSynk")
                }
            }
            Spacer(Modifier.height(6.dp))
            UiText(
                "Выберите любую папку на телефоне (например, «Фото» или карту памяти) — " +
                    "файлы с ПК будут сохраняться именно туда. Доступ не сгорает после перезагрузки.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun NotificationsSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var syncNotifs by remember { mutableStateOf(prefs.syncNotifs) }
    var mirrorWin by remember { mutableStateOf(prefs.mirrorWinNotifs) }
    var notifMode by remember { mutableStateOf(prefs.notifMode) }
    var notifApps by remember { mutableStateOf(prefs.notifApps) }

    fun openListenerSettings() {
        context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
    }

    SectionCard {
        SwitchRow(
            title = "Уведомления телефона → ПК",
            subtitle = "Зеркалить уведомления мессенджеров и других приложений на ПК " +
                "(требуется «Доступ к уведомлениям»)",
            checked = syncNotifs,
            onCheckedChange = { enabled ->
                syncNotifs = enabled
                prefs.syncNotifs = enabled
                if (enabled && !isNotificationListenerEnabled(context)) openListenerSettings()
            },
        )
        SwitchRow(
            title = "Уведомления Windows → телефон",
            subtitle = "Показывать уведомления с ПК на телефоне",
            checked = mirrorWin,
            onCheckedChange = { mirrorWin = it; prefs.mirrorWinNotifs = it },
        )
        UiText(
            "Фильтр для зеркалирования",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "Все", "important" to "Важные").forEach { (value, label) ->
                    OutlinedButton(
                        onClick = { notifMode = value; prefs.notifMode = value },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) { UiText(if (notifMode == value) "✓ $label" else label) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("allow" to "Только список", "block" to "Кроме списка").forEach { (value, label) ->
                    OutlinedButton(
                        onClick = { notifMode = value; prefs.notifMode = value },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) { UiText(if (notifMode == value) "✓ $label" else label) }
                }
            }
            if (notifMode == "allow" || notifMode == "block") {
                OutlinedTextField(
                    value = notifApps,
                    onValueChange = { notifApps = it; prefs.notifApps = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { UiText("Приложения") },
                    supportingText = { UiText("Package ID через запятую, например com.whatsapp") },
                    minLines = 1,
                    maxLines = 3,
                )
            }
            if (notifMode == "important") {
                UiText(
                    "Важность определяется по уровню уведомления Android; уведомления Windows считаются важными.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (syncNotifs) {
            if (!isNotificationListenerEnabled(context)) {
                Button(
                    onClick = { openListenerSettings() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    UiText("Разрешить доступ к уведомлениям")
                }
            } else {
                UiText(
                    "Доступ к уведомлениям разрешён ✓",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun MediaSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var mediaControls by remember { mutableStateOf(prefs.mediaControls) }

    SectionCard {
        SwitchRow(
            title = "Управление медиа с телефона",
            subtitle = "Уведомление-плеер для музыки/видео на ПК (⏮ ⏸ ⏭, прогресс, seek) " +
                "и медиа телефона в карточке на ПК",
            checked = mediaControls,
            onCheckedChange = { mediaControls = it; prefs.mediaControls = it },
        )
        if (mediaControls && !isNotificationListenerEnabled(context)) {
            UiText(
                "Чтобы ПК видел и управлял тем, что играет на телефоне, нужен «Доступ к " +
                    "уведомлениям» — то же разрешение, что и для зеркала уведомлений.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Button(
                onClick = {
                    context.startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText("Разрешить доступ к уведомлениям")
            }
        }
    }
}

/** «Звук телефона → ПК»: MediaProjection consent, live status, self-mute. */
@Composable
fun SoundSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val audioLive by ServiceState.audioLive.collectAsState()
    val audioPcOn by ServiceState.audioPcOn.collectAsState()
    val supported = AudioStreamService.supported()
    var mutePhone by remember { mutableStateOf(prefs.audioMutePhone) }

    // One system consent dialog per enable — the projection is then held by the
    // foreground service until the user turns the toggle off.
    val captureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            prefs.audioToPc = true
            AudioStreamService.start(context, result.resultCode, data)
        } else {
            prefs.audioToPc = false
            toast(context, "Доступ к звуку не выдан")
        }
    }

    SectionCard {
        SwitchRow(
            title = "Передавать звук на ПК",
            subtitle = when {
                !supported -> "Нужен Android 10 или новее"
                audioLive -> "Идёт передача · Android спросит разрешение при каждом включении"
                else -> "Музыка, видео и звуки приложений будут играть на ПК " +
                    "(Android спросит разрешение на захват звука)"
            },
            checked = audioLive && supported,
            enabled = supported,
            onCheckedChange = { enable ->
                if (enable) {
                    val manager = context.getSystemService(MediaProjectionManager::class.java)
                    captureLauncher.launch(manager.createScreenCaptureIntent())
                } else {
                    prefs.audioToPc = false
                    AudioStreamService.stop(context)
                }
            },
        )
        ValueRow(
            "Состояние",
            when {
                audioLive && audioPcOn -> "играет на ПК"
                audioLive -> "ждёт ПК"
                else -> "выключено"
            },
        )
        SwitchRow(
            title = "Заглушать телефон",
            subtitle = "Звук идёт только на ПК. Если на ПК тишина — выключите этот пункт.",
            checked = mutePhone,
            onCheckedChange = { mutePhone = it; prefs.audioMutePhone = it },
        )
        UiText(
            "ПК должен иметь включённый пункт «Звук телефона на ПК» — тогда он сразу " +
                "начнёт играть ваш звук после подключения.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun SystemSection() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var startOnBoot by remember { mutableStateOf(prefs.startOnBoot) }
    val design by Design.flow.collectAsState()

    SectionCard(title = "Запуск") {
        SwitchRow(
            title = "Запускать после перезагрузки",
            checked = startOnBoot,
            onCheckedChange = { startOnBoot = it; prefs.startOnBoot = it },
        )
    }

    Spacer(Modifier.height(14.dp))

    SectionCard(title = "Уведомления и фон") {
        val notifEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val permGranted = Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!notifEnabled || !permGranted) {
            Button(
                onClick = { Xiaomi.openAppSettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText("Разрешить уведомления")
            }
        }
        val ignoring = Xiaomi.ignoringBatteryOptimizations(context)
        if (!ignoring) {
            Button(
                onClick = {
                    if (!Xiaomi.requestIgnoreBatteryOptimizations(context)) {
                        Xiaomi.openAppSettings(context)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                UiText("Отключить оптимизацию батареи")
            }
        }
        if (Xiaomi.isXiaomi) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                UiText(
                    "Xiaomi / HyperOS: дополнительно разрешите автозапуск ${Design.displayName(design)} в «Безопасности» — иначе система будет убивать соединение.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { Xiaomi.openNotificationSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UiText("Уведомления приложения")
                }
                TextButton(
                    onClick = { if (!Xiaomi.openAutoStart(context)) Xiaomi.openAppSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UiText("Открыть «Автозапуск»")
                }
                TextButton(
                    onClick = { if (!Xiaomi.openHiddenApps(context)) Xiaomi.openAppSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UiText("Открыть «Скрытые приложения»")
                }
            }
        }
    }
}

@Composable
fun DesignSection() {
    val context = LocalContext.current
    val design by Design.flow.collectAsState()

    val selectDesign: (String) -> Unit = { key ->
        if (key != Design.current) {
            Design.apply(context, key)
            // Tell the PC so every connected device switches together.
            SyncService.sendJson(Protocol.design(key))
        }
    }

    SectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DesignChip("Zero", "ZeroSynk", design == Design.ZERO, Modifier.weight(1f)) {
                selectDesign(Design.ZERO)
            }
            DesignChip("Onyx", "OnyxSynk", design == Design.ONYX, Modifier.weight(1f)) {
                selectDesign(Design.ONYX)
            }
            DesignChip("Eclipx", "Eclipx", design == Design.ECLIPX, Modifier.weight(1f)) {
                selectDesign(Design.ECLIPX)
            }
        }
        UiText(
            "Оформление меняется на всех подключённых устройствах — на ПК и на телефоне.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun AboutSection(
    language: String,
    onLanguageChanged: (String) -> Unit,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    onShowDiagnostics: () -> Unit,
    onShowWhatsNew: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }

    SectionCard {
        ValueRow("Версия", BuildConfig.VERSION_NAME)
        ValueRow("Протокол", "v1")
        UiText(
            "Язык / Language",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("ru" to "Русский", "en" to "English").forEach { (code, label) ->
                OutlinedButton(
                    onClick = { onLanguageChanged(code) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) { UiText(if (language == code) "✓ $label" else label) }
            }
        }
        OutlinedButton(
            onClick = onShowWhatsNew,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
        ) { UiText("Что нового") }
        OutlinedButton(
            onClick = onCheckUpdate,
            enabled = !checkingUpdate,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
        ) { UiText(if (checkingUpdate) "Проверка…" else "Проверить обновление") }
        OutlinedButton(
            onClick = onShowDiagnostics,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
        ) { UiText("Диагностика") }
    }
}

/**
 * Eye toggle for password fields — material-icons-core has no Visibility glyph,
 * so it's drawn here: open eye when the password is hidden (tap to reveal),
 * crossed-out eye when it's shown (tap to hide).
 */
@Composable
fun PasswordEyeIcon(visible: Boolean, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round)
        // Lens: two symmetric quadratics meeting at the corners.
        val eye = Path().apply {
            moveTo(2f, 12f)
            quadraticTo(12f, 3.5f, 22f, 12f)
            quadraticTo(12f, 20.5f, 2f, 12f)
            close()
        }
        drawPath(eye, tint, style = stroke)
        // Pupil.
        drawCircle(tint, radius = 3.4f, center = Offset(12f, 12f))
        if (visible) {
            // Slash — "currently visible, tap to hide".
            drawLine(
                tint,
                start = Offset(3.5f, 20.5f),
                end = Offset(20.5f, 3.5f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** One selectable design option (Zero / Onyx / Eclipx). */
@Composable
fun DesignChip(
    label: String,
    sub: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outline),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                scheme.primary.copy(alpha = 0.12f)
            } else {
                scheme.surface
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UiText(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) scheme.primary else scheme.onSurface,
            )
            UiText(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
