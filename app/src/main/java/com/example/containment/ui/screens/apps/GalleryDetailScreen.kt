package com.example.containment.ui.screens.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.ui.theme.*

@Composable
fun GalleryDetailScreen(
    photoId: String,
    isP3Completed: Boolean,
    onBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    photo: GalleryPhoto? = null,
    loading: Boolean = false,
) {
    val displayedPhoto = photo ?: galleryPhotos(PhotoAccess.NONE, emptyList()).firstOrNull { it.id == photoId }
        ?: GalleryPhoto("photo_01", 0)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top App Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "←", color = TextPrimary, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Photo Viewer",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onNavigateToHome() },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "⌂", color = TextPrimary, fontSize = 22.sp)
            }
        }

        // Photo Preview Card (Same image, ContentScale.Fit for original aspect ratio)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelBackground, RoundedCornerShape(16.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(DarkBackground, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    GalleryLoadingPlaceholder(Modifier.fillMaxSize())
                } else {
                    GalleryPhotoImage(
                        photo = displayedPhoto,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Item ID: $photoId | Album: CAMERA",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun GalleryDetailPreview() {
    ContainmentTheme {
        GalleryDetailScreen("photo_03", true, {}, {})
    }
}
