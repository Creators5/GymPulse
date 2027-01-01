package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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
        val SELECTED_TARGET_MEMBER_UID = stringPreferencesKey("selected_target_member_uid")
    }

    val activeRoleFlow: Flow<UserRole> = context.gymPulseDataStore.data.map { prefs ->
        when (prefs[Keys.ACTIVE_ROLE]) {
            UserRole.MEMBER.name -> UserRole.MEMBER
            else -> UserRole.OWNER
        }
    }

    val selectedTargetMemberUidFlow: Flow<String> = context.gymPulseDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_TARGET_MEMBER_UID] ?: ""
    }

    suspend fun setActiveRole(role: UserRole) {
        context.gymPulseDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ROLE] = role.name
        }
    }

    suspend fun setSelectedTargetMemberUid(memberUid: String) {
        context.gymPulseDataStore.edit { prefs ->
            if (memberUid.isBlank()) {
                prefs.remove(Keys.SELECTED_TARGET_MEMBER_UID)
            } else {
                prefs[Keys.SELECTED_TARGET_MEMBER_UID] = memberUid
            }
        }
    }
}
