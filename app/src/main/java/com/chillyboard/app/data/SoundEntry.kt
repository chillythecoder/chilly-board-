package com.chillyboard.app.data

data class SoundEntry(
    val id: String,
    val name: String,
    val fileName: String,
    val durationMs: Long,
    val volume: Float,
    val loop: Boolean,
    val shortcutKeyCode: Int = 0,
)
