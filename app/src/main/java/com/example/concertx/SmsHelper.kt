package com.example.concertx

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

object SmsHelper {

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED

    /** Sends the OTP through SmsManager. Returns false if sending failed. */
    fun sendOtp(context: Context, phone: String, code: String): Boolean {
        return try {
            val sms: SmsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            if (sms == null) return false
            sms.sendTextMessage(
                phone, null,
                "Your ConcertX OTP code is $code. It expires in 3 minutes.",
                null, null
            )
            true
        } catch (e: Exception) {
            false
        }
    }
}
