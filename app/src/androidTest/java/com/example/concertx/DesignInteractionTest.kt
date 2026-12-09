package com.example.concertx

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.appbar.AppBarLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DesignInteractionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(350)
        val file = File(context.getExternalFilesDir(null), "design-checks/$name.png")
        file.parentFile!!.mkdirs()
        instrumentation.uiAutomation.takeScreenshot().also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun singleSearchAndCollapsingHeaderKeepPurchaseAccessible() {
        val db = DatabaseHelper(context)
        val username = "design${System.nanoTime()}"
        assertTrue(db.registerUser("$username@example.com", username, "081234567890", "secret"))
        val user = db.login(username, "secret")!!
        SessionManager.start(context, user.id, username)
        val id = 987654321
        db.saveConcerts(listOf(Concert(id, "Lany: A Beautiful Blur World Tour", "Lany", "Indonesia Arena", "Jakarta",
            -6.2153, 106.8036, "2026-10-29", 1500000, "lany", "An unforgettable live show in Jakarta.", 200)))
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { home ->
                capture("01-home")
                home.onActivity {
                    assertFalse(it.findViewById<android.view.View>(R.id.ivSearch).hasOnClickListeners())
                    assertTrue(it.findViewById<android.view.View>(R.id.layoutSearchBar).hasOnClickListeners())
                    it.selectTab(R.id.nav_transactions)
                }
                instrumentation.waitForIdleSync()
                home.onActivity { it.selectTab(R.id.nav_home) }
                instrumentation.waitForIdleSync()
                home.onActivity {
                    assertEquals(2, it.supportFragmentManager.fragments.size)
                    assertFalse(it.supportFragmentManager.findFragmentByTag("tab-${R.id.nav_home}")!!.isHidden)
                }
            }
            val intent = Intent(context, ConcertDetailActivity::class.java).putExtra("CONCERT_ID", id)
            ActivityScenario.launch<ConcertDetailActivity>(intent).use { detail ->
                capture("02-detail-expanded")
                detail.onActivity {
                    val appbar = it.findViewById<AppBarLayout>(R.id.detailAppBar)
                    assertTrue(appbar.totalScrollRange > 0)
                    assertEquals(appbar.width, it.findViewById<android.view.View>(R.id.ivPoster).width)
                    assertFalse(it.findViewById<Button>(R.id.btnBuy).isEnabled)
                    appbar.setExpanded(false, false)
                }
                instrumentation.waitForIdleSync()
                detail.onActivity {
                    assertTrue(it.findViewById<TextView>(R.id.tvDetailHeading).alpha > 0.9f)
                    val buy = it.findViewById<Button>(R.id.btnBuy)
                    val rect = android.graphics.Rect()
                    assertTrue(buy.getGlobalVisibleRect(rect))
                    assertEquals(buy.height, rect.height())
                    it.findViewById<EditText>(R.id.etQuantity).setText("2")
                    assertFalse(buy.isEnabled)
                    it.findViewById<android.view.View>(R.id.chipZoneFestival).performClick()
                    assertTrue(buy.isEnabled)
                }
                capture("03-detail-collapsed")
                detail.recreate()
                instrumentation.waitForIdleSync()
                detail.onActivity { assertEquals("2", it.findViewById<EditText>(R.id.etQuantity).text.toString()) }
            }
        } finally {
            SessionManager.logout(context)
            db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
            db.writableDatabase.delete("Concerts", "ConcertID = ?", arrayOf(id.toString()))
            db.close()
        }
    }
}
