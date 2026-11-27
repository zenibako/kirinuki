package com.wanderwildwood.kirinuki.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD

/**
 * MMD's top bar with the 3 dp black rule under it that the Kompakt's own apps draw.
 *
 * TopAppBarMMD means to draw that rule (its dividerLineHeight is 3 dp), but it passes the
 * height to the divider's width, so what reaches the panel is a 1 px hairline. Its own divider
 * is turned off here and the rule drawn as a plain box.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier) {
        TopAppBarMMD(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            showDivider = false,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(MaterialTheme.colorScheme.onBackground),
        )
    }
}
