package com.mehmetmetintekin.gorevlialarm.ring.missions

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette
import kotlin.random.Random
import kotlinx.coroutines.delay

private data class MemoryConfig(val gridSize: Int, val targetCount: Int, val rounds: Int)

private fun configFor(difficulty: Difficulty): MemoryConfig = when (difficulty) {
    Difficulty.EASY -> MemoryConfig(gridSize = 3, targetCount = 3, rounds = 1)
    Difficulty.MEDIUM -> MemoryConfig(gridSize = 4, targetCount = 4, rounds = 2)
    Difficulty.HARD -> MemoryConfig(gridSize = 4, targetCount = 6, rounds = 3)
}

@Composable
fun MemoryMission(
    alarmKey: Int,
    difficulty: Difficulty,
    gridSide: Dp,
    onAnswer: (Boolean) -> Unit,
    onSuccess: () -> Unit,
) {
    val config = remember { configFor(difficulty) }
    // Seed + round + patternKey survive rotation/process death; the pattern re-derives
    // deterministically, and the reveal phase simply replays after recreation.
    val seed = rememberSaveable(alarmKey, key = "memory_seed") { Random.nextLong() }
    var round by rememberSaveable(alarmKey, key = "memory_round") { mutableIntStateOf(1) }
    var patternKey by rememberSaveable(alarmKey, key = "memory_pattern") { mutableIntStateOf(0) }
    val pattern = remember(seed, patternKey) {
        (0 until config.gridSize * config.gridSize)
            .shuffled(Random(seed + patternKey))
            .take(config.targetCount)
            .toSet()
    }
    var showing by remember(patternKey) { mutableStateOf(true) }
    var found by remember(patternKey) { mutableStateOf(setOf<Int>()) }
    var missed by rememberSaveable(alarmKey, key = "memory_missed") { mutableStateOf(false) }

    LaunchedEffect(patternKey) {
        showing = true
        delay(1_800)
        showing = false
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.memory_round, round, config.rounds),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(
                when {
                    !showing -> R.string.memory_repeat
                    missed -> R.string.memory_missed
                    else -> R.string.memory_watch
                }
            ),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier.width(gridSide),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(config.gridSize) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(config.gridSize) { col ->
                        val index = row * config.gridSize + col
                        val highlighted = (showing && index in pattern) || index in found
                        val cell = stringResource(R.string.memory_cell, row + 1, col + 1)
                        val state = stringResource(if (highlighted) R.string.memory_cell_on else R.string.memory_cell_off)
                        val colour by animateColorAsState(
                            if (highlighted) Palette.Coral else MaterialTheme.colorScheme.secondaryContainer,
                            label = "cell",
                        )
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .semantics {
                                    contentDescription = cell
                                    stateDescription = state
                                }
                                .clip(MaterialTheme.shapes.medium)
                                .background(colour)
                                .clickable(enabled = !showing && index !in found) {
                                    if (index in pattern) {
                                        val newFound = found + index
                                        found = newFound
                                        if (newFound.size == config.targetCount) {
                                            if (round >= config.rounds) {
                                                onSuccess()
                                            } else {
                                                missed = false
                                                onAnswer(true)
                                                round += 1
                                                patternKey += 1
                                            }
                                        }
                                    } else {
                                        // Wrong cell: this round restarts with a fresh pattern.
                                        missed = true
                                        onAnswer(false)
                                        patternKey += 1
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}
