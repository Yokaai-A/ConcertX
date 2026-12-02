package com.example.concertx

import java.security.SecureRandom

/** Keeps the current OTP state in memory (one login attempt at a time). */
object OtpManager {
    const val EXPIRY_MS = 3 * 60 * 1000L   // codes expire after 3 minutes
    const val COOLDOWN_MS = 30 * 1000L     // 30-second cooldown between resends
    const val MAX_RESENDS = 3              // max resends per login

    // For emulator testing: shows the OTP in a Toast. Set to false before submitting!
    const val DEBUG_SHOW_OTP = true

    enum class Result { OK, WRONG, EXPIRED }

    private var code: String? = null
    private var sentAt = 0L

    var resendCount = 0
        private set
    var cooldownEndsAt = 0L
        private set

    /** Called on a successful login: resets counters and creates the first code. */
    fun startNewLogin(): String {
        resendCount = 0
        cooldownEndsAt = 0L
        return issue()
    }

    /** Called when "Resend Code" is tapped: new code, counts an attempt, starts cooldown. */
    fun resend(): String {
        resendCount++
        cooldownEndsAt = System.currentTimeMillis() + COOLDOWN_MS
        return issue()
    }

    fun resendsLeft() = MAX_RESENDS - resendCount

    fun cooldownRemainingMs() = (cooldownEndsAt - System.currentTimeMillis()).coerceAtLeast(0)

    fun canResend() = resendsLeft() > 0 && cooldownRemainingMs() == 0L

    fun verify(input: String): Result {
        val current = code ?: return Result.WRONG
        if (System.currentTimeMillis() - sentAt > EXPIRY_MS) return Result.EXPIRED
        return if (input == current) Result.OK else Result.WRONG
    }

    fun clear() {
        code = null
        sentAt = 0L
        resendCount = 0
        cooldownEndsAt = 0L
    }

    private fun issue(): String {
        // random six digits (000000-999999, always 6 characters)
        val newCode = "%06d".format(SecureRandom().nextInt(1_000_000))
        code = newCode
        sentAt = System.currentTimeMillis()
        return newCode
    }
}
