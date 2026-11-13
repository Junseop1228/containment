package com.example.containment.ui.screens.apps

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.*

data class GalleryPhoto(
    val id: String,
    val title: String,
    val album: String,
    val date: String
)

@Composable
fun GalleryListScreen(
    onSelectPhoto: (String) -> Unit,
    onNavigateToHome: () -> Unit
) {
    val photos = listOf(
        GalleryPhoto("photo_01", "Corridor View", "Remembrance", "Nov 03, 2024"),
        GalleryPhoto("photo_02", "Stairwell Memory", "Remembrance", "Nov 02, 2024"),
        GalleryPhoto("photo_03", "Observatory Room", "Remembrance", "Nov 01, 2024")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // App Bar with Home Button
        Row(
            modifier = Modifier.fillMaxWidth(),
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

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "ALBUM: REMEMBER OUR DAYS",
            color = TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(photos) { photo ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelBackground, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
                        .clickable { onSelectPhoto(photo.id) }
                        .padding(12.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(DarkBackground, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "[ PHOTO ]",
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = photo.title,
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                    Text(
                        text = photo.date,
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
