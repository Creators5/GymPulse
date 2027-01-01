package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gymPulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gympulse_preferences"
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
        val ACTIVE_MEMBER_ID = longPreferencesKey("active_member_id")
        val LOGGED_IN_USER_ID = longPreferencesKey("logged_in_user_id")
    }

    val activeRoleFlow: Flow<UserRole> = context.gymPulseDataStore.data.map { prefs ->
        when (prefs[Keys.ACTIVE_ROLE]) {
            UserRole.MEMBER.name -> UserRole.MEMBER
            else -> UserRole.OWNER
        }
    }

    val activeMemberIdFlow: Flow<Long> = context.gymPulseDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_MEMBER_ID] ?: 1L
    }

    val loggedInUserIdFlow: Flow<Long> = context.gymPulseDataStore.data.map { prefs ->
        prefs[Keys.LOGGED_IN_USER_ID] ?: -1L
    }

    suspend fun setActiveRole(role: UserRole) {
        context.gymPulseDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROLE] = role.name
        }
    }

    suspend fun setActiveMemberId(memberId: Long) {
        context.gymPulseDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_MEMBER_ID] = memberId
        }
    }

    suspend fun setLoggedInUserId(userId: Long?) {
        context.gymPulseDataStore.edit { prefs ->
            if (userId == null) {
                prefs.remove(Keys.LOGGED_IN_USER_ID)
            } else {
                prefs[Keys.LOGGED_IN_USER_ID] = userId
            }
        }
    }
}
