package com.example.containment.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.story.ChoiceId
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun ChoicePanel(
    choices: Map<ChoiceId, String>,
    onChoiceSelected: (ChoiceId) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = PanelBackground,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
            .border(
                width = 1.dp,
                color = CyanAccent.copy(alpha = 0.3f),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SELECT RESPONSE",
                color = CyanAccent.copy(alpha = 0.8f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.sp
            )
            Text(
                text = "IN-GAME INPUT",
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }

        ChoiceId.entries.forEach { choiceId ->
            val text = choices[choiceId].orEmpty()
            ChoiceOptionButton(
                choiceId = choiceId,
                text = text,
                onClick = { onChoiceSelected(choiceId) },
                enabled = enabled
            )
        }
    }
}

@Composable
private fun ChoiceOptionButton(
    choiceId: ChoiceId,
    text: String,
    onClick: () -> Unit,
    enabled: Boolean
) {
    val alpha = if (enabled) 1.0f else 0.5f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = DarkBackground.copy(alpha = 0.8f),
                shape = RoundedCornerShape(10.dp)
            )
            .border(
                width = 1.dp,
                color = CyanAccent.copy(alpha = if (enabled) 0.4f else 0.15f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "Option ${choiceId.name}: $text"
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[${choiceId.name}]",
                color = CyanAccent.copy(alpha = alpha),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = text,
                color = TextPrimary.copy(alpha = alpha),
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                softWrap = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ChoicePanelPreview() {
    ContainmentTheme {
        ChoicePanel(
            choices = mapOf(
                ChoiceId.A to "Proceed with protocol alignment immediately.",
                ChoiceId.B to "Explain what this device is before taking action.",
                ChoiceId.C to "I will operate with extreme caution and monitor telemetry."
            ),
            onChoiceSelected = {}
        )
    }
}
