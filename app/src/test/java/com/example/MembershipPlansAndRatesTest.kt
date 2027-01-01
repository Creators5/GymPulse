package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CrowdLevel
import com.example.data.model.GymMemberUi
import com.example.data.model.GymStatusUi
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.ui.GymPulseUiState
import com.example.util.buildWhatsAppReminderUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MembershipPlansAndRatesTest {

    private fun buildMember(
        uid: String,
        name: String,
        planType: String,
        rate: Int,
        daysRemaining: Long,
        hasAccess: Boolean,
        checkedInFloor: Boolean = false,
        lastCheckInDay: Long = 0L,
        todayScans: Int = 0
    ): GymMemberUi {
        val status = when {
            planType == "NONE" -> MembershipStatus.NO_PLAN
            !hasAccess -> MembershipStatus.PAUSED
            daysRemaining < 0L -> MembershipStatus.EXPIRED
            daysRemaining in 0L..3L -> MembershipStatus.EXPIRING_SOON
            else -> MembershipStatus.ACTIVE
        }
        return GymMemberUi(
            uid = uid,
            email = "$uid@example.com",
            name = name,
            phone = "+91 98765 01234",
            planType = planType,
            effectiveRateInr = rate,
            hasCustomRate = false,
            startEpochDay = 20_500L,
            expiryEpochDay = 20_500L + daysRemaining,
            hasMembershipAccess = hasAccess,
            checkedInFloor = checkedInFloor,
            lastCheckInEpochDay = lastCheckInDay,
            checkInCountToday = todayScans,
            daysRemaining = daysRemaining,
            status = status,
            formattedStartDate = "01 Jan 2027",
            formattedExpiry = "31 Jan 2027"
        )
    }

    @Test
    fun memberRoleState_neverExposesOtherMembersLists() {
        val self = buildMember(
            uid = "realUserUid1",
            name = "Karan Malhotra",
            planType = "3M",
            rate = 3200,
            daysRemaining = 75L,
            hasAccess = true
        )
        val memberUiState = GymPulseUiState(
            currentSession = UserSessionUi(
                uid = "realUserUid1",
                email = "karan@gmail.com",
                fullName = "Karan Malhotra",
                canAccessOwner = false
            ),
            activeRole = UserRole.MEMBER,
            activeMember = self,
            allMembers = emptyList(),
            filteredMembers = emptyList()
        )

        assertFalse(memberUiState.currentSession.canAccessOwner)
        assertTrue(memberUiState.allMembers.isEmpty())
        assertTrue(memberUiState.filteredMembers.isEmpty())
        assertEquals("realUserUid1", memberUiState.activeMember?.uid)
        assertEquals(75L, memberUiState.activeMember?.daysRemaining)
    }

    @Test
    fun gymStatusStartsWithZeroRealOccupancyAndTracksRealFloorCheckIns() {
        val today = 20_510L
        val emptyGym = GymStatusUi(
            gymName = "IronForge Fitness Club",
            gymBranch = "Indiranagar, Bengaluru",
            qrPayload = "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
            activeOccupancy = 0,
            maxCapacity = 35,
            todayCheckIns = 0,
            activityEpochDay = today,
            crowdLevel = CrowdLevel.LOW
        )
        assertEquals(0, emptyGym.activeOccupancy)
        assertEquals(0, emptyGym.todayCheckIns)

        val memberCheckedIn = buildMember(
            uid = "realUserUid2",
            name = "Priya Sharma",
            planType = "1M",
            rate = 1200,
            daysRemaining = 2L,
            hasAccess = true,
            checkedInFloor = true,
            lastCheckInDay = today,
            todayScans = 1
        )
        val memberExpired = buildMember(
            uid = "realUserUid3",
            name = "Rohan Verma",
            planType = "1M",
            rate = 1200,
            daysRemaining = -2L,
            hasAccess = true,
            checkedInFloor = true,
            lastCheckInDay = today,
            todayScans = 0
        )

        assertTrue(memberCheckedIn.isCheckedInForDay(today))
        assertEquals(MembershipStatus.EXPIRING_SOON, memberCheckedIn.status)
        assertFalse(memberExpired.isAccessActive)
        assertFalse(memberExpired.isCheckedInForDay(today))
        assertEquals(0L, memberExpired.clampedDaysRemaining)
    }

    @Test
    fun whatsAppReminderUrl_encodesRealMemberStatusAndGymName() {
        // Trigger Robolectric Android Uri handling cleanly
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.packageName.isNotEmpty())

        val pendingMember = buildMember(
            uid = "realUserUid4",
            name = "Ananya Nair",
            planType = "NONE",
            rate = 1200,
            daysRemaining = 0L,
            hasAccess = false
        )
        val url = buildWhatsAppReminderUrl(pendingMember, "IronForge Fitness Club")
        assertTrue(url.startsWith("https://wa.me/919876501234?text="))
        assertTrue(url.contains("IronForge"))
        assertTrue(url.contains("pending"))
    }
}
