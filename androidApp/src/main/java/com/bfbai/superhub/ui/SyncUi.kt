// Built with BFB.AI — Built For Benefits, by AI
package com.bfbai.superhub.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bfbai.superhub.service.tr
import com.bfbai.superhub.sync.DEFAULT_RELAY
import com.bfbai.superhub.sync.DeviceAttributionPolicy
import com.bfbai.superhub.sync.SyncManager
import com.bfbai.superhub.sync.SyncPrefs
import com.bfbai.superhub.utils.HistoryRepository
import com.google.zxing.BarcodeFormat
import com.google.zxing.client.android.Intents
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.util.EnumMap

private fun createPairingQr(content: String, size: Int = 1024): Bitmap? {
    return try {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.MARGIN, 4)
            put(EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M)
        }
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, size, 0, 0, size, size)
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun TField(
    value: String,
    hint: String,
    mono: Boolean = false,
    onChange: (String) -> Unit
) {
    val p = LocalPal.current

    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(
            color = p.text,
            fontSize = 13.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
        ),
        cursorBrush = SolidColor(p.accent),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.card2)
                    .border(1.dp, p.stroke, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (value.isEmpty()) {
                    Text(hint, color = p.sub, fontSize = 13.sp)
                }
                inner()
            }
        }
    )
}

@Composable
private fun Dlg(
    title: String,
    ok: String,
    danger: Boolean,
    onOk: () -> Unit,
    onCancel: () -> Unit,
    body: @Composable () -> Unit
) {
    val p = LocalPal.current

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = p.card,
        title = { Text(title, color = p.text) },
        text = { body() },
        confirmButton = {
            TextButton(onClick = onOk) {
                Text(
                    ok,
                    color = if (danger) p.danger else p.accent
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(t("إلغاء", "Cancel"), color = p.sub)
            }
        }
    )
}

// نسخ نص حساس: بيتعلّم كحساس وما بيتسجّلش في الرف
private fun copySensitive(
    ctx: Context,
    label: String,
    text: String
) {
    HistoryRepository.ignoreClipUntil =
        System.currentTimeMillis() + 4000

    val cm = ctx.getSystemService(
        Context.CLIPBOARD_SERVICE
    ) as ClipboardManager

    val clip = ClipData.newPlainText(label, text)

    if (Build.VERSION.SDK_INT >= 33) {
        val b = PersistableBundle()
        b.putBoolean("android.content.extra.IS_SENSITIVE", true)
        clip.description.extras = b
    }

    cm.setPrimaryClip(clip)
}

/** محتوى قسم المزامنة في الإعدادات */
@Composable
fun SyncContent() {
    val ctx = LocalContext.current
    val p = LocalPal.current

    SyncPrefs.init(ctx)

    val status by SyncManager.status.collectAsState()
    val lanPeers by SyncManager.lanPeers.collectAsState()
    val historyItems by HistoryRepository.items.collectAsState()
    val recentSharedDevices = remember(historyItems) {
        historyItems.filter { !it.remoteDeviceId.isNullOrBlank() }
            .groupBy { it.remoteDeviceId!! }
            .mapValues { (_, rows) ->
                val latest = rows.maxByOrNull { it.timestamp }
                Triple(
                    DeviceAttributionPolicy.sanitizeDeviceName(latest?.remoteDeviceName),
                    rows.size,
                    latest?.timestamp ?: 0L
                )
            }.entries.sortedByDescending { it.value.third }
    }

    var tick by remember { mutableStateOf(0) }
    var dlg by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }

    val paired = remember(tick) {
        SyncPrefs.paired()
    }

    val enabled = remember(tick) {
        SyncPrefs.enabled
    }

    var nameText by remember(tick) {
        mutableStateOf(SyncPrefs.deviceName)
    }

    var urlText by remember(tick) {
        mutableStateOf(SyncPrefs.relayUrl)
    }

    LaunchedEffect(tick) {
        SyncManager.refresh()
    }

    fun toast(m: String) {
        Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()
    }

    // Report every scanner outcome. A cancelled scan or a denied camera permission
    // must never look like a button that did nothing.
    val pairingQrScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val scanned = result.contents?.trim()
        when {
            !scanned.isNullOrEmpty() && scanned.startsWith("HUBSYNC1:") -> {
                input = scanned
                dlg = "enter"
                toast(tr("تمت قراءة رمز HubSync. راجعه واضغط ربط.", "HubSync QR scanned. Review it and tap Pair."))
            }
            !scanned.isNullOrEmpty() -> {
                toast(tr("الرمز المقروء ليس رمز ربط HubSync. جرّب رمز الجهاز الآخر أو أدخل الكود يدويًا.", "This QR is not a HubSync pairing code. Scan the other device's code or enter it manually."))
            }
            result.originalIntent?.hasExtra(Intents.Scan.MISSING_CAMERA_PERMISSION) == true -> {
                toast(tr("لم يُسمح للتطبيق باستخدام الكاميرا. امنح HubSync إذن الكاميرا من إعدادات التطبيق ثم أعد المسح.", "Camera permission was denied. Allow camera access for HubSync in app settings, then scan again."))
            }
            result.originalIntent == null -> {
                toast(tr("تم إلغاء مسح QR. اضغط مسح مرة أخرى أو أدخل الكود يدويًا.", "QR scanning was cancelled. Scan again or enter the code manually."))
            }
            else -> {
                toast(tr("لم تتم قراءة الرمز. ثبّت الكاميرا على رمز HubSync وحاول مرة أخرى.", "The QR code was not read. Hold the camera steady over the HubSync code and try again."))
            }
        }
    }

    SwitchLine(
        t("تفعيل المزامنة", "Enable sync"),
        t(
            "النصوص والروابط والصور. أكواد التحقق ما بتتزامنش أبداً.",
            "Text, links and images. OTP codes are never synced."
        ),
        enabled
    ) {
        if (it && !SyncPrefs.paired()) {
            toast(tr("اربط جهاز الأول", "Pair a device first"))
        } else {
            SyncPrefs.enabled = it
            tick++
            SyncManager.restart()
        }
    }

    Text(
        t("الحالة: ", "Status: ") + status,
        color = p.accent,
        fontSize = 12.sp,
        modifier = Modifier.padding(vertical = 4.dp)
    )

    if (lanPeers.isNotEmpty()) {
        Text(
            t("أجهزة متاحة على نفس الشبكة", "Devices available on this network"),
            color = p.text, fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
        )
        lanPeers.forEach { peer ->
            Text(
                "●  ${peer.displayName}  ·  ${peer.deviceId.take(8)}",
                color = androidx.compose.ui.graphics.Color.hsl(
                    DeviceAttributionPolicy.hueForDevice(peer.deviceId).toFloat(), 0.68f, 0.52f
                ),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
        Text(
            t("تظهر الأجهزة التي أعلن عنها اكتشاف الشبكة المحلية؛ لا يعني ذلك وجود نقل جارٍ الآن.", "These devices are discoverable on the local network; this does not mean a transfer is active."),
            color = p.sub, fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }

    if (recentSharedDevices.isNotEmpty()) {
        Text(
            t("أجهزة شاركت معك مؤخرًا", "Recent sharing devices"),
            color = p.text, fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
        )
        recentSharedDevices.forEach { entry ->
            val hue = DeviceAttributionPolicy.hueForDevice(entry.key).toFloat()
            Text(
                "●  ${entry.value.first}  ·  ${entry.value.second} ${t("عنصر", "items")}  ·  ${entry.key.take(8)}",
                color = androidx.compose.ui.graphics.Color.hsl(hue, 0.68f, 0.52f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
        Text(
            t("الأسماء هنا لأجهزة سبق أن شاركت عناصر؛ لا تعني أن الجهاز متصل الآن.", "These are devices seen in previous shares, not a live connection indicator."),
            color = p.sub, fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }

    Text(
        t("اسم الجهاز", "Device name"),
        color = p.sub,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 8.dp)
    )

    TField(nameText, "Phone / Tablet") {
        nameText = it
        SyncPrefs.deviceName = it.take(24)
    }

    Text(
        t("سيرفر المزامنة عبر النت (ntfy)", "Internet relay server (ntfy)"),
        color = p.sub,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 8.dp)
    )

    TField(urlText, DEFAULT_RELAY, mono = true) {
        urlText = it
        SyncPrefs.relayUrl = it.trim()
    }

    Btn(t("استخدم الافتراضي (ntfy.sh)", "Use default (ntfy.sh)")) {
        SyncPrefs.relayUrl = DEFAULT_RELAY
        tick++
        SyncManager.restart()
    }

    if (!paired) {
        if (SyncPrefs.hasLegacySecretPendingMigration()) {
            Text(
                t(
                    "يوجد سر ربط قديم محفوظ بصيغة غير مشفّرة. أوقفنا استخدامه مؤقتًا حتى ينجح نقله إلى Android Keystore. لا تحذف بيانات التطبيق؛ أعد المحاولة بعد فتح قفل الجهاز.",
                    "A legacy pairing secret is still stored without encryption. Its use is paused until migration to Android Keystore succeeds. Do not clear app data; retry after unlocking the device."
                ),
                color = p.danger,
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
        Btn(
            t(
                "إنشاء ربط جديد (على الجهاز الأول)",
                "Create new pairing (first device)"
            ),
            filled = true
        ) {
            val saved = SyncPrefs.newSecret()
            tick++
            if (saved && SyncPrefs.paired()) {
                // The first device must activate its transport too; otherwise the
                // second device can pair successfully while this side never polls.
                SyncPrefs.enabled = true
                SyncManager.restart()
                tick++
                dlg = "show"
            } else {
                toast(
                    tr(
                        "تعذر إنشاء الربط الآمن. تحقق من قفل الجهاز وأعد المحاولة.",
                        "Could not create secure pairing. Check the device lock and try again."
                    )
                )
            }
        }

        Btn(
            t(
                "عندي كود ربط (على الجهاز التاني)",
                "I have a pairing code (second device)"
            )
        ) {
            input = ""
            dlg = "enter"
        }
    } else {
        Btn(t("عرض كود الربط", "Show pairing code")) {
            dlg = "show"
        }

        Btn(t("فك الربط", "Unpair"), danger = true) {
            dlg = "unpair"
        }
    }

    SwitchLine(
        t("نفس الواي فاي (مباشر)", "Same Wi-Fi (direct)"),
        null,
        SyncPrefs.lan
    ) {
        SyncPrefs.lan = it
        tick++
        SyncManager.restart()
    }

    SwitchLine(
        t("عبر النت", "Over the internet"),
        null,
        SyncPrefs.relay
    ) {
        SyncPrefs.relay = it
        tick++
        SyncManager.restart()
    }

    SwitchLine(
        t("مزامنة الصور", "Sync images"),
        t("لحد 4MB للصورة", "Up to 4MB per image"),
        SyncPrefs.images
    ) {
        SyncPrefs.images = it
        tick++
    }

    SwitchLine(
        t("حط النص الواصل في الحافظة", "Put received text on the clipboard"),
        t("عشان تلصقه على طول", "so you can paste it right away"),
        SyncPrefs.setClipboard
    ) {
        SyncPrefs.setClipboard = it
        tick++
    }

    Btn(t("إعادة الاتصال", "Reconnect")) {
        SyncManager.restart()
        toast(tr("جاري إعادة الاتصال", "Reconnecting"))
    }

    Btn(t("إرسال رسالة تجريبية", "Send a test message")) {
        if (SyncPrefs.enabled && SyncPrefs.paired()) {
            SyncManager.sendTest()
            toast(
                tr(
                    "اتبعتت. شوفها على الجهاز التاني",
                    "Sent. Check it on the other device"
                )
            )
        } else {
            toast(
                tr(
                    "فعّل المزامنة واربط الأول",
                    "Enable sync and pair first"
                )
            )
        }
    }

    Text(
        t("يدوي (احتياطي)", "Manual (backup)"),
        color = p.sub,
        fontSize = 12.sp,
        modifier = Modifier.padding(top = 10.dp)
    )

    Btn(
        t(
            "نسخ حزمة آخر 20 نص (مشفرة)",
            "Copy a pack of the last 20 texts (encrypted)"
        )
    ) {
        if (!SyncPrefs.paired()) {
            toast(tr("اربط الأول", "Pair first"))
        } else {
            copySensitive(
                ctx,
                "hubsync-pack",
                SyncManager.buildPack()
            )

            toast(
                tr(
                    "اتنسخت. الصقها على الجهاز التاني",
                    "Copied. Paste it on the other device"
                )
            )
        }
    }

    Btn(
        t(
            "استيراد حزمة من الحافظة",
            "Import a pack from the clipboard"
        )
    ) {
        val cm = ctx.getSystemService(
            Context.CLIPBOARD_SERVICE
        ) as ClipboardManager

        val txt = try {
            cm.primaryClip
                ?.getItemAt(0)
                ?.coerceToText(ctx)
                ?.toString()
        } catch (e: Exception) {
            null
        }

        val n = if (
            txt.isNullOrBlank() || !SyncPrefs.paired()
        ) {
            -1
        } else {
            SyncManager.importPack(txt)
        }

        toast(
            if (n >= 0) {
                tr("اتضاف $n عنصر", "Added $n items")
            } else {
                tr(
                    "الحزمة مش صالحة (أو مش مربوط)",
                    "Invalid pack (or not paired)"
                )
            }
        )
    }

    Spacer(Modifier.height(4.dp))

    Text(
        t(
            "الرسائل مشفّرة من جهاز لجهاز (AES-256)، وخدمة ntfy بتشوف بيانات مشفّرة بس. كود الربط هو المفتاح، فما تشاركوش مع حد.",
            "Messages are end-to-end encrypted (AES-256); ntfy only sees encrypted data. The pairing code is the key, do not share it."
        ),
        color = p.sub,
        fontSize = 11.sp
    )

    if (dlg == "show") {
        val code = SyncPrefs.pairingCode()
        val qrBitmap = remember(code) { createPairingQr(code) }

        Dialog(
            onDismissRequest = { dlg = "" },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.bg)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        t("ربط جهاز جديد", "Pair a new device"),
                        color = p.text,
                        fontSize = 20.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { dlg = "" }) {
                        Text(t("إغلاق", "Close"), color = p.sub)
                    }
                }
                Text(
                    t("امسح الرمز من الجهاز الآخر لإتمام الاقتران الآمن", "Scan this code from your other device to pair securely"),
                    color = p.sub,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp)
                )
                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .border(1.dp, p.stroke, RoundedCornerShape(24.dp))
                            .padding(14.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = t("رمز QR للاقتران الآمن", "Secure pairing QR code"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 260.dp, max = 340.dp)
                        )
                    }
                } else {
                    Text(
                        t("تعذر إنشاء رمز QR. استخدم الكود النصي أدناه.", "QR generation failed. Use the text code below."),
                        color = p.danger,
                        fontSize = 13.sp
                    )
                }
                Text(
                    t("الكود النصي الاحتياطي", "Backup text code"),
                    color = p.text,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 7.dp)
                )
                Text(
                    code.chunked(28).joinToString("\n"),
                    color = p.text,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    softWrap = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.card2)
                        .border(1.dp, p.stroke, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                )
                Btn(t("نسخ كود الربط", "Copy pairing code"), filled = true) {
                    copySensitive(ctx, "hubsync-pair", code)
                    toast(tr("اتنسخ الكود. الصقه على الجهاز الآخر.", "Pairing code copied. Paste it on the other device."))
                }
                Text(
                    t(
                        "على الجهاز الآخر: افتح HubSync ← المزامنة ← عندي كود ربط، ثم امسح الرمز أو الصق الكود.",
                        "On the other device: open HubSync → Sync → I have a pairing code, then scan the QR or paste the code."
                    ),
                    color = p.sub,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp)
                )
            }
        }
    }

    if (dlg == "enter") {
        Dlg(
            t("إدخال كود الربط", "Enter pairing code"),
            t("ربط", "Pair"),
            false,
            {
                if (SyncPrefs.applyPairingCode(input)) {
                    SyncPrefs.enabled = true
                    tick++
                    SyncManager.restart()

                    toast(
                        tr(
                            "اتربط وفعّلت المزامنة",
                            "Paired and sync enabled"
                        )
                    )

                    dlg = ""
                } else {
                    toast(
                        tr(
                            "الكود غير صالح أو تعذر حفظ سر الربط بأمان. تحقق من قفل الجهاز ومساحة التخزين.",
                            "Invalid code or secure storage failed. Check device lock and available storage."
                        )
                    )
                }
            },
            {
                dlg = ""
            }
        ) {
            TextButton(
                onClick = {
                    val options = ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt(tr("وجّه الكاميرا إلى رمز HubSync", "Point the camera at the HubSync QR code"))
                        .setBeepEnabled(false)
                        .setOrientationLocked(false)
                    pairingQrScanner.launch(options)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    t("مسح رمز QR بالكاميرا", "Scan QR with camera"),
                    color = p.accent
                )
            }
            TField(input, "HUBSYNC1:...", mono = true) {
                input = it
            }
        }
    }

    if (dlg == "unpair") {
        Dlg(
            t("فك الربط؟", "Unpair?"),
            t("فك", "Unpair"),
            true,
            {
                val removed = SyncPrefs.unpair()
                tick++
                // Always stop transports because unpair disables sync, even if secure
                // secret removal failed and needs to be retried.
                SyncManager.restart()
                if (removed) {
                    dlg = ""
                    toast(tr("تم فك الربط وإزالة السر المحفوظ.", "Unpaired and saved secret removed."))
                } else {
                    toast(tr("توقفت المزامنة، لكن تعذر حذف سر الربط المحفوظ. أعد المحاولة بعد التحقق من قفل الجهاز ومساحة التخزين.", "Sync was stopped, but the saved pairing secret could not be removed. Retry after checking device lock and storage."))
                }
            },
            {
                dlg = ""
            }
        ) {
            Text(
                t(
                    "المزامنة هتقف على الجهاز ده. السجل ما بيتمسحش.",
                    "Sync stops on this device. History is kept."
                ),
                color = p.sub
            )
        }
    }
}
