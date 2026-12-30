package com.gyanendrokh.alauncher.data

import com.gyanendrokh.alauncher.model.AppEntity

/** How many of [count] apps come before the button for all apps, which is in the middle. */
fun appsBeforeDrawerButton(count: Int): Int = (count + 1) / 2

/**
 * The dock after [app] was dropped on it. An app that is already in the dock moves. A new one is
 * inserted, or replaces the app below it when the dock already has [maxSize] apps.
 *
 * @param position from 0 at the start of the dock to 1 at its end
 */
fun List<AppEntity>.withDropped(app: AppEntity, position: Float, maxSize: Int): List<AppEntity> {
    val others = filter { it.key != app.key }
    val replaces = others.size >= maxSize
    val newSize = if (replaces) others.size else others.size + 1

    val cells = newSize + 1
    val cell = position * cells
    val button = appsBeforeDrawerButton(newSize)

    // The cell of the button isn't available. Its halves belong to the apps next to it.
    val index = when (val touched = cell.toInt().coerceIn(0, cells - 1)) {
        button -> if (cell - button < 0.5f) button - 1 else button
        else -> if (touched < button) touched else touched - 1
    }.coerceIn(0, newSize - 1)

    return others.toMutableList().apply { if (replaces) set(index, app) else add(index, app) }
}
