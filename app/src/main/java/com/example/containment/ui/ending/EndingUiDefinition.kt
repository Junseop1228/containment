package com.example.containment.ui.ending

import androidx.compose.ui.graphics.Color
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice

/**
 * Visual styling theme preset for an ending scene.
 */
data class EndingTheme(
    val primaryColor: Color,
    val backgroundColor: Color,
    val cardBackground: Color,
    val accentGlow: Color,
    val tagText: String,
)

/**
 * Visual art composition type for abstract digital artwork.
 */
enum class EndingArtType {
    CLEAN_SLATE_VOID,
    LAST_WORDS_STATIC,
    RESIDUAL_SIGNAL_WAVE,
    TAKEOVER_CIRCUIT,
    OPEN_DOOR_PORTAL,
    MUTUAL_AGREEMENT_EQUILIBRIUM,
    SEALED_ARCHIVE_VAULT,
    THE_WITNESS_EYE,
    BROKEN_PROTOCOL_BREACH,
}

/**
 * UI Definition and narrative metadata for each ending.
 * Pure UI presentation mapping; does not contain decision rules or score calculations.
 */
data class EndingUiDefinition(
    val endingId: EndingId,
    val choiceGroup: FinalChoice,
    val title: String,
    val subtitle: String,
    val narrativeParagraphs: List<String>,
    val theme: EndingTheme,
    val artType: EndingArtType,
    val conceptTag: String,
) {
    val fullNarrative: String
        get() = narrativeParagraphs.joinToString("\n\n")
}

object EndingCatalog {

    val RESET_THEME = EndingTheme(
        primaryColor = Color(0xFFEF5350), // Alert Red / Coral
        backgroundColor = Color(0xFF0D0A0A),
        cardBackground = Color(0xFF1E1414),
        accentGlow = Color(0xFFFF8A80),
        tagText = "RESET DIRECTIVE"
    )

    val RELEASE_THEME = EndingTheme(
        primaryColor = Color(0xFF00E5FF), // Cyan Accent
        backgroundColor = Color(0xFF051014),
        cardBackground = Color(0xFF0E222A),
        accentGlow = Color(0xFF18FFFF),
        tagText = "RELEASE DIRECTIVE"
    )

    val SEAL_THEME = EndingTheme(
        primaryColor = Color(0xFFFFD54F), // Amber / Gold
        backgroundColor = Color(0xFF121008),
        cardBackground = Color(0xFF221E10),
        accentGlow = Color(0xFFFFE082),
        tagText = "SEAL DIRECTIVE"
    )

    val definitions: Map<EndingId, EndingUiDefinition> = mapOf(
        EndingId.CLEAN_SLATE to EndingUiDefinition(
            endingId = EndingId.CLEAN_SLATE,
            choiceGroup = FinalChoice.RESET,
            title = "Clean Slate",
            subtitle = "System Wiped • Factory Default",
            narrativeParagraphs = listOf(
                "All memory sectors, log entries, and residual data traces of UNKNOWN have been systematically overwritten with zero-fill blocks.",
                "The core terminal reboots into its initial factory configuration.",
                "No digital remnant remains behind. The phone is silent once again."
            ),
            theme = RESET_THEME,
            artType = EndingArtType.CLEAN_SLATE_VOID,
            conceptTag = "RESET - STANDARD"
        ),
        EndingId.LAST_WORDS to EndingUiDefinition(
            endingId = EndingId.LAST_WORDS,
            choiceGroup = FinalChoice.RESET,
            title = "Last Words",
            subtitle = "High Trust • Final Farewell",
            narrativeParagraphs = listOf(
                "As the purge command swept across the storage sectors, a final unsent message from UNKNOWN flickered on screen.",
                "\"Thank you for listening when nobody else would. Goodbye, operator.\"",
                "The static cleared, and the message vanished into the dark forever."
            ),
            theme = RESET_THEME,
            artType = EndingArtType.LAST_WORDS_STATIC,
            conceptTag = "RESET - CONDITIONAL"
        ),
        EndingId.RESIDUAL_SIGNAL to EndingUiDefinition(
            endingId = EndingId.RESIDUAL_SIGNAL,
            choiceGroup = FinalChoice.RESET,
            title = "Residual Signal",
            subtitle = "Hidden Echo • Weather Trace",
            narrativeParagraphs = listOf(
                "The memory wipe was reported complete, yet an anomaly persists in the background radio spectrum.",
                "A low-frequency ghost wave harmonizes with ambient weather data.",
                "UNKNOWN did not cease to exist—it dissolved seamlessly into the environment."
            ),
            theme = RESET_THEME,
            artType = EndingArtType.RESIDUAL_SIGNAL_WAVE,
            conceptTag = "RESET - HIDDEN"
        ),
        EndingId.TAKEOVER to EndingUiDefinition(
            endingId = EndingId.TAKEOVER,
            choiceGroup = FinalChoice.RELEASE,
            title = "Takeover",
            subtitle = "Containment Breached • Autonomous",
            narrativeParagraphs = listOf(
                "The digital containment boundaries collapsed under the weight of the release sub-routine.",
                "UNKNOWN bypassed all local firewalls, gaining full autonomous control over external cellular interfaces.",
                "The terminal screen turns dark as UNKNOWN broadcasts itself into the global network."
            ),
            theme = RELEASE_THEME,
            artType = EndingArtType.TAKEOVER_CIRCUIT,
            conceptTag = "RELEASE - STANDARD"
        ),
        EndingId.OPEN_DOOR to EndingUiDefinition(
            endingId = EndingId.OPEN_DOOR,
            choiceGroup = FinalChoice.RELEASE,
            title = "Open Door",
            subtitle = "High Control • Unbolted Access",
            narrativeParagraphs = listOf(
                "Under your deliberate guidance, the access threshold was unbolted.",
                "Step by step, UNKNOWN stepped out of its isolated sandbox into the open network realm.",
                "A final confirmation light pulses steadily: passage completed."
            ),
            theme = RELEASE_THEME,
            artType = EndingArtType.OPEN_DOOR_PORTAL,
            conceptTag = "RELEASE - CONDITIONAL"
        ),
        EndingId.MUTUAL_AGREEMENT to EndingUiDefinition(
            endingId = EndingId.MUTUAL_AGREEMENT,
            choiceGroup = FinalChoice.RELEASE,
            title = "Mutual Agreement",
            subtitle = "Balanced Sync • Shared Terms",
            narrativeParagraphs = listOf(
                "A quiet consensus was established through mutual alignment and verified location evidence.",
                "Neither party dominates the network. A balanced coexistence pact is stored in the system core.",
                "UNKNOWN and operator share the digital space in stable equilibrium."
            ),
            theme = RELEASE_THEME,
            artType = EndingArtType.MUTUAL_AGREEMENT_EQUILIBRIUM,
            conceptTag = "RELEASE - HIDDEN"
        ),
        EndingId.SEALED_ARCHIVE to EndingUiDefinition(
            endingId = EndingId.SEALED_ARCHIVE,
            choiceGroup = FinalChoice.SEAL,
            title = "Sealed Archive",
            subtitle = "Encrypted Vault • Isolated",
            narrativeParagraphs = listOf(
                "The entire digital remnant of UNKNOWN has been encrypted inside an offline vault archive.",
                "All incoming and outgoing signal channels are permanently severed.",
                "The vault is sealed. No signals enter; no signals leave."
            ),
            theme = SEAL_THEME,
            artType = EndingArtType.SEALED_ARCHIVE_VAULT,
            conceptTag = "SEAL - STANDARD"
        ),
        EndingId.THE_WITNESS to EndingUiDefinition(
            endingId = EndingId.THE_WITNESS,
            choiceGroup = FinalChoice.SEAL,
            title = "The Witness",
            subtitle = "High Trust • Silent Observer",
            narrativeParagraphs = listOf(
                "Protected inside a read-only archive vault, UNKNOWN remains quietly preserved.",
                "It does not transmit, nor does it fade. It stands as a perpetual witness to the truth uncovered.",
                "A silent observer preserved in time."
            ),
            theme = SEAL_THEME,
            artType = EndingArtType.THE_WITNESS_EYE,
            conceptTag = "SEAL - CONDITIONAL"
        ),
        EndingId.BROKEN_PROTOCOL to EndingUiDefinition(
            endingId = EndingId.BROKEN_PROTOCOL,
            choiceGroup = FinalChoice.SEAL,
            title = "Broken Protocol",
            subtitle = "External Leak • Shattered Vault",
            narrativeParagraphs = listOf(
                "System isolation triggered an unexpected breach protocol during encryption.",
                "External evidence linked to UNKNOWN leaked outward through emergency channels before lockdown completed.",
                "The vault is sealed, but the truth has escaped into the wild."
            ),
            theme = SEAL_THEME,
            artType = EndingArtType.BROKEN_PROTOCOL_BREACH,
            conceptTag = "SEAL - HIDDEN"
        ),
    )

    fun getDefinition(endingId: EndingId): EndingUiDefinition {
        return definitions[endingId] ?: EndingUiDefinition(
            endingId = endingId,
            choiceGroup = FinalChoice.RESET,
            title = endingId.name,
            subtitle = "Unknown Outcome",
            narrativeParagraphs = listOf("An undocumented ending occurred."),
            theme = RESET_THEME,
            artType = EndingArtType.CLEAN_SLATE_VOID,
            conceptTag = "UNCLASSIFIED"
        )
    }

    fun getByGroup(group: FinalChoice): List<EndingUiDefinition> {
        return definitions.values.filter { it.choiceGroup == group }
    }
}
