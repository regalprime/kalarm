package com.king.kalarm.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path.Companion.toPath
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

fun createDatabase(): AppDatabase =
    Room.databaseBuilder<AppDatabase>("${documentsPath()}/$DATABASE_NAME").buildDatabase()

fun createPreferences(): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath { "${documentsPath()}/$PREFERENCES_NAME".toPath() }

@OptIn(ExperimentalForeignApi::class)
private fun documentsPath(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    return checkNotNull(url?.path)
}
