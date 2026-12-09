package com.wanderwildwood.kirinuki.ui.compose.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD

/**
 * The words in the bar at the top, as the Kompakt's own apps set them: Lato Black at 25 sp,
 * one line, with an ellipsis. MMD's bar title is Medium and a step smaller, which reads light
 * next to Settings, Notes or Calendar.
 */
@Composable
fun BarTitle(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    TextMMD(
        text = text,
        fontSize = 25.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Black,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier,
    )
}
