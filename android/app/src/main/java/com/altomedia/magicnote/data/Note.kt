package com.altomedia.magicnote.data

data class Note(
    val id: String,
    var title: String,
    var contentJson: String,
    var plainText: String,
    var bgColor: String,
    var bgPattern: String,
    var font: String,
    var pinned: Boolean,
    val createdAt: Long,
    var updatedAt: Long
)
