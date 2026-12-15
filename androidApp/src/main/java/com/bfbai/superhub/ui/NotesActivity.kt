// Built with BFB.AI
package com.bfbai.superhub.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bfbai.superhub.sync.SyncManager
import com.bfbai.superhub.service.ThemeEngine
import com.bfbai.superhub.service.tr
import com.bfbai.superhub.utils.PersonalNote
import com.bfbai.superhub.utils.PersonalNotesRepository
import com.bfbai.superhub.utils.PersonalNotesPolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
private fun NoteFormattingToolbar(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, borderColor: Color) {
    val colors = listOf("26A69A", "4285F4", "E5A000", "D65A78")
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        TextButton(onClick = { onValueChange(wrapNoteSelection(value, "**", "**")) }) { Text("B", fontWeight = FontWeight.Bold) }
        TextButton(onClick = { onValueChange(wrapNoteSelection(value, "_", "_")) }) { Text("I", fontStyle = FontStyle.Italic) }
        TextButton(onClick = { onValueChange(wrapNoteSelection(value, "__", "__")) }) { Text("U", textDecoration = TextDecoration.Underline) }
        TextButton(onClick = { onValueChange(prefixNoteLines(value, "# ")) }) { Text("H1") }
        TextButton(onClick = { onValueChange(prefixNoteLines(value, "## ")) }) { Text("H2") }
        TextButton(onClick = { onValueChange(addNoteBullets(value)) }) { Text("•  ${tr("قائمة", "List")}") }
        TextButton(onClick = { onValueChange(prefixNoteLines(value, "1. ")) }) { Text("1.") }
        TextButton(onClick = { onValueChange(prefixNoteLines(value, "☐ ")) }) { Text("☐") }
        TextButton(onClick = { onValueChange(prefixNoteLines(value, "> ")) }) { Text("❝") }
        colors.forEach { hex ->
            Box(Modifier.padding(top = 10.dp).size(24.dp)
                .background(Color(android.graphics.Color.parseColor("#$hex")), CircleShape)
                .border(2.dp, borderColor, CircleShape)
                .clickable { onValueChange(wrapNoteSelection(value, "[[#$hex]]", "[[/]]")) })
        }
    }
}

private fun wrapNoteSelection(value: TextFieldValue, prefix: String, suffix: String): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val selected = value.text.substring(start, end)
    val replacement = prefix + selected + suffix
    val next = value.text.replaceRange(start, end, replacement)
    val selection = if (start == end) TextRange(start + prefix.length) else TextRange(start, start + replacement.length)
    return TextFieldValue(next, selection)
}

private fun prefixNoteLines(value: TextFieldValue, prefix: String): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val lineStart = value.text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { it + 1 }
    val lineEnd = value.text.indexOf('\n', end).let { if (it < 0) value.text.length else it }
    val selected = value.text.substring(lineStart, lineEnd)
    val updated = selected.lines().joinToString("\n") { line -> if (line.startsWith(prefix)) line else prefix + line }
    val next = value.text.replaceRange(lineStart, lineEnd, updated)
    return TextFieldValue(next, TextRange(lineStart, (lineStart + updated.length).coerceAtMost(next.length)))
}

private fun addNoteBullets(value: TextFieldValue): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val lineStart = value.text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { it + 1 }
    val lineEnd = value.text.indexOf('\n', end).let { if (it < 0) value.text.length else it }
    val selected = value.text.substring(lineStart, lineEnd)
    val updated = selected.lines().joinToString("\n") { line -> if (line.trimStart().startsWith("• ")) line else "• $line" }
    val next = value.text.replaceRange(lineStart, lineEnd, updated)
    return TextFieldValue(next, TextRange(lineStart, (lineStart + updated.length).coerceAtMost(next.length)))
}

private fun notePreview(markup: String): AnnotatedString = buildAnnotatedString {
    val pattern = Regex(
        """(?m)^## ([^\\n]+)|^# ([^\\n]+)|^> ([^\\n]+)|\\*\\*(.+?)\\*\\*|__(.+?)__|_(.+?)_|\\[\\[#([0-9A-Fa-f]{6})\\]\\](.*?)\\[\\[/\\]\\]""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )
    var cursor = 0
    pattern.findAll(markup).forEach { match ->
        append(markup.substring(cursor, match.range.first))
        when {
            match.groups[1] != null -> withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)) { append(match.groupValues[1]) }
            match.groups[2] != null -> withStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)) { append(match.groupValues[2]) }
            match.groups[3] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color.Gray)) { append("❝ " + match.groupValues[3]) }
            match.groups[4] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[4]) }
            match.groups[5] != null -> withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(match.groupValues[5]) }
            match.groups[6] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(match.groupValues[6]) }
            else -> withStyle(SpanStyle(color = Color(android.graphics.Color.parseColor("#${match.groupValues[7]}")))) { append(match.groupValues[8]) }
        }
        cursor = match.range.last + 1
    }
    if (cursor < markup.length) append(markup.substring(cursor))
}

class NotesActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CREATE_NOTE = "com.bfbai.superhub.extra.CREATE_NOTE"
        const val EXTRA_VIEW_NOTE_ID = "com.bfbai.superhub.extra.VIEW_NOTE_ID"
        const val EXTRA_EDIT_NOTE_ID = "com.bfbai.superhub.extra.EDIT_NOTE_ID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeEngine.init(this)
        PersonalNotesRepository.init(this)
        setContent {
            AppRoot {
                PersonalNotesScreen(
                    onBack = { finish() },
                    startNewNote = intent.getBooleanExtra(EXTRA_CREATE_NOTE, false),
                    startViewNoteId = intent.getStringExtra(EXTRA_VIEW_NOTE_ID),
                    startEditNoteId = intent.getStringExtra(EXTRA_EDIT_NOTE_ID)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalNotesScreen(
    onBack: () -> Unit,
    startNewNote: Boolean = false,
    startViewNoteId: String? = null,
    startEditNoteId: String? = null
) {
    val context = LocalContext.current
    val notes by PersonalNotesRepository.notes.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<PersonalNote?>(null) }
    var creating by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var bodyField by remember { mutableStateOf(TextFieldValue("")) }
    var pendingDelete by remember { mutableStateOf<PersonalNote?>(null) }
    var pendingDeviceShare by remember { mutableStateOf<PersonalNote?>(null) }
    var undoNote by remember { mutableStateOf<PersonalNote?>(null) }
    var viewing by remember { mutableStateOf<PersonalNote?>(null) }
    var draftId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var formattingExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { PersonalNotesRepository.load() }
    LaunchedEffect(startNewNote) {
        if (startNewNote) {
            creating = true; editing = null; viewing = null
            draftId = UUID.randomUUID().toString()
            title = ""; bodyField = TextFieldValue("")
        }
    }
    LaunchedEffect(startViewNoteId, notes.isNotEmpty()) {
        if (startViewNoteId != null && notes.isNotEmpty()) viewing = notes.firstOrNull { it.id == startViewNoteId }
    }
    LaunchedEffect(startEditNoteId, notes.isNotEmpty()) {
        if (startEditNoteId != null && notes.isNotEmpty()) notes.firstOrNull { it.id == startEditNoteId }?.let { note ->
            editing = note; viewing = null; creating = false; draftId = note.id
            title = note.title; bodyField = TextFieldValue(note.body)
        }
    }

    suspend fun persistDraft(): Boolean {
        val current = editing ?: if (creating) PersonalNote(id = draftId) else null
        if (current == null || (title.isBlank() && bodyField.text.isBlank())) return true
        return PersonalNotesRepository.upsert(current.copy(title = title, body = bodyField.text))
    }

    LaunchedEffect(creating, editing?.id, title, bodyField.text) {
        if ((creating || editing != null) && (title.isNotBlank() || bodyField.text.isNotBlank())) {
            delay(550); persistDraft()
        }
    }

    BackHandler(enabled = viewing != null || editing != null || creating) {
        scope.launch {
            persistDraft()
            if (viewing != null) { viewing = null; onBack() }
            else { editing = null; creating = false }
        }
    }

    val filtered = remember(notes, query) { PersonalNotesPolicy.filterAndSort(notes, query) }

    if (pendingDeviceShare != null) {
        val noteToShare = pendingDeviceShare
        AlertDialog(
            onDismissRequest = { pendingDeviceShare = null },
            title = { Text(tr("مشاركة مع أجهزة HubSync", "Share with HubSync devices")) },
            text = { Text(tr("سيتم إرسال نسخة من هذه الملاحظة إلى الأجهزة المرتبطة والمفعّل عليها الاتصال. لن تُضاف إلى سجل الحافظة.", "A copy will be sent to paired HubSync devices with sync enabled. It will not be added to clipboard history.")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeviceShare = null
                    val item = noteToShare
                    if (item != null) {
                        val accepted = SyncManager.sendPersonalNote(item.title, item.body, item.createdAt, item.modifiedAt)
                        Toast.makeText(
                            context,
                            if (accepted) tr("بدأ إرسال الملاحظة للأجهزة المرتبطة", "Note queued for paired devices")
                            else tr("فعّل المزامنة وتأكد من ربط جهاز آخر أولًا", "Enable sync and pair another device first"),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }) { Text(tr("إرسال", "Send")) }
            },
            dismissButton = { TextButton(onClick = { pendingDeviceShare = null }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr("حذف الملاحظة؟", "Delete note?")) },
            text = { Text(tr("تقدر تسترجعها فورًا بعد الحذف.", "You can restore it immediately after deletion.")) },
            confirmButton = {
                TextButton(onClick = {
                    val item = pendingDelete
                    pendingDelete = null
                    if (item != null) scope.launch {
                        undoNote = PersonalNotesRepository.delete(item.id)
                        if (undoNote != null) {
                            val result = snackbar.showSnackbar(tr("تم حذف الملاحظة", "Note deleted"), tr("تراجع", "Undo"))
                            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                undoNote?.let { PersonalNotesRepository.restore(it) }
                            }
                            undoNote = null
                        }
                    }
                }) { Text(tr("حذف", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }

    if (viewing != null) {
        val note = viewing!!
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(note.title.ifBlank { tr("بدون عنوان", "Untitled") }) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                    actions = {
                        IconButton(onClick = {
                            title = note.title; bodyField = TextFieldValue(note.body)
                            editing = note; draftId = note.id; viewing = null
                        }) { Icon(Icons.Default.Edit, tr("تعديل", "Edit")) }
                    }
                )
            }
        ) { padding ->
            Card(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    Text(note.title.ifBlank { tr("بدون عنوان", "Untitled") }, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(notePreview(note.body), fontSize = 16.sp, lineHeight = 26.sp,
                        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.ContentOrLtr))
                }
            }
        }
        return
    }

    if (editing != null || creating) {
        val current = editing
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (creating) tr("ملاحظة جديدة", "New note") else tr("تعديل الملاحظة", "Edit note")) },
                    navigationIcon = { IconButton(onClick = {
                        scope.launch { persistDraft(); editing = null; creating = false }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                    actions = {
                        IconButton(onClick = {
                            if (title.isBlank() && bodyField.text.isBlank()) {
                                Toast.makeText(context, tr("اكتب عنوانًا أو محتوى أولًا", "Enter a title or note first"), Toast.LENGTH_SHORT).show()
                            } else scope.launch {
                                if (persistDraft()) { editing = null; creating = false }
                                else Toast.makeText(context, tr("تعذر حفظ الملاحظة", "Could not save note"), Toast.LENGTH_LONG).show()
                            }
                        }) { Text(tr("حفظ", "Save")) }
                    }
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).imePadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 7.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(tr("عنوان الملاحظة", "NOTE TITLE"), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(tr("اكتب عنوانًا واضحًا", "Give your note a clear title")) },
                            singleLine = true, shape = RoundedCornerShape(13.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.ContentOrLtr))
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 9.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(tr("محتوى الملاحظة", "NOTE BODY"), modifier = Modifier.weight(1f),
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Box {
                                TextButton(onClick = { formattingExpanded = true }) { Text(tr("تنسيق ▾", "Format ▾")) }
                                DropdownMenu(expanded = formattingExpanded, onDismissRequest = { formattingExpanded = false }) {
                                    NoteFormattingToolbar(value = bodyField, onValueChange = { bodyField = it },
                                        borderColor = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = bodyField, onValueChange = { bodyField = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                            placeholder = { Text(tr("اكتب أفكارك هنا…", "Write your thoughts here…")) },
                            minLines = 8, shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                textDirection = TextDirection.ContentOrLtr, lineHeight = 25.sp
                            )
                        )
                    }
                }
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(tr("ملاحظاتي", "My Notes")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(
                        enabled = notes.isNotEmpty(),
                        onClick = {
                            val payload = notes.joinToString("\n\n──────────\n\n") {
                                (it.title.ifBlank { tr("بدون عنوان", "Untitled") } + "\n" + it.body).trim()
                            }
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, tr("ملاحظاتي", "My Notes"))
                                putExtra(Intent.EXTRA_TEXT, payload)
                            }, tr("مشاركة الملاحظات", "Share notes")))
                        }
                    ) { Icon(Icons.Default.Share, tr("مشاركة الكل", "Share all")) }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                title = ""; bodyField = TextFieldValue(""); editing = null; viewing = null; draftId = UUID.randomUUID().toString(); creating = true
            }) { Icon(Icons.Default.NoteAdd, tr("ملاحظة جديدة", "New note")) }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr("ابحث في الملاحظات", "Search notes")) },
                leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            if (filtered.isEmpty()) {
                Text(
                    if (notes.isEmpty()) tr("لسه مفيش ملاحظات. ابدأ بملاحظة جديدة.", "No notes yet. Create your first note.")
                    else tr("لا توجد نتائج مطابقة.", "No matching notes."),
                    modifier = Modifier.padding(vertical = 24.dp), fontSize = 15.sp
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                .clickable { title = note.title; bodyField = TextFieldValue(note.body); editing = note },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 7.dp)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(note.title.ifBlank { tr("بدون عنوان", "Untitled") }, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { pendingDeviceShare = note }) {
                                        Icon(Icons.Default.Devices, tr("مشاركة مع أجهزة HubSync", "Share with HubSync devices"))
                                    }
                                    IconButton(onClick = {
                                        val text = (note.title + "\n\n" + note.body).trim()
                                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, note.title.ifBlank { tr("ملاحظة من HubSync", "HubSync note") })
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }, tr("مشاركة الملاحظة", "Share note")))
                                    }) { Icon(Icons.Default.Share, tr("مشاركة", "Share")) }
                                    IconButton(onClick = { pendingDelete = note }) { Icon(Icons.Default.Delete, tr("حذف", "Delete")) }
                                }
                                Text(notePreview(note.body), maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    tr("إنشاء: ", "Created: ") +
                                        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(note.createdAt)) +
                                        "  •  " + tr("آخر تعديل: ", "Edited: ") +
                                        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(note.modifiedAt)),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
