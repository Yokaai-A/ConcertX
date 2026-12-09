package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class OtpActivity : AppCompatActivity() {

    private lateinit var tvResend: TextView
    private var timer: CountDownTimer? = null

    private var userId = -1
    private var username = ""
    private var email = ""
    private var phone = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_otp)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false
        if (savedInstanceState == null) findViewById<android.view.View>(android.R.id.content).enterSoftly()

        userId = intent.getIntExtra("USER_ID", -1)
        username = intent.getStringExtra("USERNAME") ?: ""
        email = intent.getStringExtra("EMAIL") ?: ""
        phone = intent.getStringExtra("PHONE") ?: ""

        findViewById<TextView>(R.id.tvOtpInfo).text = "Enter the 6-digit code sent to $phone"
        tvResend = findViewById(R.id.tvResend)
        val etOtp = findViewById<EditText>(R.id.etOtp)

        findViewById<Button>(R.id.btnSubmitOtp).setOnClickListener {
            val input = etOtp.text.toString().trim()
            if (input.isEmpty()) {
                toast("OTP code must be filled")
                return@setOnClickListener
            }
            when (OtpManager.verify(input)) {
                OtpManager.Result.EXPIRED -> toast("OTP code has expired, please resend a new code")
                OtpManager.Result.WRONG -> toast("Invalid OTP code")
                OtpManager.Result.OK -> {
                    SessionManager.start(this, userId, username, email, phone)
                    OtpManager.clear()
                    startActivity(Intent(this, HomeActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
            }
        }

        tvResend.setOnClickListener { resendCode() }
        refreshResendState()
    }

    private fun resendCode() {
        if (!OtpManager.canResend()) return
        if (!SmsHelper.hasPermission(this)) {
            toast("SMS permission is required to send the OTP code")
            return
        }
        val code = OtpManager.resend()
        if (SmsHelper.sendOtp(this, phone, code)) {
            toast("A new OTP code has been sent")
            if (OtpManager.DEBUG_SHOW_OTP) toast("DEBUG OTP: $code")
        } else {
            toast("Failed to send OTP SMS")
        }
        refreshResendState()
    }

    /** Updates the "Resend Code" text and runs the 30-second cooldown. */
    private fun refreshResendState() {
        timer?.cancel()

        if (OtpManager.resendsLeft() <= 0) {
            tvResend.text = "No resend attempts left"
            tvResend.isEnabled = false
            return
        }

        val remaining = OtpManager.cooldownRemainingMs()
        if (remaining > 0) {
            tvResend.isEnabled = false
            timer = object : CountDownTimer(remaining, 1000) {
                override fun onTick(ms: Long) {
                    tvResend.text = "Resend Code in ${(ms + 999) / 1000}s"
                }
                override fun onFinish() = refreshResendState()
            }.start()
        } else {
            tvResend.isEnabled = true
            tvResend.text = "Resend Code (${OtpManager.resendsLeft()} left)"
        }
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
