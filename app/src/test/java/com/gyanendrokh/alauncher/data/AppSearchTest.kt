package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppSearchTest {

    private fun apps(vararg labels: String) =
        labels.map { AppEntity(label = it, packageName = it, activityName = it) }

    @Test
    fun `match quality depends on where the query is found`() {
        assertEquals(MatchQuality.LabelPrefix, matchLabel("Google Maps", "goo"))
        assertEquals(MatchQuality.LabelPrefix, matchLabel("Google Maps", "google m"))
        assertEquals(MatchQuality.WordPrefix, matchLabel("Google Maps", "MA"))
        assertEquals(MatchQuality.WordPrefix, matchLabel("YouTube", "tube"))
        assertEquals(MatchQuality.Initials, matchLabel("Google Maps", "gm"))
        assertEquals(MatchQuality.Contains, matchLabel("Google Maps", "oog"))
        assertNull(matchLabel("Google Maps", "x"))
    }

    @Test
    fun `a space starts the next word`() {
        assertEquals(MatchQuality.WordPrefix, matchLabel("Google Maps", "g m"))
        assertEquals(MatchQuality.WordPrefix, matchLabel("Google Play Music", "g mu"))
        assertEquals(MatchQuality.WordPrefix, matchLabel("YouTube Music", "tube m"))
        assertEquals(MatchQuality.LabelPrefix, matchLabel("Google Maps", "g "))
        assertNull(matchLabel("Google Maps", "m g"))
        assertNull(matchLabel("Maps", "m m"))
    }

    @Test
    fun `blank queries match nothing`() {
        assertNull(matchLabel("Maps", ""))
        assertNull(matchLabel("Maps", "  "))
    }

    @Test
    fun `accents are ignored`() {
        assertEquals(MatchQuality.LabelPrefix, matchLabel("Éditeur", "ed"))
        assertEquals(MatchQuality.LabelPrefix, matchLabel("Editor", "éd"))
    }

    @Test
    fun `best matches come first and ties keep their order`() {
        val result = apps("Gmail", "Maps", "Google Maps", "Messages").search("m")

        assertEquals(
            listOf("Maps", "Messages", "Google Maps", "Gmail"),
            result.map { it.label }
        )
    }

    @Test
    fun `apps are also found by what they are for`() {
        val spotify = AppEntity("Spotify", "spotify", "", keywords = setOf("music", "audio"))
        val apps = listOf(spotify) + apps("Album", "YT Music", "Maps")

        fun labels(query: String) = apps.search(query).map { it.label }

        assertEquals(listOf("YT Music", "Spotify"), labels("mus"))
        assertEquals(listOf("Maps", "YT Music", "Spotify", "Album"), labels("m"))
        assertEquals(listOf("Spotify"), labels("spot"))
        // Unlike a label, a keyword has to start with the query.
        assertEquals(listOf("YT Music"), labels("usi"))
    }

    @Test
    fun `matches that are too weak are left out`() {
        val result = apps("Gmail", "Maps").search("m", worst = MatchQuality.Initials)

        assertEquals(listOf("Maps"), result.map { it.label })
    }
}
