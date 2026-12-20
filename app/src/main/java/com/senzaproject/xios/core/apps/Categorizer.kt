package com.senzaproject.xios.core.apps

import android.content.pm.ApplicationInfo
import com.senzaproject.xios.core.model.AppCategory

/** Kategori otomatis lewat ApplicationInfo.category, dengan peta paket manual sebagai cadangan. */
object Categorizer {

    private val manual: Map<String, AppCategory> = buildMap {
        listOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thunderdog.challegram",
            "com.instagram.android", "com.facebook.katana", "com.facebook.orca", "com.twitter.android",
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.discord", "com.snapchat.android",
            "jp.naver.line.android", "com.linkedin.android", "com.reddit.frontpage", "org.signal.android",
            "com.google.android.apps.messaging", "com.google.android.apps.dynamite", "com.threads.android",
            "com.samsung.android.messaging", "com.android.mms"
        ).forEach { put(it, AppCategory.SOCIAL) }
        listOf(
            "com.google.android.youtube", "com.netflix.mediaclient", "com.spotify.music", "com.google.android.apps.youtube.music",
            "org.videolan.vlc", "com.disney.disneyplus", "com.vidio.android", "com.soundcloud.android",
            "com.amazon.avod.thirdpartyclient", "tv.twitch.android.app", "com.google.android.videos"
        ).forEach { put(it, AppCategory.ENTERTAINMENT) }
        listOf(
            "com.google.android.apps.docs", "com.google.android.gm", "com.microsoft.office.word", "com.microsoft.office.excel",
            "com.microsoft.office.powerpoint", "com.microsoft.office.outlook", "com.google.android.calendar",
            "com.google.android.keep", "com.notion.id", "com.slack", "us.zoom.videomeet", "com.google.android.apps.meetings",
            "com.microsoft.teams", "com.dropbox.android", "com.google.android.apps.tasks"
        ).forEach { put(it, AppCategory.PRODUCTIVITY) }
        listOf(
            "com.google.android.apps.maps", "com.gojek.app", "com.grabtaxi.passenger", "com.traveloka.android",
            "com.tiket.gits", "com.booking", "com.airbnb.android", "com.waze", "com.ubercab"
        ).forEach { put(it, AppCategory.TRAVEL) }
        listOf(
            "com.tokopedia.tkpd", "com.shopee.id", "com.lazada.android", "com.bukalapak.android", "com.amazon.mShop.android.shopping",
            "id.dana", "com.gojek.gopay", "ovo.id", "com.bca", "id.co.bri.brimo", "com.mandiri.livin", "com.paypal.android.p2pmobile"
        ).forEach { put(it, AppCategory.SHOPPING) }
        listOf(
            "com.google.android.apps.magazines", "com.google.android.apps.podcasts", "com.detik.android", "com.kompas.android"
        ).forEach { put(it, AppCategory.INFO) }
    }

    private val keywords: List<Pair<List<String>, AppCategory>> = listOf(
        listOf("camera", "gallery", "photo", "photos", "editor", "video", "snap") to AppCategory.CREATIVITY,
        listOf("game", "games", "gaming") to AppCategory.GAMES,
        listOf("music", "player", "radio", "podcast", "tv") to AppCategory.ENTERTAINMENT,
        listOf("map", "maps", "travel", "taxi", "ride", "flight") to AppCategory.TRAVEL,
        listOf("bank", "pay", "wallet", "shop", "store", "market") to AppCategory.SHOPPING,
        listOf("news", "weather", "cuaca", "berita") to AppCategory.INFO,
        listOf("office", "docs", "note", "notes", "calendar", "mail", "email", "drive", "task") to AppCategory.PRODUCTIVITY,
        listOf(
            "settings", "calculator", "clock", "files", "filemanager", "contacts", "dialer", "phone", "stk",
            "launcher", "systemui", "packageinstaller", "vending", "recorder", "compass", "browser", "chrome"
        ) to AppCategory.UTILITIES,
        listOf("chat", "messenger", "social", "messag", "sms") to AppCategory.SOCIAL
    )

    fun categorize(packageName: String, androidCategory: Int): AppCategory {
        manual[packageName]?.let { return it }
        val fromSystem = when (androidCategory) {
            ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> AppCategory.ENTERTAINMENT
            ApplicationInfo.CATEGORY_IMAGE -> AppCategory.CREATIVITY
            ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> AppCategory.INFO
            ApplicationInfo.CATEGORY_MAPS -> AppCategory.TRAVEL
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
            else -> null
        }
        if (fromSystem != null) return fromSystem
        val tokens = packageName.lowercase().split('.', '_', '-')
        for ((words, category) in keywords) {
            if (tokens.any { token -> words.any { w -> token == w || (w.length >= 5 && token.contains(w)) } }) return category
        }
        return AppCategory.OTHER
    }
}
