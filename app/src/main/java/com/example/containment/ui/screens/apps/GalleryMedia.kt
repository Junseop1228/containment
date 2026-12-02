package com.example.containment.ui.screens.apps

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.containment.R
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.CyanAccent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Rechecks permissions and selected media on every resume, including return from Settings. */
@Composable
fun GalleryAccessEffect(viewModel: GalleryViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val owner = remember { Any() }
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.activate(owner)
                Lifecycle.Event.ON_PAUSE -> viewModel.deactivate(owner)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) viewModel.activate(owner)
        onDispose {
            lifecycle.removeObserver(observer)
            viewModel.deactivate(owner)
        }
    }
}

@Composable
private fun rememberPhotoPermissionRequest(viewModel: GalleryViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refresh()
    }
    return {
        viewModel.acknowledgePermissionOffer()
        launcher.launch(when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        })
    }
}

@Composable
fun GalleryPermissionControls(state: GalleryState, viewModel: GalleryViewModel) {
    val context = LocalContext.current
    val request = rememberPhotoPermissionRequest(viewModel)
    Column {
        Text(when {
            state.loading -> "Loading allowed photos..."
            state.readFailed -> "Photos unavailable. Showing sample photos."
            state.access == PhotoAccess.LIMITED -> "Selected photos only. Empty slots use sample photos."
            state.access == PhotoAccess.FULL -> "Up to 4 random photos. Empty slots use sample photos."
            else -> "Sample album. Photo access is optional."
        }, color = TextMuted)
        TextButton(onClick = request) {
            Text(if (state.access == PhotoAccess.LIMITED) "CHANGE ALLOWED PHOTOS" else "PHOTO ACCESS")
        }
        if (state.access == PhotoAccess.NONE && !state.offerPermission) {
            TextButton(onClick = {
                context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")))
            }) { Text("OPEN PERMISSION SETTINGS") }
        }
    }
}

/** The first in-game entry offers consent; permission never requires reading photos yet. */
@Composable
fun GalleryStartupPermission(state: GalleryState, viewModel: GalleryViewModel) {
    val request = rememberPhotoPermissionRequest(viewModel)
    if (state.offerPermission) {
        AlertDialog(
            onDismissRequest = viewModel::acknowledgePermissionOffer,
            title = { Text("Use your photos in this album?") },
            text = { Text("After the light puzzle is completed, the album can show up to 4 of your photos. Selected access uses only permitted photos. Photos stay on this device and are never uploaded. You can use sample photos instead.") },
            confirmButton = { TextButton(onClick = request) { Text("CHOOSE ACCESS") } },
            dismissButton = {
                TextButton(onClick = viewModel::acknowledgePermissionOffer) { Text("USE SAMPLES") }
            },
        )
    }
}

internal val samplePhotoResources = listOf(
    R.drawable.office, R.drawable.officehallway, R.drawable.gallery_workbench, R.drawable.gallery_rooftop,
)

@Composable
fun GalleryPhotoImage(photo: GalleryPhoto, contentScale: ContentScale, modifier: Modifier = Modifier) {
    key(photo.contentUri) {
        GalleryPhotoContent(photo, contentScale, modifier)
    }
}

@Composable
private fun GalleryPhotoContent(photo: GalleryPhoto, contentScale: ContentScale, modifier: Modifier) {
    val context = LocalContext.current
    val image by produceState<DecodedPhoto?>(null, photo.contentUri, photo.sampleIndex) {
        value = withContext(Dispatchers.IO) {
            val bitmap = try {
                photo.contentUri?.let {
                    context.contentResolver.loadThumbnail(Uri.parse(it), Size(1024, 1024), CancellationSignal())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) DecodedPhoto(bitmap, true) else {
                val resource = samplePhotoResources[photo.sampleIndex]
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resource, options)
                options.inSampleSize = 1
                while (options.outWidth / options.inSampleSize > 1024 ||
                    options.outHeight / options.inSampleSize > 1024) options.inSampleSize *= 2
                options.inJustDecodeBounds = false
                BitmapFactory.decodeResource(context.resources, resource, options)?.let { DecodedPhoto(it, false) }
            }
        }
    }
    val loaded = image
    if (loaded != null) {
        Image(loaded.bitmap.asImageBitmap(), if (loaded.fromDevice) "Allowed photo" else "Sample photo",
            modifier, contentScale = contentScale)
    } else {
        GalleryLoadingPlaceholder(modifier)
    }
}

@Composable
fun GalleryLoadingPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.background(PanelBackground), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), color = CyanAccent, strokeWidth = 2.dp)
    }
}

private data class DecodedPhoto(val bitmap: Bitmap, val fromDevice: Boolean)
