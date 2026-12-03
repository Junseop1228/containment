package com.example.containment.ui

import com.example.containment.ui.screens.apps.PhotoAccess
import com.example.containment.ui.screens.apps.galleryPhotos
import com.example.containment.ui.screens.apps.selectGalleryUris
import com.example.containment.ui.screens.apps.resolvePhotoAccess
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GalleryAlbumTest {
    @Test fun android11And12UseLegacyStorageGrant() {
        for (sdk in 30..32) assertEquals(PhotoAccess.FULL, resolvePhotoAccess(sdk, false, false, true))
    }

    @Test fun android13IgnoresLegacyAndSelectedGrants() {
        assertEquals(PhotoAccess.NONE, resolvePhotoAccess(33, false, true, true))
        assertEquals(PhotoAccess.FULL, resolvePhotoAccess(33, true, false, false))
    }

    @Test fun android14AndLaterRecognizeSelectedOnlyAccess() {
        for (sdk in 34..37) {
            assertEquals(PhotoAccess.LIMITED, resolvePhotoAccess(sdk, false, true, false))
        }
    }

    @Test fun fullAccessTakesPrecedenceOverSelectedAccess() {
        assertEquals(PhotoAccess.FULL, resolvePhotoAccess(34, true, true, false))
    }

    @Test fun revokedPermissionIsDeniedOnEverySupportedVersion() {
        for (sdk in 30..37) assertEquals(PhotoAccess.NONE, resolvePhotoAccess(sdk, false, false, false))
    }

    @Test fun fullAccessSamplesFourDistinctPhotosFromTheLibrary() {
        val library = (1..100).map { "content://images/$it" }
        val result = selectGalleryUris(library.asSequence(), random = Random(42))
        assertEquals(4, result.size)
        assertEquals(4, result.distinct().size)
        assertTrue(library.containsAll(result))
        assertNotEquals(library.take(4), result)
    }

    @Test fun selectedAccessUsesOnlyThePermittedSubset() {
        val allowed = listOf("allowed-a", "allowed-b")
        val photos = galleryPhotos(PhotoAccess.LIMITED, selectGalleryUris(allowed.asSequence()))
        assertEquals(allowed, photos.mapNotNull { it.contentUri })
        assertEquals(2, photos.count { it.contentUri == null })
    }

    @Test fun threeAllowedPhotosUseExactlyOneSample() {
        val photos = galleryPhotos(PhotoAccess.LIMITED, listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c", null), photos.map { it.contentUri })
    }

    @Test fun deniedAccessDiscardsEvenPreviouslySelectedPhotos() {
        val photos = galleryPhotos(PhotoAccess.NONE, listOf("private-a", "private-b"))
        assertTrue(photos.all { it.contentUri == null })
        assertEquals(listOf(0, 1, 2, 3), photos.map { it.sampleIndex })
    }

    @Test fun emptyLibraryStillShowsFourDifferentSampleSlots() {
        val photos = galleryPhotos(PhotoAccess.FULL, emptyList())
        assertEquals(4, photos.size)
        assertEquals(4, photos.map { it.sampleIndex }.distinct().size)
        assertTrue(photos.all { it.contentUri == null })
    }

    @Test fun existingSelectionSurvivesRefreshAndNewMedia() {
        val previous = listOf("d", "c", "b", "a")
        val result = selectGalleryUris(sequenceOf("a", "b", "c", "d", "new"), previous)
        assertEquals(previous, result)
    }

    @Test fun revokedAndDeletedPhotosAreRemovedBeforeReplenishing() {
        val result = selectGalleryUris(sequenceOf("a", "c", "e"), listOf("a", "b", "c", "d"))
        assertEquals(listOf("a", "c", "e"), result)
        assertFalse("b" in result || "d" in result)
    }

    @Test fun switchedPermissionScopeDoesNotKeepOldPrivateUris() {
        val result = selectGalleryUris(sequenceOf("new-allowed"), listOf("old-private"))
        assertEquals(listOf("new-allowed"), result)
    }

    @Test fun moreThanFourAllowedPhotosStillProduceFourSlots() {
        assertEquals(4, galleryPhotos(PhotoAccess.LIMITED, (1..10).map(Int::toString)).size)
    }

    @Test fun duplicateSelectionsDoNotRepeatPhotos() {
        val photos = galleryPhotos(PhotoAccess.LIMITED, listOf("a", "a", "b"))
        assertEquals(listOf("a", "b", null, null), photos.map { it.contentUri })
    }

    @Test fun listAndDetailLookupKeepTheSameSlotIds() {
        val photos = galleryPhotos(PhotoAccess.FULL, listOf("a", "b", "c", "d"))
        assertEquals("c", photos.single { it.id == "photo_03" }.contentUri)
        assertEquals(listOf("photo_01", "photo_02", "photo_03", "photo_04"), photos.map { it.id })
    }
}
