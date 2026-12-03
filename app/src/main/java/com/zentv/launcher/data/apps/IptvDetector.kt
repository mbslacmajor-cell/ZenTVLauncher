package com.zentv.launcher.data.apps

/**
 * Détection heuristique des applications IPTV (noms de paquets connus + mots-clés).
 * L'utilisateur peut toujours ajouter / retirer une application manuellement.
 */
object IptvDetector {

    private val knownPackages = setOf(
        "ar.tvplayer.tv",                       // TiviMate
        "com.nst.iptvsmarterstvbox",            // IPTV Smarters Pro
        "com.nathnetwork.xciptv",               // XCIPTV
        "studio.scillarium.ottnavigator",       // OTT Navigator
        "com.niklabs.pp",                       // Perfect Player
        "se.hedekonsult.sparkle",               // Sparkle TV
        "ru.iptvremote.android.iptv",           // IPTV (Alexander Sofronov)
        "com.ottplay.ottplay",                  // OttPlay
        "com.stbemu.stbemu",                    // StbEmu
        "com.televizo.app",
    )

    private val tokens = listOf(
        "iptv", "m3u", "xtream", "tivimate", "smarters", "televizo", "xciptv",
        "stbemu", "perfectplayer", "perfect player", "ottnavigator", "ott navigator",
        "ottplayer", "ott player", "ottplay", "implayer", "duplexplay", "duplex play",
        "iboplayer", "ibo player", "ibopro", "bobplayer", "bob player", "flixiptv",
        "setiptv", "ssiptv", "lazyiptv", "gse smart", "smartone", "sparkle tv",
        "net iptv", "hot iptv", "xtv", "live tv", "livetv",
    )

    private val wordRegex = Regex("""(^|[^a-z])(ott|stb|ibo)([^a-z]|$)""")

    fun isIptv(packageName: String, label: String): Boolean {
        if (packageName in knownPackages) return true
        val haystack = "${packageName.lowercase()} ${label.lowercase()}"
        if (tokens.any { haystack.contains(it) }) return true
        return wordRegex.containsMatchIn(label.lowercase())
    }
}
