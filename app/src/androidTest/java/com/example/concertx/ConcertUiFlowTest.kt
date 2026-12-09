package com.example.concertx

import android.content.Intent
import android.graphics.Bitmap
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Covers the UI contract with a registered SQLite user; no SMS or Maps setup. */
@RunWith(AndroidJUnit4::class)
class ConcertUiFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun revealInList() = object : androidx.test.espresso.ViewAction {
        override fun getConstraints() = isAssignableFrom(android.view.View::class.java)
        override fun getDescription() = "Reveal the control inside its scrolling ticket list"
        override fun perform(ui: androidx.test.espresso.UiController, view: android.view.View) {
            view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, view.height), true)
            ui.loopMainThreadUntilIdle()
        }
    }

    private fun screenshot(name: String) {
        instrumentation.waitForIdleSync()
        // Wait for the native activity/dialog transition to finish before capturing pixels.
        android.os.SystemClock.sleep(400)
        val file = File(context.getExternalFilesDir(null), "ui-checks/$name.png")
        file.parentFile!!.mkdirs()
        instrumentation.uiAutomation.takeScreenshot().also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun discoverSearchBookAndManageTickets() {
        val username = "ui-check-${System.nanoTime()}"
        val db = DatabaseHelper(context)
        db.registerUser("alya@example.com", username, "081234567890", "test-password")
        val userId = db.login(username, "test-password")!!.id
        SessionManager.start(context, userId, "Alya", "alya@example.com", "081234567890")
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { home ->
                onView(withId(R.id.rvFeatured)).check(matches(isDisplayed()))
                screenshot("01-home")
                onView(withId(R.id.layoutSearchBar)).perform(click())
                onView(withId(R.id.etSearch)).check(matches(hasFocus()))
                onView(withId(R.id.searchInputLayout)).check { view, _ ->
                    org.junit.Assert.assertFalse((view as com.google.android.material.textfield.TextInputLayout).isHintEnabled)
                }
                onView(withId(R.id.etSearch)).check(matches(withHint("Search artists, concerts, cities")))
                screenshot("00-search-focused")
                onView(withId(R.id.etSearch)).perform(replaceText("NIKI"), pressImeActionButton())
                onView(withId(R.id.tvResultCount)).check(matches(withText("1 result(s) for \"NIKI\"")))
                onView(withId(R.id.layoutRecentSearches)).check(matches(not(isDisplayed())))
                androidx.test.espresso.Espresso.pressBack()
                // Wait for the search-to-home activity transition before touching the filters.
                instrumentation.waitForIdleSync()
                android.os.SystemClock.sleep(400)
                onView(withId(R.id.homeScroll)).perform(swipeUp())
                android.os.SystemClock.sleep(400)
                onView(withId(R.id.rvConcerts)).check(matches(isDisplayed()))
                onView(withId(R.id.chipJakarta)).perform(scrollTo(), click())
                onView(withId(R.id.chipJakarta)).check(matches(isChecked()))
                home.onActivity { assertEquals(1, it.findViewById<RecyclerView>(R.id.rvConcerts).adapter!!.itemCount) }
                onView(withId(R.id.chipAll)).perform(scrollTo(), click())
                onView(withId(R.id.layoutSort)).perform(scrollTo(), click())
                onView(withText("Lowest Price")).perform(click())
                home.onActivity {
                    val list = it.findViewById<RecyclerView>(R.id.rvConcerts)
                    assertEquals("Tulus: Manusia Tour", list.getChildAt(0).findViewById<android.widget.TextView>(R.id.tvTitle).text.toString())
                }
                onView(withId(R.id.chipSaved)).perform(scrollTo(), click())
                onView(withId(R.id.tvEmptyHomeTitle)).check(matches(withText("Your wishlist starts here")))
                screenshot("02-saved-empty")
                onView(withId(R.id.btnBrowseAll)).perform(scrollTo(), click())
                home.onActivity { activity ->
                    val list = activity.findViewById<RecyclerView>(R.id.rvConcerts)
                    assertEquals(3, list.adapter!!.itemCount)
                    list.getChildAt(0).findViewById<android.view.View>(R.id.ivFavorite).performClick()
                }
                onView(withId(R.id.chipSaved)).perform(scrollTo(), click())
                home.onActivity { assertEquals(1, it.findViewById<RecyclerView>(R.id.rvConcerts).adapter!!.itemCount) }
                home.recreate()
                onView(withId(R.id.chipSaved)).check(matches(isChecked()))
                home.onActivity { assertEquals(1, it.findViewById<RecyclerView>(R.id.rvConcerts).adapter!!.itemCount) }
            }
            ActivityScenario.launch(SearchActivity::class.java).use {
                onView(withId(R.id.etSearch)).perform(click())
                onView(withId(R.id.searchInputLayout)).check { view, _ ->
                    org.junit.Assert.assertFalse((view as com.google.android.material.textfield.TextInputLayout).isHintEnabled)
                }
                onView(withId(R.id.etSearch)).perform(replaceText("nIk"), closeSoftKeyboard())
                onView(withId(R.id.tvResultCount)).check(matches(withText("1 result(s) for \"nIk\"")))
                screenshot("03-search")
                onView(withId(R.id.layoutRecentSearches)).check(matches(not(isDisplayed())))
                onView(withId(R.id.layoutSuggestions)).check(matches(not(isDisplayed())))
                onView(withId(com.google.android.material.R.id.text_input_end_icon)).perform(click())
                onView(withId(R.id.etSearch)).check(matches(withText("")))
                onView(withId(R.id.etSearch)).check(matches(withHint("Search artists, concerts, cities")))
                onView(withId(R.id.tvResultCount)).check(matches(withText("3 concerts available")))
                onView(withId(R.id.etSearch)).perform(replaceText("SURAB"), closeSoftKeyboard())
                onView(withId(R.id.tvResultCount)).check(matches(withText("1 result(s) for \"SURAB\"")))
                onView(withId(R.id.etSearch)).perform(replaceText("no-such-show"), closeSoftKeyboard())
                onView(withId(R.id.layoutEmptySearch)).check(matches(isDisplayed()))
                screenshot("04-search-empty")
                onView(withId(R.id.btnResetSearch)).perform(click())
                onView(withId(R.id.tvResultCount)).check(matches(withText("3 concerts available")))
            }
            ActivityScenario.launch<ConcertDetailActivity>(Intent(context, ConcertDetailActivity::class.java).putExtra("CONCERT_ID", 1)).use {
                onView(withId(R.id.btnBuy)).check(matches(not(isEnabled())))
                screenshot("05-detail")
                for (invalid in listOf("0", "201", "9999")) {
                    onView(withId(R.id.etQuantity)).perform(scrollTo(), replaceText(invalid), closeSoftKeyboard())
                    onView(withId(R.id.btnBuy)).check(matches(not(isEnabled())))
                }
                screenshot("06-invalid-quantity")
                onView(withId(R.id.etQuantity)).perform(scrollTo(), replaceText("2"), closeSoftKeyboard())
                onView(withId(R.id.btnBuy)).check(matches(isEnabled()))
                onView(withId(R.id.tvSubtotal)).check(matches(withText("Rp 3.000.000")))
                screenshot("07-checkout")
                onView(withId(R.id.btnBuy)).perform(click())
                onView(withText("View My E-Tickets")).perform(click())
                onView(withId(R.id.tvQuantity)).check(matches(withText("2 Tickets")))
                screenshot("08-my-tickets")
                onView(withId(R.id.etUpdateQuantity)).perform(revealInList(), replaceText("0"), closeSoftKeyboard())
                onView(withId(R.id.btnUpdate)).perform(revealInList(), click())
                onView(withId(R.id.etUpdateQuantity)).check(matches(hasErrorText("Quantity must be greater than 0")))
                onView(withId(R.id.etUpdateQuantity)).perform(revealInList(), replaceText("3"), closeSoftKeyboard())
                onView(withId(R.id.btnUpdate)).perform(revealInList(), click())
                onView(withId(R.id.tvQuantity)).check(matches(withText("3 Tickets")))
                onView(withId(R.id.tvTitle)).perform(revealInList(), click())
                screenshot("09-order-summary")
                onView(withId(R.id.btnClosePass)).perform(scrollTo(), click())
                onView(withId(R.id.btnDelete)).perform(revealInList(), click())
                onView(withText("Cancel")).perform(click())
                onView(withId(R.id.tvQuantity)).check(matches(withText("3 Tickets")))
                onView(withId(R.id.btnDelete)).perform(revealInList(), click())
                onView(withText("Delete")).perform(click())
                onView(withId(R.id.layoutEmptyTransactions)).check(matches(isDisplayed()))
                assertEquals(200, ConcertRepository.getConcertById(1)!!.stock)
                screenshot("10-tickets-empty")
                onView(withId(R.id.nav_profile)).perform(click())
                onView(withId(R.id.tvUsername)).check(matches(withText("Alya")))
                screenshot("11-profile")
                onView(withId(R.id.btnLogout)).perform(scrollTo(), click())
                onView(withText("Cancel")).perform(click())
                onView(withId(R.id.tvUsername)).check(matches(withText("Alya")))
            }
        } finally {
            ConcertRepository.getTransactionsForUser(userId).forEach { ConcertRepository.deleteTransaction(it.transaction.transactionId) }
            ConcertRepository.getAllConcerts().filter { ConcertRepository.isSaved(userId, it.concertId) }
                .forEach { ConcertRepository.toggleSaved(userId, it.concertId) }
            SessionManager.logout(context)
            db.writableDatabase.delete("Users", "UserID = ?", arrayOf(userId.toString()))
            db.close()
        }
        ActivityScenario.launch(LoginActivity::class.java).use {
            screenshot("12-login")
            onView(withId(R.id.authScroll)).perform(swipeUp())
            onView(withId(R.id.tvRegister)).perform(click())
            screenshot("13-register")
        }
    }
}
