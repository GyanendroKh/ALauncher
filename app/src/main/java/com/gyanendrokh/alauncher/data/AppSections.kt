package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity
import java.util.Locale

/** The place in a sorted list where the apps starting with [letter] begin. */
data class AppSection(val letter: Char, val index: Int)

/** Everything that doesn't start with a letter. */
private const val OTHER = '#'

private fun AppEntity.section(): Char =
    label.trim().normalized().firstOrNull()?.takeIf { it.isLetter() }
        ?.toString()?.uppercase(Locale.ROOT)?.first() ?: OTHER

/** Sorts like a dictionary, where accents don't matter. Digits and symbols come first. */
fun List<AppEntity>.sortedByLabel(): List<AppEntity> =
    map { Triple(it, it.section() != OTHER, it.label.trim().normalized()) }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { it.first }

/** The sections of apps that are [sortedByLabel]. */
fun List<AppEntity>.sections(): List<AppSection> =
    mapIndexed { index, app -> AppSection(app.section(), index) }.distinctBy { it.letter }
