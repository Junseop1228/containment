package com.example.containment.ui.screens.apps

import android.Manifest
import android.app.Application
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

data class GalleryState(
    val access: PhotoAccess = PhotoAccess.NONE,
    val photos: List<GalleryPhoto> = galleryPhotos(PhotoAccess.NONE, emptyList()),
    val offerPermission: Boolean = false,
    val loading: Boolean = true,
    val readFailed: Boolean = false,
)

/** Photo URIs live only in memory: they never enter game saves, analytics, or backups. */
class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("gallery_consent", 0)
    private val mutableState = MutableStateFlow(GalleryState(
        offerPermission = !preferences.getBoolean("asked", false) && currentAccess() == PhotoAccess.NONE,
    ))
    val state = mutableState.asStateFlow()
    private var selected = emptyList<String>()
    private var refreshJob: Job? = null
    private var generation = 0L
    private var activeOwner: Any? = null

    fun activate(owner: Any) {
        activeOwner = owner
        refresh()
    }

    fun deactivate(owner: Any) {
        if (activeOwner !== owner) return
        activeOwner = null
        pause()
    }

    fun acknowledgePermissionOffer() {
        preferences.edit().putBoolean("asked", true).apply()
        mutableState.value = mutableState.value.copy(offerPermission = false)
    }

    fun refresh() {
        if (activeOwner == null) return
        refreshJob?.cancel()
        val requestGeneration = ++generation
        val access = currentAccess()
        // Remove potentially revoked images before querying the updated permission scope.
        mutableState.value = mutableState.value.copy(
            access = access, photos = galleryPhotos(PhotoAccess.NONE, emptyList()),
            loading = access != PhotoAccess.NONE, readFailed = false,
        )
        if (access == PhotoAccess.NONE) {
            selected = emptyList()
            return
        }
        refreshJob = viewModelScope.launch {
            try {
                val previous = selected
                val result = withContext(Dispatchers.IO) {
                    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                    getApplication<Application>().contentResolver.query(
                        collection, arrayOf(MediaStore.Images.Media._ID), null, null,
                        "${MediaStore.Images.Media._ID} ASC",
                    )?.use { cursor ->
                        val context = coroutineContext
                        val column = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                        selectGalleryUris(sequence {
                            while (cursor.moveToNext()) {
                                context.ensureActive()
                                yield(ContentUris.withAppendedId(collection, cursor.getLong(column)).toString())
                            }
                        }, previous)
                    } ?: emptyList()
                }
                if (requestGeneration != generation || currentAccess() != access) return@launch
                selected = result
                mutableState.value = mutableState.value.copy(
                    photos = galleryPhotos(access, result), loading = false,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (requestGeneration == generation) {
                    selected = emptyList()
                    mutableState.value = mutableState.value.copy(
                        access = currentAccess(), photos = galleryPhotos(PhotoAccess.NONE, emptyList()),
                        loading = false, readFailed = true,
                    )
                }
            }
        }
    }

    fun pause() {
        ++generation
        refreshJob?.cancel()
        mutableState.value = mutableState.value.copy(
            photos = galleryPhotos(PhotoAccess.NONE, emptyList()), loading = true,
        )
    }

    private fun currentAccess(): PhotoAccess {
        fun granted(permission: String) = ContextCompat.checkSelfPermission(
            getApplication(), permission,
        ) == PackageManager.PERMISSION_GRANTED
        return resolvePhotoAccess(
            sdk = Build.VERSION.SDK_INT,
            imagesGranted = Build.VERSION.SDK_INT >= 33 && granted(Manifest.permission.READ_MEDIA_IMAGES),
            selectedGranted = Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
            legacyGranted = Build.VERSION.SDK_INT <= 32 && granted(Manifest.permission.READ_EXTERNAL_STORAGE),
        )
    }
}
