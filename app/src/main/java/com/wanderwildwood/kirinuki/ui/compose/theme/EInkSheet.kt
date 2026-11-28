package com.wanderwildwood.kirinuki.ui.compose.theme

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.mudita.mmd.components.buttons.ButtonMMD
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.kirinuki.ui.LocalListBleed

/**
 * A bottom sheet, the way the Kompakt's own apps draw every menu and choice: full width along
 * the foot of the screen, a 3 dp black rule along its top, square corners, no shadow and no
 * dimming, so the page above stays as it was. It appears in one redraw, with no slide. Back,
 * or a tap above it, closes it.
 *
 * [title] is centred and Black. The content is usually a stack of [SheetButton]s ending in a
 * filled [SheetCancel]; a sheet that needs another sheet closes itself first rather than
 * stacking.
 */
@Composable
fun EInkSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val view = LocalView.current
        // Dark mode inverts each registered window; a sheet is a window of its own.
        DarkWindow()
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setDimAmount(0f)
                // See EInkDialog: a dimming window turns the status-bar icons white.
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setGravity(Gravity.BOTTOM)
                window.setWindowAnimations(0)
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            }
        }
        val ink = MaterialTheme.colorScheme.onSurface
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(ink))
            Column(
                verticalArrangement = Arrangement.spacedBy(SHEET_GAP),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        // Sideways, a long menu can be taller than the screen: it scrolls
                        // rather than losing its last buttons (Cancel among them) off the foot.
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp)
                        .padding(top = 16.dp, bottom = 16.dp),
            ) {
                if (title != null) {
                    TextMMD(
                        text = title,
                        fontSize = 25.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().semantics { heading() },
                    )
                }
                CompositionLocalProvider(LocalListBleed provides 12.dp) { content() }
            }
        }
    }
}

/** The gap between a sheet's stacked buttons. */
internal val SHEET_GAP = 16.dp

/**
 * One action in a sheet: a full-width 48 dp button, outlined (or filled when [on]), its words
 * centred in 21 sp Lato Black as the stock sheets set them. Drawn here rather than through
 * HouseButton, whose 16 sp Medium words are the shared house size for buttons elsewhere.
 */
@Composable
fun SheetButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
) {
    val m = modifier.fillMaxWidth().heightIn(min = 48.dp)
    val pad = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    val words: @Composable RowScope.() -> Unit = {
        TextMMD(
            text = label,
            fontSize = 21.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (on) {
        ButtonMMD(onClick = onClick, modifier = m, contentPadding = pad, content = words)
    } else {
        OutlinedButtonMMD(onClick = onClick, modifier = m, contentPadding = pad, content = words)
    }
}

/** The foot of a menu sheet: a filled black Cancel (outlined in a confirm sheet, [filled] false). */
@Composable
fun SheetCancel(
    label: String,
    onClick: () -> Unit,
    filled: Boolean = true,
) {
    SheetButton(label = label, onClick = onClick, on = filled)
}
