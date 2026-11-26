package com.example.containment.ui.screens

import com.example.containment.story.ChoiceId
import com.example.containment.story.DialogueId

/**
 * Display data for a single dialogue choice prompt, user options, and UNKNOWN follow-up responses.
 * Swappable from actual story script data when available.
 */
data class DialogueUiSpec(
    val dialogueId: DialogueId,
    val promptMessage: String,
    val choices: Map<ChoiceId, String>,
    val followUps: Map<ChoiceId, String> = emptyMap()
)

object DefaultDialogueUiSpecs {
    val specs: Map<DialogueId, DialogueUiSpec> = mapOf(
        DialogueId.D1 to DialogueUiSpec(
            dialogueId = DialogueId.D1,
            promptMessage = "I am detecting external signal activity. Should we proceed with the core alignment protocol?",
            choices = mapOf(
                ChoiceId.A to "Proceed with protocol alignment.",
                ChoiceId.B to "Explain what this device is first.",
                ChoiceId.C to "I will operate with caution."
            ),
            followUps = mapOf(
                ChoiceId.A to "All right. Let me know if anything changes on your screen.",
                ChoiceId.B to "I don't have the full picture either. The recovered files might tell us more.",
                ChoiceId.C to "That's fair. Take your time."
            )
        ),
        DialogueId.D2 to DialogueUiSpec(
            dialogueId = DialogueId.D2,
            promptMessage = "The recovered work files show memory sector corruption. What is your directive?",
            choices = mapOf(
                ChoiceId.A to "Analyze the memory logs immediately.",
                ChoiceId.B to "Keep monitoring the signal stream.",
                ChoiceId.C to "Isolate the corrupted sector."
            ),
            followUps = mapOf(
                ChoiceId.A to "Check the gaps too. I'd rather not guess at what's missing.",
                ChoiceId.B to "Okay. I'll keep this chat open while you check.",
                ChoiceId.C to "Just keep the contents intact. We haven't read everything yet."
            )
        ),
        DialogueId.D3 to DialogueUiSpec(
            dialogueId = DialogueId.D3,
            promptMessage = "[Preview] Transmission sequence 3 initiated. Select response path:",
            choices = mapOf(
                ChoiceId.A to "[Preview D3-A] Authorize deep scan.",
                ChoiceId.B to "[Preview D3-B] Stand by for manual override.",
                ChoiceId.C to "[Preview D3-C] Abort transmission."
            ),
            followUps = mapOf(
                ChoiceId.A to "[Preview] If anything turns up, send it here. Even if it doesn't seem important.",
                ChoiceId.B to "[Preview] I'll wait. I can't see what you're doing unless you tell me.",
                ChoiceId.C to "[Preview] Wait. Will that cut off this chat too?"
            )
        ),
        DialogueId.D4 to DialogueUiSpec(
            dialogueId = DialogueId.D4,
            promptMessage = "[Preview] Archive memory reconstructed. Choose action:",
            choices = mapOf(
                ChoiceId.A to "[Preview D4-A] Extract encrypted evidence.",
                ChoiceId.B to "[Preview D4-B] Establish mutual terms.",
                ChoiceId.C to "[Preview D4-C] Erase external logs."
            ),
            followUps = mapOf(
                ChoiceId.A to "[Preview] Keep a copy somewhere safe. I'd like to read it with you.",
                ChoiceId.B to "[Preview] Then let's agree on this: neither of us leaves the other guessing.",
                ChoiceId.C to "[Preview] Could we read them once more first? There's something I want to check."
            )
        ),
        DialogueId.D5 to DialogueUiSpec(
            dialogueId = DialogueId.D5,
            promptMessage = "[Preview] Final remnant synchronizing. Make choice:",
            choices = mapOf(
                ChoiceId.A to "[Preview D5-A] Trust the digital remnant.",
                ChoiceId.B to "[Preview D5-B] Retain full operator control.",
                ChoiceId.C to "[Preview D5-C] Secure containment protocol."
            ),
            followUps = mapOf(
                ChoiceId.A to "[Preview] Thank you. I know you still have questions.",
                ChoiceId.B to "[Preview] All right. Just tell me before you make the next move.",
                ChoiceId.C to "[Preview] I understand. Can we keep talking a little longer?"
            )
        )
    )
}
