package com.jomusic.app.data

data class Track(
    val id: String,
    val url: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Long = 0L,
    val isLocal: Boolean = false
)

data class PlaylistCard(
    val url: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String
)

data class LanguageOption(
    val id: String,
    val label: String,
    val queryPrefix: String
)

val LANGUAGES = listOf(
    LanguageOption("all", "All", "top music hits"),
    LanguageOption("english", "English", "English hit songs"),
    LanguageOption("hindi", "Hindi", "Hindi Bollywood hit songs"),
    LanguageOption("malayalam", "Malayalam", "Malayalam hit songs"),
    LanguageOption("tamil", "Tamil", "Tamil hit songs"),
    LanguageOption("telugu", "Telugu", "Telugu hit songs"),
    LanguageOption("punjabi", "Punjabi", "Punjabi hit songs"),
    LanguageOption("kannada", "Kannada", "Kannada hit songs"),
    LanguageOption("korean", "Korean", "K-Pop hit songs"),
    LanguageOption("spanish", "Spanish", "Spanish Latin hit songs")
)
