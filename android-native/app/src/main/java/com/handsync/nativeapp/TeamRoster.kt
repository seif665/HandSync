package com.handsync.nativeapp

import android.content.Context
import org.json.JSONObject

data class TeamMember(
    val name: String,
    val number: String,
    val pattern: String,
    val photo: String? = null
)

/**
 * The team list comes from assets/team.json so the team can fill in their own names,
 * numbers and photos without touching code.
 *
 * Pattern is five letters, thumb to pinky: U = finger up, D = finger down.
 */
object TeamRoster {

    fun load(context: Context): List<TeamMember> {
        val text = try {
            context.assets.open("team.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            return emptyList()
        }
        return try {
            val root = JSONObject(text)
            val members = root.optJSONArray("members") ?: return emptyList()
            (0 until members.length()).mapNotNull { i ->
                val item = members.optJSONObject(i) ?: return@mapNotNull null
                val pattern = item.optString("pattern", "").uppercase()
                if (pattern.length != 5) return@mapNotNull null
                TeamMember(
                    name = item.optString("name", "Unnamed"),
                    number = item.optString("number", ""),
                    pattern = pattern,
                    photo = item.optString("photo", "").ifBlank { null }
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun match(members: List<TeamMember>, pattern: String): TeamMember? =
        members.firstOrNull { it.pattern == pattern }
}
