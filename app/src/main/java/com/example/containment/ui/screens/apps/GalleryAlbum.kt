package com.example.containment.ui.screens.apps

import kotlin.random.Random

internal const val GALLERY_SIZE = 4

enum class PhotoAccess { NONE, LIMITED, FULL }

internal fun resolvePhotoAccess(
    sdk: Int,
    imagesGranted: Boolean,
    selectedGranted: Boolean,
    legacyGranted: Boolean,
): PhotoAccess = when {
    sdk >= 33 && imagesGranted -> PhotoAccess.FULL
    sdk >= 34 && selectedGranted -> PhotoAccess.LIMITED
    sdk <= 32 && legacyGranted -> PhotoAccess.FULL
    else -> PhotoAccess.NONE
}

data class GalleryPhoto(val id: String, val sampleIndex: Int, val contentUri: String? = null)

/** Keeps surviving selections stable and uses reservoir sampling without loading the library. */
internal fun selectGalleryUris(
    available: Sequence<String>,
    previous: List<String> = emptyList(),
    random: Random = Random.Default,
): List<String> {
    val retained = previous.distinct().take(GALLERY_SIZE)
    val found = mutableSetOf<String>()
    val reservoir = mutableListOf<String>()
    var count = 0
    for (uri in available) {
        if (uri in retained) {
            found += uri
        } else {
            count++
            if (reservoir.size < GALLERY_SIZE) reservoir += uri else {
                val index = random.nextInt(count)
                if (index < GALLERY_SIZE) reservoir[index] = uri
            }
        }
    }
    return (retained.filter { it in found } + reservoir).take(GALLERY_SIZE)
}

internal fun galleryPhotos(access: PhotoAccess, selected: List<String>): List<GalleryPhoto> {
    val permitted = if (access == PhotoAccess.NONE) emptyList() else selected.distinct().take(GALLERY_SIZE)
    return List(GALLERY_SIZE) { index ->
        GalleryPhoto("photo_0${index + 1}", index, permitted.getOrNull(index))
    }
}
