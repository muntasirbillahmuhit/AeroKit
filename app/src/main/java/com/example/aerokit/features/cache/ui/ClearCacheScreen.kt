package com.example.aerokit.features.cache.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.R
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.features.cache.data.CacheAnalysisRepository
import com.example.aerokit.ui.components.*
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.screens.ToolScreenScaffold
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.text.DateFormat
import java.util.Date

private fun size(bytes: Long) = StorageRepository.formatBytes(bytes)

@Composable
fun ClearCacheScreen(
    onBackClick: () -> Unit,
    viewModel: GuidedCleanViewModel = viewModel()
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onReturn(context)
                viewModel.load(context)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.stage) { viewModel.load(context) }

    val goBack = {
        when (state.stage) {
            CleanStage.OVERVIEW -> onBackClick()
            CleanStage.GUIDE -> viewModel.stop()
            else -> viewModel.show(CleanStage.OVERVIEW)
        }
    }
    BackHandler(enabled = state.stage != CleanStage.OVERVIEW) { goBack() }

    Column(Modifier.fillMaxSize()) {
        ToolScreenScaffold(
            title = stringResource(R.string.clear_cache_title),
            subtitle = stringResource(R.string.clear_cache_subtitle),
            tool = AeroTool.CLEAR_CACHE,
            onBackClick = { goBack() },
            modifier = Modifier.weight(1f)
        ) {
            state.error?.let { msg -> item { Text(msg, color = palette.accent) } }

            when (state.stage) {
                CleanStage.OVERVIEW -> {
                    item {
                        Column {
                            Text(
                                stringResource(R.string.clear_cache_found_header, state.apps.size),
                                color = palette.textSecondary
                            )
                            Text(
                                if (state.loading) stringResource(R.string.clear_cache_scanning) else size(state.totalBytes),
                                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            TextButton(onClick = { viewModel.show(CleanStage.HISTORY) }) {
                                Text(stringResource(R.string.action_history), color = palette.accent)
                            }
                        }
                    }
                    if (!state.loading && !state.hasUsageAccess) item {
                        Column {
                            Text(
                                stringResource(R.string.clear_cache_usage_access_hint),
                                color = palette.textSecondary
                            )
                            AeroSecondaryButton(onClick = {
                                runCatching {
                                    context.startActivity(CacheAnalysisRepository.buildUsageAccessIntent())
                                }
                            }) { Text(stringResource(R.string.clear_cache_grant_access)) }
                        }
                    }
                    items(state.apps, key = { it.packageName }) { app ->
                        AeroCard(cornerRadius = 16.dp, contentPadding = PaddingValues(0.dp)) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .toggleable(app.isSelected, role = Role.Checkbox) {
                                        viewModel.toggle(app.packageName)
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = app.isSelected, onCheckedChange = null)
                                Spacer(Modifier.width(12.dp))
                                Text(app.appName, Modifier.weight(1f), color = palette.textPrimary)
                                Text(size(app.cacheBytes ?: 0L), color = palette.textSecondary)
                            }
                        }
                    }
                }

                CleanStage.GUIDE -> state.current?.let { app ->
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "APP ${state.index + 1} OF ${state.queue.size}",
                                color = palette.textSecondary
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (state.queue.isNotEmpty()) state.index.toFloat() / state.queue.size else 0f
                                },
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.accent
                            )
                            Text(
                                app.appName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary
                            )
                            Text("${size(app.cacheBytes ?: 0L)} of cache", color = palette.textSecondary)
                            if (app.isSelfApp) {
                                Text(stringResource(R.string.clear_cache_self_hint), color = palette.textPrimary)
                            } else {
                                listOf(
                                    stringResource(R.string.clear_cache_step_1),
                                    stringResource(R.string.clear_cache_step_2),
                                    stringResource(R.string.clear_cache_step_3)
                                ).forEachIndexed { i, step ->
                                    AeroCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                                        Text("${i + 1}.  $step", color = palette.textPrimary)
                                    }
                                }
                                Text(
                                    stringResource(R.string.clear_cache_warning_storage),
                                    color = palette.textSecondary
                                )
                            }
                            if (state.unchanged) {
                                Text(stringResource(R.string.clear_cache_unchanged), color = palette.accent)
                            }
                        }
                    }
                }

                CleanStage.RESULT -> {
                    item {
                        Column {
                            Text(
                                size(state.freedBytes),
                                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Text(stringResource(R.string.clear_cache_freed_label), color = palette.textSecondary)
                        }
                    }
                    items(state.outcomes, key = { it.packageName }) { o ->
                        AeroCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                "${o.appName} · ${o.status.label} · ${size(o.estimatedFreedBytes)}",
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                CleanStage.HISTORY -> {
                    if (sessions.isEmpty()) item {
                        Text(stringResource(R.string.clear_cache_no_history), color = palette.textSecondary)
                    }
                    items(sessions, key = { it.session.id }) { entry ->
                        val s = entry.session
                        AeroCard(cornerRadius = 16.dp, contentPadding = PaddingValues(16.dp)) {
                            Text(
                                DateFormat.getDateTimeInstance().format(Date(s.startTimeMillis)) +
                                    "\n${s.succeededApps}/${s.totalApps} cleared · ${size(s.estimatedRecoveredBytes)}",
                                color = palette.textPrimary
                            )
                        }
                    }
                    if (sessions.isNotEmpty()) item {
                        TextButton(onClick = viewModel::clearHistory) {
                            Text(stringResource(R.string.clear_cache_clear_history), color = palette.accent)
                        }
                    }
                }
            }
        }

        // Fixed bottom action bar
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state.stage) {
                CleanStage.OVERVIEW -> AeroPrimaryButton(
                    onClick = viewModel::start,
                    enabled = !state.loading && state.selected.isNotEmpty(),
                    useAccent = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            R.string.clear_cache_clean_action,
                            state.selected.size,
                            size(state.selectedBytes)
                        )
                    )
                }

                CleanStage.GUIDE -> {
                    AeroPrimaryButton(
                        onClick = { viewModel.openCurrent(context) },
                        enabled = !state.busy,
                        useAccent = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when {
                                state.busy -> stringResource(R.string.clear_cache_checking)
                                state.current?.isSelfApp == true -> stringResource(R.string.clear_cache_clear_now)
                                else -> stringResource(R.string.clear_cache_open_settings)
                            }
                        )
                    }
                    AeroSecondaryButton(
                        onClick = viewModel::skip,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.clear_cache_skip)) }
                    TextButton(
                        onClick = viewModel::stop,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.clear_cache_stop), color = palette.textSecondary) }
                }

                CleanStage.RESULT -> AeroPrimaryButton(
                    onClick = { viewModel.show(CleanStage.OVERVIEW) },
                    useAccent = true,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.action_finish)) }

                CleanStage.HISTORY -> Unit
            }
        }
    }
}
