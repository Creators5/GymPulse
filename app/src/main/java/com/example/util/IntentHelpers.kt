package com.example.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import com.example.data.model.GymMemberUi
import com.example.data.model.MembershipStatus

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun buildWhatsAppReminderUrl(member: GymMemberUi, gymName: String): String {
    val digitsOnly = member.phone.filter { it.isDigit() }
    val e164Phone = when {
        digitsOnly.startsWith("91") && digitsOnly.length == 12 -> digitsOnly
        digitsOnly.length == 10 -> "91$digitsOnly"
        else -> digitsOnly
    }
    val statusPhrase = when (member.status) {
        MembershipStatus.EXPIRED -> "expired on ${member.formattedExpiry}"
        MembershipStatus.EXPIRING_SOON -> "is expiring in ${member.clampedDaysRemaining} days (${member.formattedExpiry})"
        MembershipStatus.ACTIVE -> "is active with ${member.clampedDaysRemaining} days remaining (until ${member.formattedExpiry})"
        MembershipStatus.PAUSED -> "is currently paused by the gym"
        MembershipStatus.NO_PLAN -> "is pending plan activation at the gym desk"
    }
    val planName = if (member.hasAssignedPlan) "${member.planType} membership" else "gym membership"
    val message = "Hi ${member.name}, gentle reminder from $gymName: " +
        "Your $planName $statusPhrase. " +
        "Contact the front desk to activate or renew your plan! 💪"
    val encodedMessage = Uri.encode(message)
    return "https://wa.me/$e164Phone?text=$encodedMessage"
}

fun openWhatsAppReminder(
    context: Context,
    member: GymMemberUi,
    gymName: String
): Boolean {
    val url = buildWhatsAppReminderUrl(member, gymName)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        if (context.findActivity() == null) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
