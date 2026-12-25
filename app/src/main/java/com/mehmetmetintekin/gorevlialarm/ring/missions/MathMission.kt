package com.mehmetmetintekin.gorevlialarm.ring.missions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import kotlin.random.Random

private data class MathProblem(val text: String, val answer: Int)

/** Answers are always positive: the key pad has no minus. */
private fun generateProblem(difficulty: Difficulty, random: Random): MathProblem =
    when (difficulty) {
        Difficulty.EASY -> {
            val a = random.nextInt(11, 50)
            val b = random.nextInt(11, 50)
            MathProblem("$a + $b", a + b)
        }
        Difficulty.MEDIUM -> {
            val a = random.nextInt(4, 13)
            val b = random.nextInt(5, 20)
            val c = random.nextInt(10, 100)
            MathProblem("$a × $b + $c", a * b + c)
        }
        Difficulty.HARD -> {
            val a = random.nextInt(12, 30)
            val b = random.nextInt(13, 40)
            val c = random.nextInt(100, a * b) // a*b ≥ 156 > 100, so the answer stays ≥ 1
            MathProblem("$a × $b − $c", a * b - c)
        }
    }

private fun requiredSolves(difficulty: Difficulty): Int = when (difficulty) {
    Difficulty.EASY -> 1
    Difficulty.MEDIUM -> 2
    Difficulty.HARD -> 3
}

private const val MAX_DIGITS = 5 // the largest answer has four

@Composable
fun MathMission(alarmKey: Int, difficulty: Difficulty, low: Boolean, onSuccess: () -> Unit) {
    // Seed + solved-count survive rotation/process death; the current problem re-derives
    // deterministically from them, so progress is never lost mid-mission.
    val seed = rememberSaveable(alarmKey) { Random.nextLong() }
    val total = remember { requiredSolves(difficulty) }
    var solved by rememberSaveable(alarmKey) { mutableIntStateOf(0) }
    val problem = remember(seed, solved) { generateProblem(difficulty, Random(seed + solved)) }
    var input by rememberSaveable(alarmKey) { mutableStateOf("") }
    var isError by rememberSaveable(alarmKey) { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.math_progress, solved + 1, total),
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(if (low) 4.dp else 12.dp))
        Text(
            text = "${problem.text} = ${input.ifEmpty { "?" }}",
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        // Always takes its line, so a wrong answer does not move the keys under the finger.
        Text(
            text = if (isError) stringResource(R.string.math_wrong_answer) else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
        Spacer(Modifier.height(if (low) 4.dp else 12.dp))
        DigitPad(
            keyHeight = if (low) 48.dp else 60.dp,
            canCheck = input.isNotEmpty(),
            onDigit = {
                isError = false
                if (input.length < MAX_DIGITS) input += it
            },
            onErase = { input = input.dropLast(1) },
            onCheck = {
                if (input.toInt() != problem.answer) {
                    isError = true
                } else if (solved + 1 >= total) {
                    onSuccess()
                } else {
                    solved += 1
                }
                input = ""
            },
        )
    }
}

/** Big keys on the screen itself: no system keyboard to open, and nothing it could cover. */
@Composable
private fun DigitPad(
    keyHeight: Dp,
    canCheck: Boolean,
    onDigit: (Char) -> Unit,
    onErase: () -> Unit,
    onCheck: () -> Unit,
) {
    val erase = stringResource(R.string.math_erase)
    val check = stringResource(R.string.mission_check)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in listOf("123", "456", "789", "<0>")) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (key in row) {
                    val modifier = Modifier.weight(1f).heightIn(min = keyHeight)
                    when (key) {
                        '<' -> FilledTonalButton(onErase, modifier.semantics { contentDescription = erase }) {
                            Text("⌫", style = MaterialTheme.typography.titleLarge)
                        }
                        '>' -> Button(onCheck, modifier.semantics { contentDescription = check }, enabled = canCheck) {
                            Text("✓", style = MaterialTheme.typography.titleLarge)
                        }
                        else -> FilledTonalButton({ onDigit(key) }, modifier) {
                            Text(key.toString(), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}
