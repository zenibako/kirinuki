package com.wanderwildwood.kirinuki.ui.compose.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The screen's one create action, as the Kompakt's own apps draw it in the bar: a filled black
 * rounded rectangle, 42 x 36 dp with 8 dp corners, holding a white "+" of 2 dp strokes. Not a
 * round floating button. It sits 16 dp from the right edge, in a 48 dp tall target.
 */
@Composable
fun CreateBarButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val paper = MaterialTheme.colorScheme.background
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clickable(onClick = onClick)
                .semantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                }.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(width = 42.dp, height = 36.dp)
                    .background(ink, RoundedCornerShape(8.dp)),
        ) {
            Canvas(Modifier.size(22.dp)) {
                val stroke = 2.dp.toPx()
                val mid = size.width / 2
                drawLine(paper, Offset(mid, 0f), Offset(mid, size.height), stroke, StrokeCap.Round)
                drawLine(paper, Offset(0f, mid), Offset(size.width, mid), stroke, StrokeCap.Round)
            }
        }
    }
}
