package dev.neolao.omniretro

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** The content address of [file], which the app's file provider shares (the folders are in `res/xml/shared_files.xml`). */
fun sharedFileUri(
    context: Context,
    file: File,
): Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
