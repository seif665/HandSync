package com.handsync.nativeapp

import android.content.Context
import org.json.JSONObject

data class SignLetter(val letter: String, val pattern: String)

/**
 * Letter mapping for finger spelling, loaded from assets/signs.json so the alphabet can be
 * replaced without touching code. The file also names the spoken language.
 */
object SignAlphabet {

    data class Alphabet(val name: String, val locale: String, val letters: List<SignLetter>)

    fun load(context: Context): Alphabet {
        val text = try {
            context.assets.open("signs.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            return Alphabet("none", "en", emptyList())
        }
        return try {
            val root = JSONObject(text)
            val array = root.optJSONArray("letters")
            val letters = if (array == null) emptyList() else (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                val letter = item.optString("letter", "")
                val pattern = item.optString("pattern", "").uppercase()
                if (letter.isBlank() || pattern.length != 5) return@mapNotNull null
                SignLetter(letter, pattern)
            }
            Alphabet(root.optString("alphabet", "custom"), root.optString("locale", "en"), letters)
        } catch (e: Exception) {
            Alphabet("none", "en", emptyList())
        }
    }

    fun letterFor(alphabet: Alphabet, pattern: String): String? =
        alphabet.letters.firstOrNull { it.pattern == pattern }?.letter
}

/** The word being spelled, with the edits a person needs while spelling. */
class WordBuffer(private val maxLength: Int = 40) {

    private val letters = mutableListOf<String>()

    fun add(letter: String) {
        if (letter.isBlank()) return
        if (letters.size >= maxLength) return
        letters.add(letter)
    }

    fun space() {
        if (letters.isEmpty()) return
        if (letters.last() == " ") return
        if (letters.size >= maxLength) return
        letters.add(" ")
    }

    fun backspace() {
        if (letters.isNotEmpty()) letters.removeAt(letters.lastIndex)
    }

    fun clear() = letters.clear()

    fun text(): String = letters.joinToString("").trim()

    fun raw(): String = letters.joinToString("")
}
