package com.example.concertx

import android.content.Intent
import android.widget.Button
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionValidationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun restoredSessionWithMissingAccountDoesNotSkipLogin() {
        SessionManager.start(context, Int.MAX_VALUE, "missing")
        try {
            assertFalse(SessionManager.hasValidSession(context))
            ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
                scenario.onActivity {
                    assertNotNull(it.findViewById<EditText>(R.id.etUsername))
                    assertFalse(SessionManager.isLoggedIn(context))
                }
            }
        } finally { SessionManager.logout(context) }
    }

    @Test fun accountRemovedBeforeBuyCannotCreateOrderOrConsumeStock() {
        DatabaseHelper(context).use { db ->
            val username = "session${System.nanoTime()}"
            assertTrue(db.registerUser("$username@example.com", username, "081234567890", "secret"))
            val user = db.login(username, "secret")!!
            val id = 987654339
            db.saveConcerts(listOf(Concert(id, "Session check", "NIKI", "Arena", "Jakarta",
                -6.2, 106.8, "2026-10-29", 100000, "niki", "Test", 6)))
            SessionManager.start(context, user.id, username)
            try {
                val intent = Intent(context, ConcertDetailActivity::class.java).putExtra("CONCERT_ID", id)
                ActivityScenario.launch<ConcertDetailActivity>(intent).use { scenario ->
                    scenario.onActivity {
                        it.findViewById<android.view.View>(R.id.chipZoneVip).performClick()
                        it.findViewById<EditText>(R.id.etQuantity).setText("2")
                        assertTrue(it.findViewById<Button>(R.id.btnBuy).isEnabled)
                        db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
                        it.findViewById<Button>(R.id.btnBuy).performClick()
                    }
                    instrumentation.waitForIdleSync()
                    assertFalse(SessionManager.isLoggedIn(context))
                    assertEquals(6, db.getConcert(id)!!.stock)
                    assertTrue(db.getTransactions(user.id).isEmpty())
                }
            } finally {
                SessionManager.logout(context)
                db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
                db.writableDatabase.delete("Concerts", "ConcertID = ?", arrayOf(id.toString()))
            }
        }
    }
}
