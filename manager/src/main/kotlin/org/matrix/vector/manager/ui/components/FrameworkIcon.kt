package org.matrix.vector.manager.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.matrix.vector.manager.R

// The system framework's own mark, standing in for the icon it does not have.
//
// system_server is not an installed package, so there is no icon to ask the package manager for
// and the row that used to borrow the first app's ApplicationInfo to draw one showed a different
// app on every device. It gets the Winged Victory, tinted as drawn.
@Composable
fun FrameworkIcon(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Icon(
        painter = painterResource(id = R.drawable.ic_winged_victory),
        contentDescription = null,
        tint = Color.Unspecified,
        modifier = modifier.size(size),
    )
}
