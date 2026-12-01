package com.nova.os.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.os.data.AppInfo
import com.nova.os.data.Task
import com.nova.os.search.Calc
import com.nova.os.search.Candidate
import com.nova.os.search.Kind
import com.nova.os.search.SearchEngine

/**
 * Full-screen universal search: apps, open tasks, inline calculator, "add task" and web fallback.
 * Self-contained: the host passes data in and handles the actions.
 */
@Composable
fun UniversalSearch(
    apps: List<AppInfo>,
    tasks: List<Task>,
    recentPackages: List<String>,
    accent: Color,
    onLaunch: (AppInfo) -> Unit,
    onAddTask: (String) -> Unit,
    onSearchWeb: (String) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { focus.requestFocus() }

    val appByPkg = remember(apps) { apps.associateBy { it.packageName } }
    val openTasks = remember(tasks) { tasks.filter { !it.done } }

    val candidates = remember(apps, openTasks, recentPackages) {
        val recentRank = recentPackages.withIndex().associate { (i, p) -> p to (recentPackages.size - i) }
        apps.map { Candidate(it.label, it.packageName, Kind.App, boost = recentRank[it.packageName] ?: 0) } +
            openTasks.map { Candidate(it.title, it.id.toString(), Kind.Task) }
    }
    val hits = remember(query, candidates) { SearchEngine.rank(query, candidates) }
    val calc = remember(query) { Calc.eval(query)?.let { Calc.format(it) } }
    val recents = remember(recentPackages, appByPkg) { recentPackages.mapNotNull { appByPkg[it] }.take(8) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE60A0C12))
            .clickable(onClick = onClose),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clickable(enabled = false) {},
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x22FFFFFF))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                if (query.isEmpty()) {
                    Text("Search apps, tasks, or calculate", color = Color(0x88FFFFFF), fontSize = 17.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        val top = hits.firstOrNull()
                        val app = top?.takeIf { it.candidate.kind == Kind.App }?.let { appByPkg[it.candidate.key] }
                        if (app != null) { onLaunch(app); onClose() }
                        else if (query.isNotBlank()) { onSearchWeb(query.trim()); onClose() }
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }

            LazyColumn(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (query.isBlank()) {
                    if (recents.isNotEmpty()) {
                        item { SectionLabel("Recent") }
                        items(recents, key = { "r:" + it.packageName }) { app ->
                            AppRow(app) { onLaunch(app); onClose() }
                        }
                    }
                } else {
                    if (calc != null) {
                        item {
                            ActionRow(label = "= $calc", hint = "Tap to copy", accent = accent) {
                                clipboard.setText(AnnotatedString(calc))
                                onClose()
                            }
                        }
                    }
                    val appHits = hits.filter { it.candidate.kind == Kind.App }
                    val taskHits = hits.filter { it.candidate.kind == Kind.Task }
                    if (appHits.isNotEmpty()) {
                        item { SectionLabel("Apps") }
                        items(appHits, key = { "a:" + it.candidate.key }) { h ->
                            appByPkg[h.candidate.key]?.let { app -> AppRow(app) { onLaunch(app); onClose() } }
                        }
                    }
                    if (taskHits.isNotEmpty()) {
                        item { SectionLabel("Open tasks") }
                        items(taskHits, key = { "t:" + it.candidate.key }) { h ->
                            ActionRow(label = h.candidate.label, hint = "Task", accent = accent) { onClose() }
                        }
                    }
                    item { SectionLabel("Actions") }
                    item {
                        ActionRow(label = "Add task: ${query.trim()}", hint = "Create", accent = accent) {
                            onAddTask(query.trim()); onClose()
                        }
                    }
                    item {
                        ActionRow(label = "Search the web for \"${query.trim()}\"", hint = "Web", accent = accent) {
                            onSearchWeb(query.trim()); onClose()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = Color(0x99FFFFFF),
        fontSize = 11.sp,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun AppRow(app: AppInfo, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
        Text(app.label, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun ActionRow(label: String, hint: String, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x14FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(hint, color = accent, fontSize = 12.sp, modifier = Modifier.padding(start = 12.dp))
    }
}
