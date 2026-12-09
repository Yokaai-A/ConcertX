package com.example.concertx

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {

    private lateinit var db: DatabaseHelper
    private var pendingUser: User? = null

    private val smsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val user = pendingUser
            if (granted && user != null) {
                sendOtpAndContinue(user)
            } else {
                toast("SMS permission is required to send the OTP code")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (SessionManager.hasValidSession(this)) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }
        val expiredSession = SessionManager.isLoggedIn(this)
        if (expiredSession) SessionManager.logout(this)

        setContentView(R.layout.activity_login)
        if (expiredSession) findViewById<TextView>(R.id.tvLoginSub).text = "Your session expired. Please log in again."
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false
        if (savedInstanceState == null) findViewById<android.view.View>(android.R.id.content).enterSoftly()
        db = DatabaseHelper(this)

        val etUsername = findViewById<EditText>(R.id.etUsername)
        val etPassword = findViewById<EditText>(R.id.etPassword)

        findViewById<Button>(R.id.btnLogin).setOnClickListener {
            val username = etUsername.text.toString().trim()
            val password = etPassword.text.toString()

            if (username.isEmpty()) {
                toast("Username must be filled"); return@setOnClickListener
            }
            if (password.isEmpty()) {
                toast("Password must be filled"); return@setOnClickListener
            }

            val user = db.login(username, password)
            if (user == null) {
                toast("Username or password is not registered")
                return@setOnClickListener
            }

            pendingUser = user
            if (SmsHelper.hasPermission(this)) {
                sendOtpAndContinue(user)
            } else {
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        }

        findViewById<TextView>(R.id.tvRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun sendOtpAndContinue(user: User) {
        val code = OtpManager.startNewLogin()
        if (!SmsHelper.sendOtp(this, user.phone, code)) {
            OtpManager.clear()
            toast("Failed to send OTP SMS")
            return
        }
        if (OtpManager.DEBUG_SHOW_OTP) toast("DEBUG OTP: $code")

        startActivity(Intent(this, OtpActivity::class.java).apply {
            putExtra("USER_ID", user.id)
            putExtra("USERNAME", user.username)
            putExtra("EMAIL", user.email)
            putExtra("PHONE", user.phone)
        })
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
