// Android versions that don't know the categories of apps don't use them.
@file:SuppressLint("InlinedApi")

package com.gyanendrokh.alauncher.data

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import androidx.core.net.toUri

/** Words that find apps by what they are for, together with a way to recognize those apps. */
private class Purpose(
    val keywords: Set<String>,
    /** An app is included when it handles one of these. */
    val intents: List<Intent> = emptyList(),
    /** An app is included when it declares this category. */
    val category: Int? = null
)

private fun main(category: String) = Intent(Intent.ACTION_MAIN).addCategory(category)

// The words are only in English, and in lowercase.
private val purposes: List<Purpose> by lazy {
    listOf(
        Purpose(
            setOf("browser", "web", "internet"),
            listOf(
                Intent(Intent.ACTION_VIEW, "http://example.com".toUri())
                    .addCategory(Intent.CATEGORY_BROWSABLE)
            )
        ),
        Purpose(
            setOf("email", "mail"),
            listOf(Intent(Intent.ACTION_SENDTO, "mailto:".toUri()), main(Intent.CATEGORY_APP_EMAIL))
        ),
        Purpose(
            setOf("music", "audio", "songs"),
            listOf(main(Intent.CATEGORY_APP_MUSIC)),
            ApplicationInfo.CATEGORY_AUDIO
        ),
        Purpose(
            setOf("messages", "sms", "text"),
            listOf(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()))
        ),
        Purpose(
            setOf("phone", "call", "dialer"),
            listOf(Intent(Intent.ACTION_DIAL))
        ),
        Purpose(setOf("contacts", "people"), listOf(main(Intent.CATEGORY_APP_CONTACTS))),
        Purpose(
            setOf("camera"),
            listOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        ),
        Purpose(
            setOf("photos", "gallery", "pictures"),
            listOf(main(Intent.CATEGORY_APP_GALLERY)),
            ApplicationInfo.CATEGORY_IMAGE
        ),
        Purpose(
            setOf("video", "movies"),
            category = ApplicationInfo.CATEGORY_VIDEO
        ),
        Purpose(
            setOf("maps", "navigation"),
            listOf(main(Intent.CATEGORY_APP_MAPS), Intent(Intent.ACTION_VIEW, "geo:0,0".toUri())),
            ApplicationInfo.CATEGORY_MAPS
        ),
        Purpose(
            setOf("games"),
            category = ApplicationInfo.CATEGORY_GAME
        ),
        Purpose(
            setOf("news"),
            category = ApplicationInfo.CATEGORY_NEWS
        ),
        Purpose(
            setOf("calendar", "events"),
            listOf(main(Intent.CATEGORY_APP_CALENDAR))
        ),
        Purpose(
            setOf("clock", "alarm", "timer"),
            listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        ),
        Purpose(setOf("calculator"), listOf(main(Intent.CATEGORY_APP_CALCULATOR))),
        Purpose(setOf("store"), listOf(main(Intent.CATEGORY_APP_MARKET)))
    )
}

/** Knows which apps are for what. Reflects the apps that are installed when it is created. */
class AppKeywords(packageManager: PackageManager) {

    private val byPackage: Map<String, Set<String>> = buildMap<String, MutableSet<String>> {
        for (purpose in purposes) {
            for (intent in purpose.intents) {
                packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL).forEach {
                    getOrPut(it.activityInfo.packageName) { mutableSetOf() } += purpose.keywords
                }
            }
        }
    }

    fun of(app: ApplicationInfo): Set<String> {
        val declared = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            purposes.filter { it.category == app.category }.flatMap { it.keywords }
        } else {
            emptyList()
        }

        return byPackage[app.packageName].orEmpty() + declared
    }
}
