package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class RegisterActivity : AppCompatActivity() {

    private lateinit var db: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false
        if (savedInstanceState == null) findViewById<android.view.View>(android.R.id.content).enterSoftly()
        db = DatabaseHelper(this)

        val etUsername = findViewById<EditText>(R.id.etUsername)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPhone = findViewById<EditText>(R.id.etPhone)

        findViewById<Button>(R.id.btnRegister).setOnClickListener {
            val username = etUsername.text.toString().trim()
            val password = etPassword.text.toString()
            val email = etEmail.text.toString().trim()
            val phone = etPhone.text.toString().trim()

            val error = validate(username, password, email, phone)
            if (error != null) {
                toast(error)
                return@setOnClickListener
            }

            if (db.registerUser(email, username, phone, password)) {
                toast("Registration successful")
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            } else {
                toast("Registration failed, please try again")
            }
        }

        findViewById<TextView>(R.id.tvLogin).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun validate(username: String, password: String, email: String, phone: String): String? {
        if (username.isEmpty() || password.isEmpty() || email.isEmpty() || phone.isEmpty())
            return "All fields must be filled"
        if (db.isUsernameTaken(username))
            return "Username is already registered"
        if (password.length < 5)
            return "Password must be at least 5 characters"
        if (!isValidEmail(email))
            return "Invalid email format"
        if (!phone.all { it.isDigit() })
            return "Phone number must contain only digits"
        if (phone.length !in 10..13)
            return "Phone number must be 10-13 digits long"
        return null
    }

    private fun isValidEmail(email: String): Boolean {
        // must contain '@' and a domain (e.g. gmail.com)
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) return false
        return email.substringAfter('@').contains('.')
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
