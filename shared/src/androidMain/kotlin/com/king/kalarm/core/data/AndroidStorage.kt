package com.king.kalarm.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room

fun createDatabase(context: Context): AppDatabase =
    Room.databaseBuilder<AppDatabase>(context, DATABASE_NAME).buildDatabase()

fun createPreferences(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create { context.filesDir.resolve(PREFERENCES_NAME) }
