package com.example.containment.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextPrimary

@Composable
fun MessageBubble(
    sender: String,
    message: String,
    isUnknown: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val borderColor = if (isUnknown) CyanAccent else BorderDark
    val senderColor = if (isUnknown) CyanAccent else Color(0xFFFFD60A)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, shape = RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(16.dp)
    ) {
        Text(
            text = sender.uppercase(),
            color = senderColor,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            color = TextPrimary,
            fontSize = 13.sp
        )
    }
}
