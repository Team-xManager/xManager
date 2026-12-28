package com.xc3fff0e.xmanager.domain.model

enum class BuildTag {
    LATEST,
    RECENT,
    OLDER,
}

private const val RECENT_WINDOW = 2

fun buildTagFor(index: Int): BuildTag = when {
    index <= 0 -> BuildTag.LATEST
    index <= RECENT_WINDOW -> BuildTag.RECENT
    else -> BuildTag.OLDER
}
