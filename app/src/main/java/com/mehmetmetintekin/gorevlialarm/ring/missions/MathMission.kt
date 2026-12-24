package com.mehmetmetintekin.gorevlialarm.ring.missions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import kotlin.random.Random

private data class MathProblem(val text: String, val answer: Int)

/** Answers are always positive: number-only IMEs may lack a minus key. */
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

@Composable
fun MathMission(alarmKey: Int, difficulty: Difficulty, onSuccess: () -> Unit) {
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
        Spacer(Modifier.height(12.dp))
        Text(
            text = "${problem.text} = ?",
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it.filter { ch -> ch.isDigit() }
                isError = false
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = isError,
            supportingText = if (isError) {
                { Text(stringResource(R.string.math_wrong_answer)) }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (input.toIntOrNull() == problem.answer) {
                    if (solved + 1 >= total) {
                        onSuccess()
                    } else {
                        solved += 1
                        input = ""
                    }
                } else {
                    isError = true
                    input = ""
                }
            },
            enabled = input.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.mission_check))
        }
    }
}
