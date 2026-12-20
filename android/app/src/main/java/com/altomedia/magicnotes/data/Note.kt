package com.altomedia.magicnotes.data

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
    var updatedAt: Long,
    var folder: String = "",
    var tags: String = "",
    var deletedAt: Long? = null,
    var reminderAt: Long? = null,
    var isPrivate: Boolean = false
)
