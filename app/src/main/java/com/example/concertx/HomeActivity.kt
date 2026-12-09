package com.example.concertx

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class HomeActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SessionManager.requireValidSession(this)) return
        setContentView(R.layout.activity_home)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars = false

        bottomNav = findViewById(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            bottomNav.findViewById<android.view.View>(item.itemId)?.pulseFeedback()
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_transactions -> TransactionsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            val tag = "tab-${item.itemId}"
            val existing = supportFragmentManager.findFragmentByTag(tag)
            val selected = existing ?: fragment
            val transaction = supportFragmentManager.beginTransaction()
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                transaction.setCustomAnimations(R.anim.cx_page_enter, R.anim.cx_page_exit)
            }
            supportFragmentManager.fragments.filter { it != selected && !it.isHidden }.forEach {
                transaction.hide(it).setMaxLifecycle(it, androidx.lifecycle.Lifecycle.State.STARTED)
            }
            if (existing == null) transaction.add(R.id.fragmentContainer, selected, tag)
            else transaction.show(selected)
            transaction.setMaxLifecycle(selected, androidx.lifecycle.Lifecycle.State.RESUMED)
                .commitNow()
            true
        }

        val initialTab = intent.getIntExtra("OPEN_TAB", -1)
        if (savedInstanceState == null) {
            bottomNav.selectedItemId = if (initialTab != -1) initialTab else R.id.nav_home
        }
        bottomNav.setOnItemReselectedListener { }
        refreshTransactionBadge()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val tab = intent.getIntExtra("OPEN_TAB", -1)
        if (tab != -1) {
            bottomNav.selectedItemId = tab
        }
        refreshTransactionBadge()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionManager.requireValidSession(this)) return
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (::bottomNav.isInitialized) refreshTransactionBadge()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    fun selectTab(menuItemId: Int) {
        bottomNav.selectedItemId = menuItemId
    }

    fun refreshTransactionBadge() {
        val userId = SessionManager.userId(this)
        val totalTickets = ConcertRepository.getTotalTicketsForUser(userId)
        if (totalTickets > 0) {
            val badge = bottomNav.getOrCreateBadge(R.id.nav_transactions)
            badge.isVisible = true
            badge.number = totalTickets
            badge.backgroundColor = ContextCompat.getColor(this, R.color.cx_amber)
            badge.badgeTextColor = ContextCompat.getColor(this, R.color.cx_ink)
        } else {
            bottomNav.removeBadge(R.id.nav_transactions)
        }
    }
}
