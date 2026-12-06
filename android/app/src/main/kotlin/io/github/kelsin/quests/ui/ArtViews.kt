package io.github.kelsin.quests.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File

/** Scraped game art; draws nothing when there is none. */
@Composable
fun GameArt(file: File?, modifier: Modifier = Modifier) {
    if (file == null) return
    AsyncImage(model = file, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
}

/** The system's bundled logo (Coil's SVG decoder is picked up automatically), or [fullname] as text. */
@Composable
fun SystemLogo(system: String, fullname: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val logo = remember(system) {
        logoAsset(system, context.assets.list("logos").orEmpty().map { "logos/$it" }.toSet())
    }
    if (logo == null) {
        Text(fullname, modifier = modifier, style = MaterialTheme.typography.labelLarge)
    } else {
        // The logos are white-only, so tint them to the text colour to stay visible on light backgrounds.
        AsyncImage(
            model = "file:///android_asset/$logo",
            contentDescription = fullname,
            modifier = modifier.height(24.dp).fillMaxWidth(),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface, BlendMode.SrcIn),
        )
    }
}
