package com.mehmetmetintekin.gorevlialarm.ui.parts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mehmetmetintekin.gorevlialarm.ui.theme.Palette

/** What the coach says. Words between *stars* are the ones he shouts. */
@Composable
fun SpeechBubble(
    line: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    /** Where the tail hangs, as a share of the width. */
    tail: Float = .6f,
) {
    Box(
        modifier
            .background(Color.White, BubbleShape(tail))
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp + TAIL),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = line,
            transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), .92f)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.Center,
            label = "coach line",
        ) { text ->
            Text(accented(text, Palette.CoralText), style = style, color = Palette.Ink, textAlign = TextAlign.Center)
        }
    }
}

fun accented(text: String, accent: Color): AnnotatedString = buildAnnotatedString {
    text.split('*').forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(color = accent)) { append(part) } else append(part)
    }
}

private val TAIL = 14.dp

private class BubbleShape(private val tail: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val bottom = size.height - TAIL.toPx()
        val radius = CornerRadius(minOf(28.dp.toPx(), bottom / 2))
        val x = size.width * tail
        val path = Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, size.width, bottom), radius))
        }
        val point = Path().apply {
            moveTo(x - 4.dp.toPx(), bottom - 1f)
            lineTo(x + 4.dp.toPx(), size.height)
            lineTo(x + 20.dp.toPx(), bottom - 1f)
            close()
        }
        Outline.Generic(Path().apply { op(path, point, androidx.compose.ui.graphics.PathOperation.Union) })
    }
}
