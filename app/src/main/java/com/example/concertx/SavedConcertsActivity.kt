package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar

class SavedConcertsActivity : AppCompatActivity() {
    private lateinit var adapter: SavedConcertAdapter
    private lateinit var search: EditText
    private var sort = 0
    private var renderedQuery: String? = null
    private val sortLabels = arrayOf("Concert date", "Artist name", "Lowest price", "Highest price")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SessionManager.requireValidSession(this)) return
        setContentView(R.layout.activity_saved_concerts)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        sort = savedInstanceState?.getInt("sort") ?: 0
        search = findViewById(R.id.etSavedSearch)
        adapter = SavedConcertAdapter(
            open = { concert ->
                dismissKeyboard()
                startActivity(Intent(this, ConcertDetailActivity::class.java).putExtra("CONCERT_ID", concert.concertId))
            },
            remove = { concert ->
                val user = SessionManager.userId(this)
                if (ConcertRepository.isSaved(user, concert.concertId)) ConcertRepository.toggleSaved(user, concert.concertId)
                refreshCollection()
                Snackbar.make(findViewById(R.id.savedCollectionRoot), "Removed ${concert.artist}", Snackbar.LENGTH_LONG)
                    .setAction("Undo") {
                        if (!ConcertRepository.isSaved(user, concert.concertId)) ConcertRepository.toggleSaved(user, concert.concertId)
                        refreshCollection()
                    }.show()
            }
        )
        findViewById<RecyclerView>(R.id.rvSavedConcerts).apply {
            layoutManager = LinearLayoutManager(this@SavedConcertsActivity)
            adapter = this@SavedConcertsActivity.adapter
            setHasFixedSize(true)
        }
        findViewById<View>(R.id.btnSavedBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSavedSort).setOnClickListener {
            dismissKeyboard()
            AlertDialog.Builder(this).setTitle("Sort saved concerts")
                .setSingleChoiceItems(sortLabels, sort) { dialog, index ->
                    sort = index
                    refreshCollection(resetScroll = true)
                    dialog.dismiss()
                }.setNegativeButton("Cancel", null).show()
        }
        findViewById<View>(R.id.btnExploreSaved).setOnClickListener {
            if (ConcertRepository.getSavedCount(SessionManager.userId(this)) == 0) {
                startActivity(Intent(this, HomeActivity::class.java).apply {
                    putExtra("OPEN_TAB", R.id.nav_home)
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                })
                finish()
            } else search.setText("")
        }
        search.setText(savedInstanceState?.getString("query").orEmpty())
        search.doAfterTextChanged { refreshCollection() }
        search.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) { dismissKeyboard(); true } else false
        }
        refreshCollection()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionManager.requireValidSession(this)) return
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        if (::adapter.isInitialized) refreshCollection()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("sort", sort)
        outState.putString("query", search.text.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    private fun dismissKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(search.windowToken, 0)
        search.clearFocus()
    }

    private fun refreshCollection(resetScroll: Boolean = false) {
        val saved = ConcertRepository.getConcertsFiltered("All", true, SessionManager.userId(this), ConcertRepository.SortMode.DEFAULT)
        val query = search.text.toString().trim()
        val showFirstResult = resetScroll || (renderedQuery != null && renderedQuery != query)
        renderedQuery = query
        val matches = saved.filter { concert ->
            query.isEmpty() || listOf(concert.title, concert.artist, concert.city, concert.venue).any { it.contains(query, ignoreCase = true) }
        }
        val result = when (sort) {
            1 -> matches.sortedBy { it.artist.lowercase() }
            2 -> matches.sortedBy { it.price }
            3 -> matches.sortedByDescending { it.price }
            else -> matches.sortedBy { it.date }
        }
        adapter.updateData(result) {
            if (showFirstResult) findViewById<RecyclerView>(R.id.rvSavedConcerts).scrollToPosition(0)
        }
        findViewById<TextView>(R.id.tvSavedCollectionCount).text = "${saved.size} concert${if (saved.size == 1) "" else "s"} in your collection"
        findViewById<TextView>(R.id.tvSavedResults).text = if (query.isEmpty()) "${result.size} saved" else "${result.size} of ${saved.size} saved"
        findViewById<TextView>(R.id.btnSavedSort).text = sortLabels[sort]
        findViewById<View>(R.id.rvSavedConcerts).visibility = if (result.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.layoutEmptySaved).visibility = if (result.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvEmptySavedTitle).text = if (saved.isEmpty()) "Keep your next show here" else "No saved concerts match"
        findViewById<TextView>(R.id.tvEmptySavedMessage).text = if (saved.isEmpty()) "Tap a concert's heart while exploring to add it to your collection." else "Try another artist, concert, city, or venue."
        findViewById<TextView>(R.id.btnExploreSaved).text = if (saved.isEmpty()) "Explore concerts" else "Clear search"
    }
}
