package com.example.concertx

import android.graphics.Bitmap
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class MainScreensDesignTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(400)
        val file = File(context.getExternalFilesDir(null), "main-design/$name.png")
        file.parentFile!!.mkdirs()
        instrumentation.uiAutomation.takeScreenshot().also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun walletProfileNavigationAndTicketActions() {
        val db = DatabaseHelper(context)
        val username = "Alya_" + (System.nanoTime() % 10000)
        assertTrue(db.registerUser("alya@example.com", username, "081234567890", "test-password"))
        val user = db.login(username, "test-password")!!
        val id = 987654320
        db.saveConcerts(listOf(Concert(id, "Lany: A Beautiful Blur World Tour", "Lany", "Indonesia Arena", "Jakarta",
            -6.2153, 106.8036, "2026-10-29", 1500000, "lany", "Lany live in Jakarta.", 200)))
        SessionManager.start(context, user.id, username, user.email, user.phone)
        assertTrue(db.buyTickets(user.id, id, 2))
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { home ->
                capture("01-home")
                home.onActivity {
                    assertTrue(it.findViewById<android.view.View>(R.id.layoutSearchBar).hasOnClickListeners())
                    assertFalse(it.findViewById<android.view.View>(R.id.ivSearch).hasOnClickListeners())
                    it.selectTab(R.id.nav_transactions)
                }
                capture("02-ticket-wallet")
                home.onActivity {
                    val input = it.findViewById<EditText>(R.id.etUpdateQuantity)
                    input.setText("0")
                    it.findViewById<android.view.View>(R.id.btnUpdate).performClick()
                    assertNotNull(input.error)
                    input.setText("3")
                    it.findViewById<android.view.View>(R.id.btnUpdate).performClick()
                }
                instrumentation.waitForIdleSync()
                assertEquals(3, db.getTransactions(user.id).single().transaction.quantity)
                home.onActivity {
                    val list = it.findViewById<RecyclerView>(R.id.rvTransactions)
                    list.findViewHolderForAdapterPosition(0)!!.itemView.performClick()
                }
                capture("03-ticket-details")
                onView(withId(R.id.btnClosePass)).perform(click())
                home.onActivity { it.selectTab(R.id.nav_profile) }
                android.os.SystemClock.sleep(2000)
                capture("04-profile")
                home.onActivity {
                    assertEquals(username, it.findViewById<TextView>(R.id.tvUsername).text.toString())
                    assertEquals("3", it.findViewById<TextView>(R.id.tvStatTickets).text.toString())
                    assertEquals(user.email, it.findViewById<TextView>(R.id.tvEmail).text.toString())
                    it.selectTab(R.id.nav_transactions)
                }
                instrumentation.waitForIdleSync()
                home.onActivity { it.findViewById<android.view.View>(R.id.btnDelete).performClick() }
                onView(androidx.test.espresso.matcher.ViewMatchers.withText("Delete")).perform(click())
                android.os.SystemClock.sleep(2000)
                capture("05-empty-wallet")
                assertTrue(db.getTransactions(user.id).isEmpty())
                assertEquals(200, db.getConcert(id)!!.stock)
            }
        } finally {
            db.getTransactions(user.id).forEach { db.changeTransaction(user.id, it.transaction.transactionId, null) }
            db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
            db.writableDatabase.delete("Concerts", "ConcertID = ?", arrayOf(id.toString()))
            db.close()
            SessionManager.logout(context)
        }
    }
}
