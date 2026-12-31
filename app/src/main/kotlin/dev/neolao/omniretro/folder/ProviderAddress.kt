package dev.neolao.omniretro.folder

import android.content.ContentResolver
import android.net.Uri

/** False for a `file:` address: a picker app that answers one points at a file only this app can open. */
internal fun isFromProvider(uri: Uri): Boolean = uri.scheme == ContentResolver.SCHEME_CONTENT
