package dev.jelan.jemci.playback

import android.content.Context

/**
 * What this phone is called in Spotify's device list: the phone's own name,
 * as its owner set it in the system, and the app's after it, so two phones
 * running Jemci are told apart ("OnePlus 8T (Jemci)" and "Phone (3a) (Jemci)")
 * rather than both reading "Jemci".
 */
object ConnectName {
    fun of(context: Context): String {
        val phone = runCatching {
            android.provider.Settings.Global.getString(context.contentResolver, "device_name")
        }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            ?: listOfNotNull(android.os.Build.MANUFACTURER?.replaceFirstChar { it.uppercase() }, android.os.Build.MODEL)
                .joinToString(" ").trim().ifEmpty { "Android" }
        return "$phone (Jemci)"
    }
}
