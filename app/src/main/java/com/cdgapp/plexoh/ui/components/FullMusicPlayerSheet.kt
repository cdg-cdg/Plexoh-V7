package com.cdgapp.plexoh.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cdgapp.plexoh.data.playback.MusicPlaybackController
import com.cdgapp.plexoh.data.playback.MusicPlaybackState
import com.cdgapp.plexoh.data.playback.PlexohRepeatMode
import com.cdgapp.plexoh.ui.theme.PlexohColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullMusicPlayerSheet(
    state: MusicPlaybackState,
    controller: MusicPlaybackController,
    onDismiss: () -> Unit
) {
    val track = state.currentTrack ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val eqState by controller.audioEffectsManager.state.collectAsStateWithLifecycle()
    var showTimerMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PlexohColors.Background,
        contentColor = PlexohColors.TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("full_player_collapse_button")
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimizar")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (state.sourceKind == com.cdgapp.plexoh.data.playback.MusicPlaybackSourceKind.YOUTUBE_HUB_AUDIO) {
                                "Plexoh Audio · ${state.sourceKind.label}"
                            } else {
                                "Plexoh Music · ${state.sourceKind.label}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pista ${state.currentIndex + 1} de ${state.queue.size.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlexohColors.TextSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Surface(
                                onClick = { showSpeedMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = PlexohColors.SurfaceCard,
                                border = BorderStroke(1.dp, PlexohColors.BorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Speed,
                                        contentDescription = "Velocidad",
                                        tint = PlexohColors.ElectricCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${state.playbackSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlexohColors.TextPrimary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false }
                            ) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f).forEach { speed ->
                                    DropdownMenuItem(
                                        text = { Text("${speed}x") },
                                        onClick = {
                                            controller.setPlaybackSpeed(speed)
                                            showSpeedMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Box {
                            Surface(
                                onClick = { showTimerMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (state.sleepTimerRemainingSeconds != null) {
                                    PlexohColors.ElectricCyanContainer
                                } else {
                                    PlexohColors.SurfaceCard
                                },
                                border = BorderStroke(1.dp, PlexohColors.BorderSubtle),
                                modifier = Modifier.testTag("full_player_sleep_timer_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Timer,
                                        contentDescription = "Temporizador",
                                        tint = if (state.sleepTimerRemainingSeconds != null) {
                                            PlexohColors.ElectricCyan
                                        } else {
                                            PlexohColors.TextSecondary
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val label = state.sleepTimerRemainingSeconds?.let { sec ->
                                        "%d:%02d".format(sec / 60, sec % 60)
                                    } ?: "Temporizador"
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlexohColors.TextPrimary
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showTimerMenu,
                                onDismissRequest = { showTimerMenu = false }
                            ) {
                                listOf(0 to "Desactivar", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min").forEach { (mins, text) ->
                                    DropdownMenuItem(
                                        text = { Text(text) },
                                        onClick = {
                                            controller.setSleepTimer(mins)
                                            showTimerMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    PlexohColors.ElectricCyanContainer.copy(alpha = 0.5f),
                                    PlexohColors.SurfaceCard
                                )
                            )
                        )
                        .border(1.dp, PlexohColors.BorderSubtle, RoundedCornerShape(24.dp))
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(216.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(216.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(PlexohColors.SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = PlexohColors.ElectricCyan,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.authorOrSite,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlexohColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        state.technicalSummaryLabel?.let { techSummary ->
                            Text(
                                text = techSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = PlexohColors.ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = { showEqualizer = !showEqualizer },
                        shape = RoundedCornerShape(12.dp),
                        color = if (showEqualizer || eqState.enabled) {
                            PlexohColors.ElectricCyanContainer
                        } else {
                            PlexohColors.SurfaceCard
                        },
                        border = BorderStroke(
                            1.dp,
                            if (showEqualizer || eqState.enabled) PlexohColors.ElectricCyan else PlexohColors.BorderSubtle
                        ),
                        modifier = Modifier.testTag("full_player_equalizer_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = "Ecualizador",
                                tint = if (showEqualizer || eqState.enabled) {
                                    PlexohColors.ElectricCyan
                                } else {
                                    PlexohColors.TextSecondary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "EQ",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (showEqualizer || eqState.enabled) {
                                    PlexohColors.ElectricCyan
                                } else {
                                    PlexohColors.TextPrimary
                                }
                            )
                        }
                    }
                }
            }

            item {
                FullMusicSeekBar(
                    controller = controller,
                    trackUrl = track.sourceUrl
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = controller::toggleShuffle,
                        modifier = Modifier.testTag("full_player_shuffle_button")
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Aleatorio",
                            tint = if (state.shuffleEnabled) PlexohColors.ElectricCyan else PlexohColors.TextSecondary
                        )
                    }
                    IconButton(onClick = { controller.seekRelative(-10_000L) }) {
                        Icon(
                            Icons.Rounded.Replay10,
                            contentDescription = "Retroceder 10 segundos",
                            tint = PlexohColors.TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(
                        onClick = controller::playPrevious,
                        modifier = Modifier.testTag("full_player_prev_button")
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Anterior",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Surface(
                        onClick = controller::togglePlayback,
                        shape = CircleShape,
                        color = PlexohColors.ElectricCyan,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("full_player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                                tint = PlexohColors.OnCyan,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = controller::playNext,
                        modifier = Modifier.testTag("full_player_next_button")
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Siguiente",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    IconButton(onClick = { controller.seekRelative(10_000L) }) {
                        Icon(
                            Icons.Rounded.Forward10,
                            contentDescription = "Adelantar 10 segundos",
                            tint = PlexohColors.TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    IconButton(
                        onClick = controller::cycleRepeatMode,
                        modifier = Modifier.testTag("full_player_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (state.repeatMode == PlexohRepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = state.repeatMode.label,
                            tint = if (state.repeatMode != PlexohRepeatMode.OFF) {
                                PlexohColors.ElectricCyan
                            } else {
                                PlexohColors.TextSecondary
                            }
                        )
                    }
                }
            }

            item {
                AnimatedVisibility(visible = showEqualizer) {
                    PlexohEqualizerPanel(
                        state = eqState,
                        manager = controller.audioEffectsManager
                    )
                }
            }

            item {
                HorizontalDivider(color = PlexohColors.BorderSubtle)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A continuación (${state.queue.size} pistas)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PlexohColors.ElectricCyan
                )
            }

            itemsIndexed(
                items = state.queue,
                key = { idx, item -> "${idx}_${item.sourceUrl}" }
            ) { index, queueItem ->
                val isCurrent = index == state.currentIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCurrent) PlexohColors.ElectricCyanContainer else PlexohColors.SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (isCurrent) PlexohColors.ElectricCyan else PlexohColors.BorderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { controller.playIndexFromQueue(index) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = queueItem.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = queueItem.title,
                                color = PlexohColors.TextPrimary,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = queueItem.authorOrSite,
                                style = MaterialTheme.typography.labelSmall,
                                color = PlexohColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (index > 0) {
                            IconButton(
                                onClick = { controller.moveQueueItem(index, index - 1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Subir en cola",
                                    tint = PlexohColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (index < state.queue.lastIndex) {
                            IconButton(
                                onClick = { controller.moveQueueItem(index, index + 1) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Bajar en cola",
                                    tint = PlexohColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { controller.removeFromQueue(index) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Quitar de cola",
                                tint = PlexohColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullMusicSeekBar(
    controller: MusicPlaybackController,
    trackUrl: String
) {
    val progressPair by remember(controller) {
        controller.state
            .map { it.positionMillis to it.durationMillis }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = controller.state.value.let { it.positionMillis to it.durationMillis }
    )
    val (positionMillis, durationMillis) = progressPair
    var pendingSeek by remember(trackUrl) { mutableFloatStateOf(-1f) }
    val total = durationMillis.coerceAtLeast(1L)
    val seekValue = if (pendingSeek >= 0f) pendingSeek else positionMillis.toFloat() / total

    Column {
        Slider(
            value = seekValue.coerceIn(0f, 1f),
            onValueChange = { pendingSeek = it },
            onValueChangeFinished = {
                controller.seekTo((pendingSeek * total).toLong())
                pendingSeek = -1f
            },
            colors = SliderDefaults.colors(
                thumbColor = PlexohColors.ElectricCyan,
                activeTrackColor = PlexohColors.ElectricCyan,
                inactiveTrackColor = PlexohColors.SurfaceElevated
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                formatPlaybackTime(positionMillis),
                style = MaterialTheme.typography.labelSmall,
                color = PlexohColors.TextSecondary
            )
            Text(
                formatPlaybackTime(durationMillis),
                style = MaterialTheme.typography.labelSmall,
                color = PlexohColors.TextSecondary
            )
        }
    }
}

private fun formatPlaybackTime(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
