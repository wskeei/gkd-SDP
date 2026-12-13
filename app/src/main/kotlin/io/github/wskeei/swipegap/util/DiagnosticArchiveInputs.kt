package io.github.wskeei.swipegap.util

import java.io.File

/** Omit known-empty folders only. A directory that cannot be listed is not known to be empty. */
internal fun nonEmptyDiagnosticFolders(folders: List<File>): List<File> =
    folders.filter { folder -> folder.list()?.isNotEmpty() != false }
