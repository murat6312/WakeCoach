package com.mehmetmetintekin.gorevlialarm.ring.missions

import java.text.Normalizer
import java.util.Locale

/**
 * Is [typed] the sentence on the screen? Capitals, punctuation, spaces and accents do not
 * matter (Turkish I, İ, ı and i count as one letter), and one slip of the finger is forgiven.
 */
fun phraseMatches(typed: String, expected: String): Boolean {
    val a = letters(typed)
    val b = letters(expected)
    return a.isNotEmpty() && withinOneEdit(a, b)
}

private fun letters(text: String): String =
    Normalizer.normalize(text.replace('ı', 'i').replace('İ', 'i'), Normalizer.Form.NFD)
        .lowercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }

private fun withinOneEdit(a: String, b: String): Boolean {
    if (a.length > b.length) return withinOneEdit(b, a)
    if (b.length - a.length > 1) return false
    val same = a.commonPrefixWith(b).length
    if (same == a.length) return true
    // Skip the letter that differs (or the extra one); the rest must be identical.
    return b.substring(same + 1) == a.substring(if (a.length == b.length) same + 1 else same)
}
