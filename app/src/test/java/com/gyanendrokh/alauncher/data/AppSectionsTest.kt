package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSectionsTest {

    private fun apps(vararg labels: String) =
        labels.map { AppEntity(label = it, packageName = it, activityName = "") }

    @Test
    fun `sorts by letter without minding case and accents`() {
        val sorted = apps("Zoom", "~tilde", "eBay", "Éditeur", "2048", "Ear", "Яндекс").sortedByLabel()

        assertEquals(
            listOf("2048", "~tilde", "Ear", "eBay", "Éditeur", "Zoom", "Яндекс"),
            sorted.map { it.label }
        )
    }

    @Test
    fun `each letter has one section, where its apps begin`() {
        val sorted = apps("2048", "~tilde", "Ear", "eBay", "Éditeur", "Zoom", "Яндекс").sortedByLabel()

        assertEquals(
            listOf(AppSection('#', 0), AppSection('E', 2), AppSection('Z', 5), AppSection('Я', 6)),
            sorted.sections()
        )
        assertEquals(emptyList<AppSection>(), emptyList<AppEntity>().sections())
    }
}
