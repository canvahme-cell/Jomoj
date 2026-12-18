package com.jomoj.app.ui.picker

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jomoj.app.R
import com.jomoj.app.data.Clone
import com.jomoj.app.engine.InstalledApp
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.components.Pill
import com.jomoj.app.ui.components.SectionLabel
import com.jomoj.app.ui.theme.Jomoj

/** Apps commonly used with multiple accounts float to the top. */
private val Popular = listOf(
    "com.whatsapp", "com.whatsapp.w4b", "com.facebook.katana", "com.facebook.orca", "com.facebook.lite",
    "com.facebook.mlite", "com.instagram.android", "org.telegram.messenger", "com.imo.android.imoim",
    "com.viber.voip", "com.zhiliaoapp.musically", "com.google.android.youtube",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(vm: JomojViewModel, snackbar: SnackbarHostState, onBack: () -> Unit, onCreated: (Clone) -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.pick_app), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.pick_app_body), style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        AppList(vm, Modifier.padding(padding), onPick = { app -> vm.createClone(app) { it?.let(onCreated) } })
    }
    CloningDialog(vm)
}

@Composable
fun CloningDialog(vm: JomojViewModel) {
    val cloning by vm.cloning.collectAsStateWithLifecycle()
    cloning?.let { label ->
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            icon = { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.cloning)) },
            text = { Text(stringResource(R.string.cloning_body, label), color = Jomoj.colors.muted) },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
fun AppList(vm: JomojViewModel, modifier: Modifier = Modifier, header: (@Composable () -> Unit)? = null, onPick: (InstalledApp) -> Unit) {
    LaunchedEffect(Unit) { vm.loadApps() }
    val apps by vm.apps.collectAsStateWithLifecycle()
    val clones by vm.clones.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val counts = remember(clones) { clones.groupingBy { it.packageName }.eachCount() }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_apps)) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = Jomoj.colors.line,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val filtered = list.filter { query.isBlank() || it.label.contains(query, true) || it.packageName.contains(query, true) }
        val popular = filtered.filter { it.packageName in Popular }.sortedBy { Popular.indexOf(it.packageName) }
        val user = filtered.filter { it.packageName !in Popular && !it.isSystem }
        val system = filtered.filter { it.packageName !in Popular && it.isSystem }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (header != null) item { header() }
            if (popular.isNotEmpty()) {
                item { SectionLabel("★") }
                items(popular, key = { "p" + it.packageName }) { AppRow(it, counts[it.packageName] ?: 0) { onPick(it) } }
            }
            if (user.isNotEmpty()) {
                if (popular.isNotEmpty()) item { Spacer(Modifier.size(8.dp)) }
                items(user, key = { "u" + it.packageName }) { AppRow(it, counts[it.packageName] ?: 0) { onPick(it) } }
            }
            if (system.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.system_apps)) }
                items(system, key = { "s" + it.packageName }) { AppRow(it, counts[it.packageName] ?: 0) { onPick(it) } }
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, cloneCount: Int, onClick: () -> Unit) {
    val bmp = remember(app.packageName) { app.icon.toBitmap(120, 120).asImageBitmap() }
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(bmp, null, Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (cloneCount > 0) { Pill(stringResource(R.string.already_cloned, cloneCount)); Spacer(Modifier.width(8.dp)) }
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).then(Modifier), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, stringResource(R.string.new_clone), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
