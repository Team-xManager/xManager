package com.xc3fff0e.xmanager.domain.model

/**
 * How fresh a build is inside its own app row.
 *
 * The catalogue is sorted newest first, and every file in the bucket was
 * uploaded in the same batch, so upload timestamps cannot tell builds apart.
 * The tag therefore comes from the build's position in that newest-first list:
 * the top build is [LATEST], the next couple are [RECENT], the rest [OLDER].
 */
enum class BuildTag {
    LATEST,
    RECENT,
    OLDER,
}

/** Number of builds after the newest one that still count as recent. */
private const val RECENT_WINDOW = 2

/** Position 0 is the newest build; positions 1..2 are recent; the rest older. */
fun buildTagFor(index: Int): BuildTag = when {
    index <= 0 -> BuildTag.LATEST
    index <= RECENT_WINDOW -> BuildTag.RECENT
    else -> BuildTag.OLDER
}
