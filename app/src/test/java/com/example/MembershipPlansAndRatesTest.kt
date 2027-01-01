package com.example

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiPlanGeneratorService
import com.example.data.local.GymDatabase
import com.example.data.local.PreferencesManager
import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.data.repository.GymRepository
import com.example.ui.GymPulseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MembershipPlansAndRatesTest {

    private lateinit var database: GymDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var repository: GymRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Default)
        val context = ApplicationProvider.getApplicationContext<Context>()
        preferencesManager = PreferencesManager(context)
        runBlocking {
            preferencesManager.setLoggedInUserId(null)
            preferencesManager.setActiveMemberId(1L)
            preferencesManager.setActiveRole(UserRole.MEMBER)
        }
        database = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = GymRepository(
            gymDao = database.gymDao(),
            preferencesManager = preferencesManager,
            aiService = AiPlanGeneratorService()
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun ownerCanInspectPlansAndSetGlobalAndCustomMembershipRates() = runBlocking {
        repository.ensureSeeded()

        val initialRates = repository.observeMembershipRates().first().associate { it.planType to it.priceInr }
        assertEquals(1200, initialRates["1M"])
        assertEquals(3200, initialRates["3M"])
        assertEquals(5800, initialRates["6M"])

        val initialMembers = repository.observeMembers().first()
        assertEquals(10, initialMembers.size)
        assertTrue(initialMembers.any { it.status == MembershipStatus.ACTIVE })
        assertTrue(initialMembers.any { it.status == MembershipStatus.EXPIRING_SOON })
        assertTrue(initialMembers.any { it.status == MembershipStatus.EXPIRED })

        val cal = Calendar.getInstance()
        val today = TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + cal.timeZone.getOffset(cal.timeInMillis))

        // Owner assigns plan, custom dates, custom rate, and active access to one member
        val targetMember = initialMembers.first()
        repository.updateMemberMembership(
            memberId = targetMember.id,
            planType = "6M",
            customRateInr = 6500,
            startEpochDay = today,
            expiryEpochDay = today + 180L,
            hasMembershipAccess = true
        )
        val afterCustom = repository.observeMembers().first().first { it.id == targetMember.id }
        assertEquals("6M", afterCustom.planType)
        assertEquals(6500, afterCustom.effectiveRateInr)
        assertEquals(180L, afterCustom.daysRemaining)
        assertTrue(afterCustom.hasCustomRate)
        assertTrue(afterCustom.isAccessActive)

        // Setting rates for all members updates global prices and applies them across everyone
        repository.updateGlobalRatesForAllMembers(rate1M = 1500, rate3M = 4000, rate6M = 7200)
        val updatedMembers = repository.observeMembers().first()
        val updatedTarget = updatedMembers.first { it.id == targetMember.id }
        assertEquals(7200, updatedTarget.effectiveRateInr)
        assertFalse(updatedTarget.hasCustomRate)
    }

    @Test
    fun memberSignUpHasNoAccessUntilOwnerAssignsPlanDatesAndRenews() = runBlocking {
        repository.ensureSeeded()

        val signUpResult = repository.signUpMember(
            fullName = "Karan Malhotra",
            phoneDigits = "9876501234",
            email = "karan.member@example.com",
            password = "Password123"
        )
        assertTrue(signUpResult.isSuccess)
        val session = signUpResult.getOrThrow()
        assertFalse(session.canAccessOwner)

        val pendingMember = repository.observeMembers().first().first { it.id == session.linkedMemberId }
        assertEquals("NONE", pendingMember.planType)
        assertEquals(MembershipStatus.NO_PLAN, pendingMember.status)
        assertEquals(0L, pendingMember.daysRemaining)
        assertFalse(pendingMember.isAccessActive)

        // Check-in must fail while access is not granted by the Owner
        assertTrue(repository.simulateMemberCheckIn(pendingMember.id).isFailure)

        val cal = Calendar.getInstance()
        val today = TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + cal.timeZone.getOffset(cal.timeInMillis))

        // Owner assigns a 3M plan with exact start/expiry dates and enables access
        repository.updateMemberMembership(
            memberId = pendingMember.id,
            planType = "3M",
            customRateInr = null,
            startEpochDay = today,
            expiryEpochDay = today + 90L,
            hasMembershipAccess = true
        )
        val activeMember = repository.observeMembers().first().first { it.id == pendingMember.id }
        assertEquals("3M", activeMember.planType)
        assertEquals(MembershipStatus.ACTIVE, activeMember.status)
        assertEquals(90L, activeMember.daysRemaining)
        assertTrue(activeMember.isAccessActive)
        assertTrue(repository.simulateMemberCheckIn(pendingMember.id).isSuccess)

        // Owner pauses access and then restores via renewal
        repository.updateMemberMembership(
            memberId = pendingMember.id,
            planType = "3M",
            customRateInr = null,
            startEpochDay = today,
            expiryEpochDay = today + 90L,
            hasMembershipAccess = false
        )
        val pausedMember = repository.observeMembers().first().first { it.id == pendingMember.id }
        assertEquals(MembershipStatus.PAUSED, pausedMember.status)
        assertEquals(90L, pausedMember.clampedDaysRemaining)
        assertFalse(pausedMember.isAccessActive)
        assertTrue(repository.simulateMemberCheckIn(pendingMember.id).isFailure)

        repository.renewMemberByDuration(pendingMember.id, months = 1)
        val renewedMember = repository.observeMembers().first().first { it.id == pendingMember.id }
        assertEquals(MembershipStatus.ACTIVE, renewedMember.status)
        assertEquals(120L, renewedMember.daysRemaining)
        assertTrue(renewedMember.isAccessActive)
    }

    @Test
    fun nonOwnerMemberOnlySeesSelfMembershipWhileOwnerSeesEveryone() = runBlocking {
        repository.ensureSeeded()
        val store = ViewModelStore()
        try {
            val viewModel = ViewModelProvider(
                store,
                GymPulseViewModel.Factory(repository)
            )[GymPulseViewModel::class.java]

            val memberSession = repository.signUpMember(
                fullName = "Riya Sen",
                phoneDigits = "9988776655",
                email = "riya.sen@example.com",
                password = "Password123"
            ).getOrThrow()

            val memberState = withTimeout(5_000) {
                viewModel.uiState.first { state ->
                    state.currentSession?.userId == memberSession.userId && state.activeMember != null
                }
            }
            assertEquals(UserRole.MEMBER, memberState.activeRole)
            assertTrue("Non-owner must not receive allMembers list", memberState.allMembers.isEmpty())
            assertTrue("Non-owner must not receive filteredMembers list", memberState.filteredMembers.isEmpty())
            assertEquals(memberSession.linkedMemberId, memberState.activeMember?.id)

            // Attempt to switch active member as non-owner is ignored
            viewModel.selectActiveMember(1L)
            val stateAfterAttempt = withTimeout(5_000) {
                viewModel.uiState.first { it.currentSession?.userId == memberSession.userId }
            }
            assertEquals(memberSession.linkedMemberId, stateAfterAttempt.activeMember?.id)

            // Sign up / login as authorized owner
            val ownerSession = repository.signUpOwner(
                fullName = "Gym Owner",
                email = AUTHORIZED_OWNER_EMAIL,
                password = "OwnerPass123"
            ).getOrThrow()

            val ownerState = withTimeout(5_000) {
                viewModel.uiState.first { state ->
                    state.currentSession?.userId == ownerSession.userId && state.allMembers.size >= 11
                }
            }
            assertTrue(ownerState.currentSession?.canAccessOwner == true)
            assertTrue(ownerState.allMembers.size >= 11)
            assertNotNull(ownerState.allMembers.firstOrNull { it.id == memberSession.linkedMemberId })
        } finally {
            store.clear()
        }
    }
}
