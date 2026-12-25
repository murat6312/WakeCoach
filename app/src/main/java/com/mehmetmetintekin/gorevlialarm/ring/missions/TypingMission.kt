package com.mehmetmetintekin.gorevlialarm.ring.missions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.data.Difficulty
import com.mehmetmetintekin.gorevlialarm.ui.parts.BigButton
import kotlin.random.Random

private fun requiredPhrases(difficulty: Difficulty): Int = when (difficulty) {
    Difficulty.EASY -> 1
    Difficulty.MEDIUM -> 2
    Difficulty.HARD -> 3
}

@Composable
fun TypingMission(
    alarmKey: Int,
    difficulty: Difficulty,
    low: Boolean,
    onTyping: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onSuccess: () -> Unit,
) {
    val allPhrases = stringArrayResource(R.array.motivation_phrases)
    // Seed + index survive rotation/process death; the phrase order re-derives from the seed.
    val seed = rememberSaveable(alarmKey, key = "typing_seed") { Random.nextLong() }
    val phrases = remember(seed) {
        allPhrases.toList().shuffled(Random(seed)).take(requiredPhrases(difficulty))
    }
    var index by rememberSaveable(alarmKey, key = "typing_index") { mutableIntStateOf(0) }
    var input by rememberSaveable(alarmKey, key = "typing_input") { mutableStateOf("") }
    var isError by rememberSaveable(alarmKey, key = "typing_error") { mutableStateOf(false) }

    fun check() {
        if (!phraseMatches(input, phrases[index])) {
            isError = true
            onAnswer(false)
        } else if (index + 1 >= phrases.size) {
            onSuccess()
        } else {
            index += 1
            input = ""
            onAnswer(true)
        }
    }

    // On its side a phone has about 100 dp left above the keyboard. The phrase and the box must
    // both fit there, or there is nothing to copy from.
    val density = LocalDensity.current
    fun fitted(style: TextStyle): TextStyle {
        if (!low) return style
        val size = with(density) { minOf(style.fontSize.toDp(), 20.dp).toSp() }
        return style.copy(fontSize = size, lineHeight = size * 1.2f)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.typing_progress, index + 1, phrases.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "“${phrases[index]}”",
            style = fitted(MaterialTheme.typography.headlineSmall),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (low) 8.dp else 14.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                isError = false
                onTyping() // the keyboard is another window: its touches do not reach the ring screen
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { check() }),
            textStyle = fitted(LocalTextStyle.current),
            isError = isError,
            supportingText = if (isError) {
                { Text(stringResource(R.string.typing_mismatch)) }
            } else {
                null
            },
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                errorContainerColor = MaterialTheme.colorScheme.surfaceBright,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        BigButton(stringResource(R.string.mission_check), ::check, enabled = input.isNotBlank())
    }
}
