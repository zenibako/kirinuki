package com.wanderwildwood.kirinuki.ui.compose.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.kirinuki.R

/**
 * The text scale, asked for from the place the text is.
 *
 * It lives in settings as well, and that is still where you go to set it once and forget it.
 * This is for the other case: an article that arrived at a size you cannot read, when settings
 * is three presses and a return journey away, and when the thing to judge the size against is
 * the page in front of you rather than a row in a list.
 *
 * Nothing is applied on dismissal, because nothing is pending -- each press writes the setting
 * and the article behind the panel is already redrawing at the new size. That is also what the
 * dialog's one repaint buys: you watch the result while you decide.
 */
@Composable
fun TextScaleDialog(
    scale: Float,
    onScale: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    EInkSheet(onDismiss = onDismiss, title = stringResource(R.string.text_scale)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextMMD(
                text = stringResource(R.string.text_scale_percent, Math.round(scale * 100f).toString()),
                modifier = Modifier.weight(1f),
            )
            // The same bounds as the settings row, so the two cannot disagree about what
            // the scale is allowed to be.
            StepButton("−", { onScale((scale - 0.1f).coerceAtLeast(0.5f)) })
            StepButton("+", { onScale((scale + 0.1f).coerceAtMost(3.0f)) })
        }
        SheetCancel(label = stringResource(R.string.done), onClick = onDismiss)
    }
}

/**
 * A − or + for the stepper: outlined like the sheet's other buttons, 56 dp square, with the
 * sign at 28 sp Black so it reads at arm's length rather than as a speck in the box.
 */
@Composable
private fun StepButton(
    sign: String,
    onClick: () -> Unit,
) {
    OutlinedButtonMMD(
        onClick = onClick,
        modifier = Modifier.size(56.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        TextMMD(text = sign, fontSize = 28.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black)
    }
}
