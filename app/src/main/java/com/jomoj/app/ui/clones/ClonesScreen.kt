package com.jomoj.app.ui.clones

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jomoj.app.R
import com.jomoj.app.data.Clone
import com.jomoj.app.data.NotificationMode
import com.jomoj.app.ui.JomojViewModel
import com.jomoj.app.ui.LocalAuthGate
import com.jomoj.app.ui.components.CloneIcon
import com.jomoj.app.ui.theme.Jomoj

@Composable
fun ClonesScreen(vm: JomojViewModel, onNewClone: () -> Unit, onOpenDetail: (Long) -> Unit) {
    val all by vm.clones.collectAsStateWithLifecycle()
    val gate = LocalAuthGate.current
    val visible = all.filter { !it.inVault }
    val labels = remember(visible) { visible.map { it.packageName }.distinct().associateWith { vm.engine.appLabel(it) } }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = visible.filter { filter == null || it.packageName == filter }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Header() }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroCard(total = all.size, hidden = all.count { it.inVault }, muted = all.count { it.muted })
            }
            if (labels.size > 1) item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                    item { Chip(stringResource(R.string.filter_all), filter == null) { filter = null } }
                    items(labels.entries.toList()) { (pkg, label) -> Chip(label, filter == pkg) { filter = pkg } }
                }
            }
            if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyState() }
            items(shown, key = { it.id }) { clone ->
                CloneCard(
                    clone = clone,
                    appLabel = labels[clone.packageName] ?: clone.packageName,
                    onOpen = { if (clone.locked) gate.require { vm.launch(clone) } else vm.launch(clone) },
                    onMore = { onOpenDetail(clone.id) },
                )
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNewClone,
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(stringResource(R.string.new_clone), style = MaterialTheme.typography.titleSmall) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Layers, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun HeroCard(total: Int, hidden: Int, muted: Int) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Jomoj.colors.hero).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.active_clones), color = Jomoj.colors.onHeroMuted, style = MaterialTheme.typography.bodyMedium)
            Text("$total", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.clones_summary, hidden, muted), color = Jomoj.colors.onHeroMuted, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(stringResource(R.string.unlimited), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.no_limit), color = Jomoj.colors.onHeroMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Jomoj.colors.pill,
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            labelColor = Jomoj.colors.muted,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = Jomoj.colors.line, selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloneCard(clone: Clone, appLabel: String, onOpen: () -> Unit, onMore: () -> Unit) {
    Column(
        Modifier.clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, Jomoj.colors.line, MaterialTheme.shapes.large)
            .combinedClickable(onClick = onOpen, onLongClick = onMore)
            .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            CloneIcon(clone.packageName, clone.number, Color(clone.badgeColor))
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.clone_settings), tint = Jomoj.colors.muted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(clone.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(appLabel, style = MaterialTheme.typography.bodySmall, color = Jomoj.colors.muted, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (clone.muted || clone.notificationMode == NotificationMode.NONE) {
                Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.NotificationsOff, null, tint = Jomoj.colors.muted, modifier = Modifier.size(14.dp))
            }
            if (clone.locked) {
                Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.Lock, null, tint = Jomoj.colors.muted, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(Jomoj.colors.pill), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Layers, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.empty_body), style = MaterialTheme.typography.bodyMedium, color = Jomoj.colors.muted, textAlign = TextAlign.Center)
    }
}
