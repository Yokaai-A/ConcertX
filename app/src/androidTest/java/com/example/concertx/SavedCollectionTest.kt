package com.example.concertx

import android.content.Intent
import android.graphics.Bitmap
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SavedCollectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(400)
        val file = File(context.getExternalFilesDir(null), "saved-collection/$name.png")
        file.parentFile!!.mkdirs()
        instrumentation.uiAutomation.takeScreenshot().also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    private fun awaitCount(scenario: ActivityScenario<SavedConcertsActivity>, count: Int) {
        val until = android.os.SystemClock.uptimeMillis() + 3000
        do {
            var current = -1
            scenario.onActivity { current = it.findViewById<RecyclerView>(R.id.rvSavedConcerts).adapter!!.itemCount }
            if (current == count) return
            android.os.SystemClock.sleep(20)
        } while (android.os.SystemClock.uptimeMillis() < until)
        fail("Collection did not reach $count results")
    }

    @Test fun largeCollectionSearchSortRestoreUndoAndProfileShortcut() {
        DatabaseHelper(context).use { db ->
            val username = "collection${System.nanoTime()}"
            assertTrue(db.registerUser("$username@example.com", username, "081234567890", "secret"))
            val user = db.login(username, "secret")!!
            val concerts = (0 until 120).map { index ->
                Concert(876000 + index, "Saved show ${index.toString().padStart(3, '0')}", "Artist $index",
                    "Concert Hall", if (index % 2 == 0) "Jakarta" else "Surabaya", -6.2, 106.8,
                    "2026-09-${(index % 28 + 1).toString().padStart(2, '0')}", 10000 + index * 1000,
                    if (index % 2 == 0) "niki" else "tulus", "Collection test", 100)
            }
            db.saveConcerts(concerts)
            concerts.forEach { ConcertRepository.toggleSaved(user.id, it.concertId) }
            SessionManager.start(context, user.id, "Alya", user.email, user.phone)
            try {
                assertEquals(120, ConcertRepository.getSavedCount(user.id))
                assertEquals(0, ConcertRepository.getSavedCount(Int.MAX_VALUE))
                ActivityScenario.launch(SavedConcertsActivity::class.java).use { collection ->
                    awaitCount(collection, 120)
                    collection.onActivity {
                        val list = it.findViewById<RecyclerView>(R.id.rvSavedConcerts)
                        assertTrue("Only the visible collection rows should be attached", list.childCount < 20)
                        list.scrollToPosition(119)
                    }
                    capture("01-long-collection")
                    onView(withId(R.id.btnSavedSort)).perform(click())
                    onView(withText("Lowest price")).perform(click())
                    collection.onActivity {
                        val adapter = it.findViewById<RecyclerView>(R.id.rvSavedConcerts).adapter as SavedConcertAdapter
                        assertEquals("Saved show 000", adapter.currentList.first().title)
                    }
                    onView(withId(R.id.etSavedSearch)).perform(replaceText("Saved show 117"), closeSoftKeyboard())
                    awaitCount(collection, 1)
                    onView(withId(R.id.tvSavedResults)).check(matches(withText("1 of 120 saved")))
                    collection.recreate()
                    awaitCount(collection, 1)
                    collection.onActivity {
                        assertEquals("Saved show 117", it.findViewById<EditText>(R.id.etSavedSearch).text.toString())
                        assertEquals("Lowest price", it.findViewById<TextView>(R.id.btnSavedSort).text.toString())
                    }
                    capture("02-filtered-collection")
                    onView(withId(R.id.tvSavedTitle)).perform(click())
                    onView(withId(R.id.btnBuy)).check(matches(isDisplayed()))
                    pressBack()
                    onView(withId(R.id.btnRemoveSaved)).perform(click())
                    awaitCount(collection, 0)
                    onView(withId(R.id.tvEmptySavedTitle)).check(matches(withText("No saved concerts match")))
                    onView(withText("Undo")).perform(click())
                    awaitCount(collection, 1)
                    onView(withId(R.id.etSavedSearch)).perform(replaceText("Jakarta"), closeSoftKeyboard())
                    awaitCount(collection, 60)
                    onView(withId(R.id.tvSavedResults)).check(matches(withText("60 of 120 saved")))
                    onView(withId(R.id.etSavedSearch)).perform(replaceText("not-a-concert"), closeSoftKeyboard())
                    awaitCount(collection, 0)
                    onView(withId(R.id.btnExploreSaved)).perform(click())
                    awaitCount(collection, 120)
                }
                ActivityScenario.launch<HomeActivity>(Intent(context, HomeActivity::class.java)
                    .putExtra("OPEN_TAB", R.id.nav_profile)).use { home ->
                    home.onActivity {
                        assertEquals("120 saved", it.findViewById<TextView>(R.id.tvSavedCount).text.toString())
                        assertNull(it.findViewById<RecyclerView>(R.id.rvSavedConcerts))
                    }
                    capture("03-profile-shortcut")
                    onView(withId(R.id.btnOpenSaved)).perform(click())
                    onView(withId(R.id.tvSavedCollectionCount)).check(matches(withText("120 concerts in your collection")))
                    pressBack()
                }
            } finally {
                instrumentation.waitForIdleSync()
                instrumentation.runOnMainSync {
                    val monitor = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                    listOf(androidx.test.runner.lifecycle.Stage.RESUMED, androidx.test.runner.lifecycle.Stage.STARTED)
                        .flatMap { monitor.getActivitiesInStage(it).toList() }
                        .filter { it.packageName == context.packageName }.forEach { it.finish() }
                }
                instrumentation.waitForIdleSync()
                concerts.filter { ConcertRepository.isSaved(user.id, it.concertId) }
                    .forEach { ConcertRepository.toggleSaved(user.id, it.concertId) }
                db.writableDatabase.delete("Concerts", "ConcertID >= ? AND ConcertID < ?", arrayOf("876000", "876120"))
                db.writableDatabase.delete("Users", "UserID = ?", arrayOf(user.id.toString()))
                SessionManager.logout(context)
            }
        }
    }
}
