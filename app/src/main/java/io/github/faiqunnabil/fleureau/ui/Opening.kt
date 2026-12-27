package io.github.faiqunnabil.fleureau.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.faiqunnabil.fleureau.R
import io.github.faiqunnabil.fleureau.garden.GardenItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val flowers = listOf(
    GardenItem.LAVENDER to -124,
    GardenItem.DAISY to -92,
    GardenItem.LILAC_TULIP to 92,
    GardenItem.LAVENDER to 124
)

/** Continues the start screen of the system. Once the app is [ready] behind it, flowers grow around the cat and it fades. */
@Composable
internal fun Opening(ready: Boolean, modifier: Modifier = Modifier) {
    var played by rememberSaveable { mutableStateOf(false) }
    AnimatedVisibility(!played, modifier, EnterTransition.None, fadeOut(tween(200))) {
        val growth = remember { flowers.map { Animatable(0f) } }
        val name = remember { Animatable(0f) }
        val context = LocalContext.current
        var pictures by remember { mutableStateOf(emptyList<ImageBitmap>()) }
        LaunchedEffect(ready) {
            if (!ready) return@LaunchedEffect
            pictures = flowers.map { (item, _) -> loadItem(context, item) }
            withFrameNanos {}
            growth.forEachIndexed { index, flower ->
                launch {
                    delay(index * 60L)
                    flower.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                }
            }
            name.animateTo(1f, tween(450))
            delay(250)
            played = true
        }
        Box(Modifier.fillMaxSize().linen(), Alignment.Center) {
            pictures.forEachIndexed { index, picture ->
                Image(
                    picture,
                    null,
                    Modifier.offset(flowers[index].second.dp, 38.dp).size(46.dp, 68.dp).graphicsLayer {
                        transformOrigin = TransformOrigin(.5f, 1f)
                        scaleX = growth[index].value
                        scaleY = growth[index].value
                    },
                    Alignment.BottomCenter
                )
            }
            Image(painterResource(R.drawable.ic_launcher_cat), null, Modifier.size(288.dp))
            Text(
                stringResource(R.string.app_name),
                Modifier.offset(y = 112.dp).graphicsLayer {
                    alpha = name.value
                    translationY = (1 - name.value) * 16.dp.toPx()
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 36.sp)
            )
        }
    }
}
