package com.example.containment.ui.screens.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.R
import com.example.containment.ui.theme.*

data class GalleryPhoto(
    val id: String
)

@Composable
fun GalleryListScreen(
    isP3Completed: Boolean,
    onSelectPhoto: (String) -> Unit,
    onOpenPuzzleP3: () -> Unit,
    onNavigateToHome: () -> Unit
) {
    val photos = listOf(
        GalleryPhoto("photo_01"),
        GalleryPhoto("photo_02"),
        GalleryPhoto("photo_03"),
        GalleryPhoto("photo_04")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // App Bar with Home Button (excluded from list click area)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onNavigateToHome() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "⌂", color = TextPrimary, fontSize = 22.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Gallery",
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "ALBUM: CAMERA",
            color = TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Content area wrapper: when !isP3Completed, clicking anywhere in list area triggers P3 puzzle
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isP3Completed) {
                        Modifier.clickable { onOpenPuzzleP3() }
                    } else {
                        Modifier
                    }
                )
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(photos) { photo ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PanelBackground)
                            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                            .then(
                                if (isP3Completed) {
                                    Modifier.clickable { onSelectPhoto(photo.id) }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.office),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
