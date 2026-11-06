package com.example.containment.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun PuzzleFrame(
    title: String,
    containmentId: String = "07-114-C",
    statusText: String? = null,
    onAbort: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(16.dp)
    ) {
        // Status Bar Placeholder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "03:17", color = TextPrimary, fontSize = 12.sp)
            Text(text = "NO SIM   82%", color = TextMuted, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Puzzle Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clickable { onAbort() }
                        .padding(end = 12.dp)
                ) {
                    Text(text = "◀", color = TextPrimary, fontSize = 14.sp)
                }
                Text(text = title.uppercase(), color = TextPrimary, fontSize = 14.sp)
            }

            Text(text = "[ABORT]", color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { onAbort() })
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Containment Info Header
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "CONTAINMENT ID: $containmentId", color = TextMuted, fontSize = 11.sp)
            if (statusText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = statusText.uppercase(), color = TextMuted, fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main Puzzle Content
        content()
    }
}
