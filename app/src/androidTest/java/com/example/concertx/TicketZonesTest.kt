package com.example.concertx

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.widget.Button
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.*
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.appbar.AppBarLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class TicketZonesTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun tapZone(x: Float, y: Float) = GeneralClickAction(Tap.SINGLE, CoordinatesProvider { view ->
        val position = IntArray(2)
        view.getLocationOnScreen(position)
        floatArrayOf(position[0] + view.width * x / 360f, position[1] + view.height * y / 320f)
    }, Press.FINGER)

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(400)
        val file = File(context.getExternalFilesDir(null), "ticket-zones/$name.png")
        file.parentFile!!.mkdirs()
        instrumentation.uiAutomation.takeScreenshot().also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun bothLayoutsTapSelectRestoreAndBook() {
        val db = DatabaseHelper(context)
        val username = "zones_${System.nanoTime()}"
        assertTrue(db.registerUser("zone@example.com", username, "081234567890", "test-password"))
        val user = db.login(username, "test-password")!!
        val fixtures = listOf(
            Concert(987654330, "LANY: Zone Selection", "LANY", "Indonesia Arena", "Jakarta", -6.2, 106.8,
                "2026-10-29", 100000, "lany", "Stadium zone selection.", 6),
            Concert(987654331, "NIKI: Zone Selection", "NIKI", "Jogja Expo Center", "Jogjakarta", -7.7, 110.3,
                "2026-07-04", 100000, "niki", "Concert hall zone selection.", 6)
        )
        db.saveConcerts(fixtures)
        SessionManager.start(context, user.id, username, user.email, user.phone)
        try {
            fixtures.forEachIndexed { index, concert ->
                ActivityScenario.launch<ConcertDetailActivity>(Intent(context, ConcertDetailActivity::class.java)
                    .putExtra("CONCERT_ID", concert.concertId)).use { detail ->
                    detail.onActivity {
                        val map = it.findViewById<VenueZoneView>(R.id.venueZoneView)
                        assertEquals(if (index == 0) VenueLayout.STADIUM else VenueLayout.CONCERT, map.layoutKind)
                        it.findViewById<AppBarLayout>(R.id.detailAppBar).setExpanded(false, false)
                        it.findViewById<EditText>(R.id.etQuantity).setText("2")
                        assertFalse(it.findViewById<Button>(R.id.btnBuy).isEnabled)
                    }
                    for ((zone, y) in listOf(TicketZone.FESTIVAL to 210f, TicketZone.VIP to 140f, TicketZone.TRIBUNE to 282f)) {
                        onView(withId(R.id.venueZoneView)).perform(scrollTo(), tapZone(180f, y))
                        detail.onActivity { assertEquals(zone, it.findViewById<VenueZoneView>(R.id.venueZoneView).selectedZone) }
                    }
                    onView(withId(R.id.chipZoneVip)).perform(scrollTo(), click())
                    detail.recreate()
                    detail.onActivity {
                        assertEquals(TicketZone.VIP, it.findViewById<VenueZoneView>(R.id.venueZoneView).selectedZone)
                        assertEquals("2", it.findViewById<EditText>(R.id.etQuantity).text.toString())
                        assertTrue(it.findViewById<Button>(R.id.btnBuy).isEnabled)
                    }
                    onView(withId(R.id.venueZoneView)).perform(scrollTo())
                    capture(if (index == 0) "01-stadium" else "02-concert-hall")
                    onView(withId(R.id.chipZoneVip)).perform(scrollTo())
                    capture(if (index == 0) "01a-stadium-choice" else "02a-hall-choice")
                    onView(withId(R.id.btnBuy)).perform(click())
                    onView(withText("Keep Browsing")).perform(click())
                    val order = db.getTransactions(user.id).first { it.concert.concertId == concert.concertId }
                    assertEquals(TicketZone.VIP, order.transaction.zone)
                    assertEquals(2, order.transaction.quantity)
                    assertEquals(4, db.getConcert(concert.concertId)!!.stock)
                    assertTrue(db.changeTransaction(user.id, order.transaction.transactionId, 3))
                    assertEquals(TicketZone.VIP, db.getTransactions(user.id).first { it.concert.concertId == concert.concertId }.transaction.zone)
                    assertEquals(3, db.getConcert(concert.concertId)!!.stock)
                }
            }
            ActivityScenario.launch<HomeActivity>(Intent(context, HomeActivity::class.java)
                .putExtra("OPEN_TAB", R.id.nav_transactions)).use { home ->
                home.onActivity {
                    val list = it.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvTransactions)
                    assertEquals("Zone: VIP", list.getChildAt(0).findViewById<android.widget.TextView>(R.id.tvTicketZone).text.toString())
                }
                capture("03-zone-tickets")
                home.onActivity {
                    it.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvTransactions).getChildAt(0).performClick()
                }
                onView(withId(R.id.tvPassZone)).check(matches(withText("VIP")))
                capture("04-zone-pass")
                onView(withId(R.id.btnClosePass)).perform(scrollTo(), click())
            }
        } finally {
            db.getTransactions(user.id).forEach { db.changeTransaction(user.id, it.transaction.transactionId, null) }
            fixtures.forEach { assertEquals(6, db.getConcert(it.concertId)!!.stock) }
            db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
            fixtures.forEach { db.writableDatabase.delete("Concerts", "ConcertID = ?", arrayOf(it.concertId.toString())) }
            db.close()
            SessionManager.logout(context)
        }
    }

    @Test fun versionTwoUpgradeKeepsLegacyOrdersAndPersistsZones() {
        val name = "zones-migration-${System.nanoTime()}.db"
        try {
            SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { db ->
                db.execSQL("CREATE TABLE Users (UserID INTEGER PRIMARY KEY, Email TEXT, Username TEXT, PhoneNumber TEXT, Password TEXT)")
                db.execSQL("CREATE TABLE Concerts (ConcertID INTEGER PRIMARY KEY, Title TEXT, Artist TEXT, Venue TEXT, City TEXT, Latitude REAL, Longitude REAL, Date TEXT, Price INTEGER, Image TEXT, Description TEXT, Stock INTEGER)")
                db.execSQL("CREATE TABLE \"Transaction\" (TransactionID INTEGER PRIMARY KEY, UserID INTEGER, ConcertID INTEGER, Quantity INTEGER)")
                db.execSQL("INSERT INTO Users VALUES (1, 'a@b.com', 'legacy', '081234567890', 'hash')")
                db.execSQL("INSERT INTO Concerts VALUES (1, 'Show', 'Artist', 'Arena', 'Jakarta', 0, 0, '2026-10-29', 100, 'niki', 'Description', 8)")
                db.execSQL("INSERT INTO \"Transaction\" VALUES (1, 1, 1, 2)")
                db.version = 2
            }
            DatabaseHelper(context, name).use { db ->
                assertNull(db.getTransactions(1).single().transaction.zone)
                assertEquals(2, db.getTransactions(1).single().transaction.quantity)
                for (zone in TicketZone.entries) assertTrue(db.buyTickets(1, 1, 1, zone))
                assertEquals(5, db.getConcert(1)!!.stock)
                db.saveConcerts(listOf(db.getConcert(1)!!.copy(stock = 200)))
                assertEquals(5, db.getConcert(1)!!.stock)
            }
            DatabaseHelper(context, name).use { db ->
                assertEquals(TicketZone.entries.toSet(), db.getTransactions(1).mapNotNull { it.transaction.zone }.toSet())
                assertEquals(4, db.getTransactions(1).size)
                assertEquals(3, db.readableDatabase.version)
            }
        } finally { context.deleteDatabase(name) }
    }
}
