package com.example.containment.story

import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.Collections

/** Validated aggregate data. Account counts refer to Firestore account roots. */
class EndingStatsAggregate private constructor(
    val schemaVersion: Int,
    val generatedAt: Instant,
    val registeredUsers: Long,
    val usersWithConfirmedSave: Long,
    val usersWithoutConfirmedSave: Long,
    val usersWithClear: Long,
    val totalCompletedRuns: Long,
    val completedRunsByEnding: Map<EndingId, Long>,
    val endingPlayerCounts: Map<EndingId, Long>,
    val confirmedSaveEndingPlayerCounts: Map<EndingId, Long>,
    val totalEndingDiscoveries: Long,
) {
    val hasDiscoveries: Boolean
        get() = totalEndingDiscoveries > 0

    /** Messages identify the failed contract without exposing input data. */
    class ValidationException internal constructor(message: String) : IllegalArgumentException(message)

    companion object {
        private const val SCHEMA_VERSION = 1
        private val fields = setOf(
            "schema_version", "generated_at", "registered_users", "users_with_confirmed_save",
            "users_without_confirmed_save", "users_with_clear", "total_completed_runs",
            "total_ending_discoveries", "completed_runs_by_ending", "ending_player_counts",
            "confirmed_save_ending_player_counts",
        )

        // The platform JSON reader accepts non-JSON syntax such as unquoted keys
        // and octal literals. V1 uses only objects, strings, and decimal integers.
        private const val STRING_TOKEN = """"(?:[^"\\\x00-\x1f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*+""""
        private const val INTEGER_TOKEN = "-?(?:0|[1-9][0-9]*)"
        private const val SPACE = """[ \t\r\n]*"""
        private const val KEY = "$STRING_TOKEN$SPACE:$SPACE"
        private const val SCALAR = "(?:$STRING_TOKEN|$INTEGER_TOKEN)"
        private const val ENDING_MEMBER = "$KEY$SCALAR"
        private const val ENDING_OBJECT = """\{$SPACE(?:$ENDING_MEMBER(?:$SPACE,$SPACE$ENDING_MEMBER)*+)?$SPACE\}"""
        private const val ROOT_MEMBER = "$KEY(?:$ENDING_OBJECT|$SCALAR)"
        private val aggregateSyntax = Regex("""$SPACE\{$SPACE(?:$ROOT_MEMBER(?:$SPACE,$SPACE$ROOT_MEMBER)*+)?$SPACE\}$SPACE""")
        private val stringOrKey = Regex("$STRING_TOKEN(?:$SPACE(:))?")

        /** Parses the aggregate JSON delivered by a statistics provider. */
        fun parse(payload: String): EndingStatsAggregate {
            if (!aggregateSyntax.matches(payload)) invalid("Invalid aggregate JSON.")
            val json = try {
                JSONObject(payload)
            } catch (_: JSONException) {
                invalid("Invalid aggregate JSON.")
            }
            // Android's JSONObject keeps the last occurrence of a repeated key.
            val decodedMembers = json.length() + json.keys().asSequence().sumOf {
                (json.opt(it) as? JSONObject)?.length() ?: 0
            }
            val wireMembers = stringOrKey.findAll(payload).count { it.groups[1] != null }
            if (wireMembers != decodedMembers) invalid("Duplicate keys in the aggregate JSON.")
            if (json.keys().asSequence().toSet() != fields) invalid("Unexpected aggregate fields.")

            if (json.count("schema_version") != SCHEMA_VERSION.toLong()) {
                invalid("Unsupported aggregate schema version.")
            }
            val generatedAt = readTimestamp(json.opt("generated_at"))
            val registered = json.count("registered_users")
            val confirmed = json.count("users_with_confirmed_save")
            val unconfirmed = json.count("users_without_confirmed_save")
            val cleared = json.count("users_with_clear")
            val completed = json.count("total_completed_runs")
            val discoveries = json.count("total_ending_discoveries")
            val runs = json.endingCounts("completed_runs_by_ending")
            val players = json.endingCounts("ending_player_counts")
            val confirmedPlayers = json.endingCounts("confirmed_save_ending_player_counts")

            if (confirmed > registered || unconfirmed != registered - confirmed ||
                cleared > registered || cleared > completed || cleared > discoveries ||
                (cleared == 0L) != (completed == 0L)
            ) {
                invalid("Inconsistent aggregate population counts.")
            }
            if (runs.values.checkedSum() != completed || players.values.checkedSum() != discoveries) {
                invalid("Inconsistent aggregate ending totals.")
            }
            for (ending in EndingId.entries) {
                val runCount = runs.getValue(ending)
                val playerCount = players.getValue(ending)
                val confirmedCount = confirmedPlayers.getValue(ending)
                if (playerCount > cleared || playerCount > runCount ||
                    (playerCount == 0L) != (runCount == 0L) ||
                    confirmedCount > playerCount || confirmedCount > confirmed ||
                    playerCount - confirmedCount > unconfirmed
                ) {
                    invalid("Inconsistent aggregate counts for an ending.")
                }
            }

            return EndingStatsAggregate(
                schemaVersion = SCHEMA_VERSION,
                generatedAt = generatedAt,
                registeredUsers = registered,
                usersWithConfirmedSave = confirmed,
                usersWithoutConfirmedSave = unconfirmed,
                usersWithClear = cleared,
                totalCompletedRuns = completed,
                completedRunsByEnding = runs,
                endingPlayerCounts = players,
                confirmedSaveEndingPlayerCounts = confirmedPlayers,
                totalEndingDiscoveries = discoveries,
            )
        }

        private fun readTimestamp(value: Any?): Instant {
            if (value !is String || !value.endsWith('Z')) invalid("Expected a UTC generation timestamp.")
            return try {
                OffsetDateTime.parse(value).toInstant()
            } catch (_: DateTimeParseException) {
                invalid("Invalid UTC generation timestamp.")
            }
        }

        private fun JSONObject.count(key: String): Long {
            val number = when (val value = opt(key)) {
                is Int -> value.toLong()
                is Long -> value
                else -> invalid("Expected an integer for $key.")
            }
            if (number < 0) invalid("Expected a non-negative count for $key.")
            return number
        }

        private fun JSONObject.endingCounts(key: String): Map<EndingId, Long> {
            val counts = optJSONObject(key) ?: invalid("Expected an ending count object for $key.")
            if (counts.length() != EndingId.entries.size || EndingId.entries.any { !counts.has(it.name) }) {
                invalid("Expected exactly the supported ending keys for $key.")
            }
            return Collections.unmodifiableMap(EndingId.entries.associateWith { counts.count(it.name) })
        }

        private fun Collection<Long>.checkedSum(): Long {
            var total = 0L
            for (count in this) {
                if (count > Long.MAX_VALUE - total) invalid("Aggregate ending counts exceed the integer range.")
                total += count
            }
            return total
        }

        private fun invalid(message: String): Nothing = throw ValidationException(message)
    }
}
