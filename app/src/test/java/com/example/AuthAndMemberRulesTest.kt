package com.example

import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.GymMemberUi
import com.example.data.model.MembershipStatus
import com.example.util.QrScannerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndMemberRulesTest {

    private fun sampleMember(
        uid: String = "uid_abc123456",
        planType: String = "1M",
        daysRemaining: Long = 18L,
        hasMembershipAccess: Boolean = true,
        checkedInFloor: Boolean = false,
        lastCheckInEpochDay: Long = 20_500L
    ): GymMemberUi {
        val status = when {
            planType == "NONE" -> MembershipStatus.NO_PLAN
            !hasMembershipAccess -> MembershipStatus.PAUSED
            daysRemaining < 0L -> MembershipStatus.EXPIRED
            daysRemaining in 0L..3L -> MembershipStatus.EXPIRING_SOON
            else -> MembershipStatus.ACTIVE
        }
        return GymMemberUi(
            uid = uid,
            email = "athlete@example.com",
            name = "Real Athlete",
            phone = "+91 98765 43210",
            planType = planType,
            effectiveRateInr = 1200,
            hasCustomRate = false,
            startEpochDay = 20_480L,
            expiryEpochDay = 20_480L + daysRemaining,
            hasMembershipAccess = hasMembershipAccess,
            checkedInFloor = checkedInFloor,
            lastCheckInEpochDay = lastCheckInEpochDay,
            checkInCountToday = if (checkedInFloor) 1 else 0,
            daysRemaining = daysRemaining,
            status = status,
            formattedStartDate = "01 Jan 2026",
            formattedExpiry = "31 Jan 2026"
        )
    }

    @Test
    fun authorizedOwnerEmail_matchesExpectedEmail() {
        assertEquals("creatoradda1164@gmail.com", AUTHORIZED_OWNER_EMAIL)
        assertTrue("CREATORADDA1164@GMAIL.COM".equals(AUTHORIZED_OWNER_EMAIL, ignoreCase = true))
        assertFalse("member@example.com".equals(AUTHORIZED_OWNER_EMAIL, ignoreCase = true))
    }

    @Test
    fun realMemberCode_usesFirebaseUidPrefixWithoutFakeIds() {
        val member = sampleMember(uid = "a9z7k2m5x1")
        assertEquals("UID-A9Z7K2", member.realMemberCode)
    }

    @Test
    fun memberFloorCheckIn_requiresActiveOwnerPlanAndMatchingTodayEpoch() {
        val today = 20_500L
        val activeCheckedIn = sampleMember(
            planType = "3M",
            daysRemaining = 40L,
            hasMembershipAccess = true,
            checkedInFloor = true,
            lastCheckInEpochDay = today
        )
        assertTrue(activeCheckedIn.isAccessActive)
        assertTrue(activeCheckedIn.isCheckedInForDay(today))
        assertFalse(activeCheckedIn.isCheckedInForDay(today + 1L))

        val pausedMember = sampleMember(
            planType = "3M",
            daysRemaining = 40L,
            hasMembershipAccess = false,
            checkedInFloor = true,
            lastCheckInEpochDay = today
        )
        assertFalse(pausedMember.isAccessActive)
        assertFalse(pausedMember.isCheckedInForDay(today))

        val unassignedMember = sampleMember(
            planType = "NONE",
            daysRemaining = 0L,
            hasMembershipAccess = false,
            checkedInFloor = false,
            lastCheckInEpochDay = 0L
        )
        assertFalse(unassignedMember.hasAssignedPlan)
        assertFalse(unassignedMember.isAccessActive)
        assertEquals(0L, unassignedMember.clampedDaysRemaining)
    }

    @Test
    fun qrScannerHelper_encodesOpaqueUidAndValidatesEntranceQr() {
        val payload = QrScannerHelper.buildMemberPassPayload("  uid_xyz987  ")
        assertEquals("GYMPULSE://MEMBER/uid_xyz987", payload)
        assertFalse(payload.contains("@"))
        assertEquals("uid_xyz987", QrScannerHelper.parseMemberPassUid("gympulse://member/uid_xyz987 "))
        assertNull(QrScannerHelper.parseMemberPassUid("GYMPULSE://CHECKIN/IRONFORGE-BLR-01"))
        assertNull(QrScannerHelper.parseMemberPassUid("   "))

        assertTrue(
            QrScannerHelper.matchesGymEntranceQr(
                "  gympulse://checkin/ironforge-blr-01  ",
                "GYMPULSE://CHECKIN/IRONFORGE-BLR-01"
            )
        )
        assertFalse(
            QrScannerHelper.matchesGymEntranceQr(
                "GYMPULSE://MEMBER/uid_xyz987",
                "GYMPULSE://CHECKIN/IRONFORGE-BLR-01"
            )
        )
    }
}
