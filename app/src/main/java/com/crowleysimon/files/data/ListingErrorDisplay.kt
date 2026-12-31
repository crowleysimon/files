package com.crowleysimon.files.data

import android.content.Context
import com.crowleysimon.files.R

fun ListingError.display(context: Context): String = context.getString(
    when (this) {
        ListingError.Unreadable -> R.string.listing_unreadable
        ListingError.NotDirectory -> R.string.listing_not_directory
        ListingError.Unavailable -> R.string.listing_media_unavailable
    },
)
