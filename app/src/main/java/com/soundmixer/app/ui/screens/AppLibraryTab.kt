package com.soundmixer.app.ui.screens

import android.graphics.drawable.Drawable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.soundmixer.app.R
import com.soundmixer.app.ui.MixerUiState
import com.soundmixer.app.ui.components.LibraryAppRow

@Composable
fun AppLibraryTab(
    uiState: MixerUiState,
    loadIcon: suspend (String) -> Drawable?,
    loadAccentColor: suspend (String) -> Int?,
    onSearchQueryChanged: (String) -> Unit,
    onToggleOnlyCustomized: () -> Unit,
    onToggleShowSystemApps: () -> Unit,
    onPreviewAppVolume: (String, Int, Int) -> Unit,
    onCommitAppVolume: (String, Int, Int) -> Unit,
    onToggleMute: (String, Int) -> Unit,
    onSetIgnoreAudioFocus: (String, String, Boolean) -> Unit,
    onToggleDynamicsFallback: (String, Int) -> Unit,
    onSetAppSliderStyleRef: (String, String?) -> Unit,
    onOpenCustomStudio: () -> Unit,
    onResetSingleApp: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = { Text(stringResource(R.string.search_apps_hint)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(imageVector = Icons.Rounded.Clear, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilterChip(
                    selected = uiState.onlyCustomized,
                    onClick = onToggleOnlyCustomized,
                    label = {
                        Text(stringResource(R.string.filter_customized_only, uiState.customizedCount))
                    },
                )
                FilterChip(
                    selected = uiState.showSystemApps,
                    onClick = onToggleShowSystemApps,
                    label = {
                        Text(stringResource(R.string.filter_show_system))
                    },
                )
            }
        }

        when {
            uiState.isLoadingApps -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.loading_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            uiState.libraryApps.isEmpty() -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(
                        text = stringResource(R.string.empty_library_search),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = uiState.libraryApps,
                        key = { it.packageName },
                    ) { app ->
                        LibraryAppRow(
                            item = app,
                            shizukuReady = uiState.shizukuStatus.isReady,
                            customSkins = uiState.customSkins,
                            overlayAppearance = uiState.overlayAppearance,
                            loadIcon = loadIcon,
                            loadAccentColor = loadAccentColor,
                            onPreviewVolume = { percent ->
                                onPreviewAppVolume(app.packageName, app.uid, percent)
                            },
                            onCommitVolume = { percent ->
                                onCommitAppVolume(app.packageName, app.uid, percent)
                            },
                            onToggleMute = { onToggleMute(app.packageName, app.uid) },
                            onToggleIgnoreAudioFocus = { ignore ->
                                onSetIgnoreAudioFocus(app.packageName, app.label, ignore)
                            },
                            onToggleDynamicsFallback = {
                                onToggleDynamicsFallback(app.packageName, app.uid)
                            },
                            onSetSliderStyleRef = { ref ->
                                onSetAppSliderStyleRef(app.packageName, ref)
                            },
                            onOpenCustomStudio = onOpenCustomStudio,
                            onResetApp = { onResetSingleApp(app.packageName, app.uid) },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    item(key = "library_bottom_spacer") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
