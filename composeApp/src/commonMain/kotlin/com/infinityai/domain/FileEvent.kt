package com.infinityai.domain

sealed class FileEvent {
    data class Created(val path: String) : FileEvent()

    data class Modified(val path: String) : FileEvent()

    data class Deleted(val path: String) : FileEvent()
}
