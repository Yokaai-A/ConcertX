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
        setContentView(R.layout.activity_home)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars = false

        bottomNav = findViewById(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_transactions -> TransactionsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            supportFragmentManager.beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }

        val initialTab = intent.getIntExtra("OPEN_TAB", -1)
        if (savedInstanceState == null) {
            bottomNav.selectedItemId = if (initialTab != -1) initialTab else R.id.nav_home
        }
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
        refreshTransactionBadge()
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
