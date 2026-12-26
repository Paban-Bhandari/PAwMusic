package com.pawmusic.player.data.datastore

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPreferencesTest {
    @Test
    fun autoSyncDefaultsToEnabled() {
        assertTrue(mutablePreferencesOf().autoSyncEnabled())
    }

    @Test
    fun autoSyncCanBeDisabled() {
        val preferences = mutablePreferencesOf(
            booleanPreferencesKey("auto_sync") to false,
        )

        assertFalse(preferences.autoSyncEnabled())
    }

    @Test
    fun advancingStateVersionKeepsSelectedFolderAcrossRepeatedLaunches() {
        val folderUriKey = stringPreferencesKey("folder_uri")
        val stateVersionKey = intPreferencesKey("state_version")
        val installMarkerKey = longPreferencesKey("install_marker")
        val folderUri = "content://com.android.externalstorage.documents/tree/primary%3AMusic"
        val preferences = mutablePreferencesOf(
            folderUriKey to folderUri,
            stateVersionKey to 1,
            installMarkerKey to 1L,
        )

        advanceStateVersion(preferences)
        advanceStateVersion(preferences)

        assertEquals(folderUri, preferences[folderUriKey])
        assertEquals(2, preferences[stateVersionKey])
        assertNull(preferences[installMarkerKey])
    }
}
