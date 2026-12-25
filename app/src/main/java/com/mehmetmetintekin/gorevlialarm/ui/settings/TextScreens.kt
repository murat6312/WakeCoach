package com.mehmetmetintekin.gorevlialarm.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.R
import com.mehmetmetintekin.gorevlialarm.ui.parts.Group
import com.mehmetmetintekin.gorevlialarm.ui.parts.LinkRow
import com.mehmetmetintekin.gorevlialarm.ui.parts.Page

/** A page of the privacy policy or the terms: headings and paragraphs take turns in [text]. */
@Composable
fun LegalScreen(title: Int, text: Int, onBack: () -> Unit) {
    val email = stringResource(R.string.support_email)
    Page(stringResource(title), onBack) {
        SelectionContainer {
            Column(Modifier.padding(horizontal = 6.dp)) {
                stringArrayResource(text).toList().chunked(2).forEach { (heading, body) ->
                    Text(heading, Modifier.padding(top = 14.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(body.replace("{email}", email), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class Work(val name: String, val by: String, val licence: String, val text: Int)

private val WORKS = listOf(
    Work("AndroidX, Jetpack Compose, Material Components", "The Android Open Source Project", "Apache License 2.0", R.raw.licence_apache),
    Work("Kotlin, kotlinx.coroutines, kotlinx.serialization", "JetBrains", "Apache License 2.0", R.raw.licence_apache),
    Work("Okio", "Square", "Apache License 2.0", R.raw.licence_apache),
    Work("Guava ListenableFuture", "The Guava Authors", "Apache License 2.0", R.raw.licence_apache),
    Work("Material Symbols", "Google", "Apache License 2.0", R.raw.licence_apache),
    Work("Baloo 2", "The Baloo 2 Project Authors", "SIL Open Font License 1.1", R.raw.licence_ofl),
)

@Composable
fun LicencesScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler(open != null) { open = null }
    when (val index = open) {
        null -> Page(stringResource(R.string.licences_title), onBack) {
            Text(stringResource(R.string.licences_text), Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyLarge)
            Group {
                WORKS.forEachIndexed { i, work -> LinkRow(R.drawable.ic_code, work.name, "${work.by} · ${work.licence}") { open = i } }
            }
        }
        else -> Page(WORKS[index].licence, { open = null }) {
            val resources = LocalContext.current.resources
            val text = remember(index) { resources.openRawResource(WORKS[index].text).use { it.readBytes().decodeToString() } }
            Text(text, Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}
