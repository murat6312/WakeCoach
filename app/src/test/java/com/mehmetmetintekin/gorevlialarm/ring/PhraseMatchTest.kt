package com.mehmetmetintekin.gorevlialarm.ring

import com.mehmetmetintekin.gorevlialarm.ring.missions.phraseMatches
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Half asleep at six in the morning, a comma must not keep the alarm ringing. */
class PhraseMatchTest {

    private fun accepts(expected: String, vararg typed: String) =
        typed.forEach { assertTrue("“$it” for “$expected”", phraseMatches(it, expected)) }

    private fun rejects(expected: String, vararg typed: String) =
        typed.forEach { assertFalse("“$it” for “$expected”", phraseMatches(it, expected)) }

    @Test
    fun turkishCapitalsAreTheSameLetters() =
        accepts("Küçük bir zafer: yataktan çıktım", "KÜÇÜK BİR ZAFER: YATAKTAN ÇIKTIM", "küçük bir zafer: yataktan çıktım")

    @Test
    fun punctuationIsOptional() =
        accepts("Şimdi kalk, akşam kendine teşekkür et", "şimdi kalk akşam kendine teşekkür et", "Şimdi kalk. Akşam kendine teşekkür et!")

    @Test
    fun aKeyboardWithoutTurkishLettersIsEnough() =
        accepts("Güçlü sabahlar güçlü günler kurar", "guclu sabahlar guclu gunler kurar")

    @Test
    fun oneWrongMissingOrExtraLetterIsForgiven() =
        accepts("Bahane yok, gün başladı", "bahane yok gun basldi", "bahane yok gün başladıı", "bahane yok gün baçladı", "bahaneyok gün başladı")

    @Test
    fun anythingElseIsNotTheSentence() {
        rejects("Bahane yok, gün başladı", "", "   ", "bahane", "bahane yok", "bahane var gün bitti", "asdf")
        rejects("I am awake and today is mine", "I am awake", "I am asleep and today is mine")
    }
}
