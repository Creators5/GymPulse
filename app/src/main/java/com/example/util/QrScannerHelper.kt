package com.example.util

import android.content.Context
import android.util.Log
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

private const val TAG = "QrScannerHelper"
private const val MEMBER_QR_PREFIX = "GYMPULSE://MEMBER/"

object QrScannerHelper {

    fun buildMemberPassPayload(uid: String): String = "$MEMBER_QR_PREFIX${uid.trim()}"

    fun parseMemberPassUid(rawPayload: String): String? {
        val trimmed = rawPayload.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith(MEMBER_QR_PREFIX, ignoreCase = true)) {
            return trimmed.substring(MEMBER_QR_PREFIX.length).trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    fun matchesGymEntranceQr(rawPayload: String, expectedGymQrPayload: String): Boolean {
        val normalizedScanned = rawPayload.trim()
        val normalizedExpected = expectedGymQrPayload.trim()
        return normalizedScanned.isNotEmpty() &&
            normalizedScanned.equals(normalizedExpected, ignoreCase = true)
    }

    fun launchQrScanner(
        context: Context,
        onScanned: (String) -> Unit,
        onCanceled: () -> Unit,
        onUnavailableOrError: (String) -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onUnavailableOrError("Camera scanner requires an active screen window.")
            return
        }
        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .enableAutoZoom()
                .build()
            val scanner = GmsBarcodeScanning.getClient(activity, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val value = barcode.rawValue?.trim()
                    if (!value.isNullOrEmpty()) {
                        onScanned(value)
                    } else {
                        onUnavailableOrError("QR code was empty or unreadable.")
                    }
                }
                .addOnCanceledListener {
                    onCanceled()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Google Code Scanner failed", e)
                    onUnavailableOrError(
                        e.localizedMessage ?: "Camera scanner is unavailable on this device."
                    )
                }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to initialize Google Code Scanner", e)
            onUnavailableOrError(
                e.localizedMessage ?: "Camera scanner is unavailable on this device."
            )
        }
    }
}
