package io.github.faiqunnabil.fleureau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import io.github.faiqunnabil.fleureau.animal.Animal
import io.github.faiqunnabil.fleureau.animal.Pose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun loadAnimal(context: Context, animal: Animal, pose: Pose, sampleSize: Int = 1): Bitmap =
    loadPicture(context, animal.asset(pose), sampleSize)

internal fun loadPicture(context: Context, asset: String, sampleSize: Int = 1): Bitmap {
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.assets.open(asset).use { checkNotNull(BitmapFactory.decodeStream(it, null, options)) }
}

@Composable
internal fun AnimalImage(
    animal: Animal,
    pose: Pose,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    sampleSize: Int = 1,
    colorFilter: ColorFilter? = null
) {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, animal, pose, sampleSize) {
        value = withContext(Dispatchers.IO) { loadAnimal(context, animal, pose, sampleSize).asImageBitmap() }
    }
    Box(modifier.aspectRatio(pose.aspectRatio)) {
        picture?.let { Image(it, contentDescription, Modifier.fillMaxSize(), colorFilter = colorFilter) }
    }
}
