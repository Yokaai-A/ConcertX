package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

class SearchActivity : AppCompatActivity() {

    private lateinit var adapter: ConcertAdapter
    private lateinit var rvSearchResults: RecyclerView
    private lateinit var layoutEmptySearch: View
    private lateinit var layoutRecentSearches: View
    private lateinit var chipGroupRecent: ChipGroup
    private lateinit var tvResultCount: TextView
    private lateinit var etSearch: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars = false

        findViewById<ImageView>(R.id.ivBack).setOnClickListener { finish() }

        rvSearchResults = findViewById(R.id.rvSearchResults)
        layoutEmptySearch = findViewById(R.id.layoutEmptySearch)
        layoutRecentSearches = findViewById(R.id.layoutRecentSearches)
        chipGroupRecent = findViewById(R.id.chipGroupRecent)
        tvResultCount = findViewById(R.id.tvResultCount)
        etSearch = findViewById(R.id.etSearch)

        rvSearchResults.layoutManager = LinearLayoutManager(this)
        adapter = ConcertAdapter(emptyList(), onItemClick = { concert ->
            val q = etSearch.text.toString().trim()
            if (q.isNotEmpty()) {
                SessionManager.addRecentSearch(this, q)
            } else {
                SessionManager.addRecentSearch(this, concert.title)
            }
            startActivity(Intent(this, ConcertDetailActivity::class.java).apply {
                putExtra("CONCERT_ID", concert.concertId)
            })
        })
        rvSearchResults.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                filterConcerts(s?.toString().orEmpty())
            }
        })
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = etSearch.text.toString().trim()
                if (query.isNotEmpty()) SessionManager.addRecentSearch(this, query)
                refreshRecentChips()
                etSearch.clearFocus()
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(etSearch.windowToken, 0)
                true
            } else false
        }

        val chipGroup = findViewById<ChipGroup>(R.id.chipGroupSuggestions)
        for (i in 0 until chipGroup.childCount) {
            val chip = chipGroup.getChildAt(i) as? Chip ?: continue
            chip.setOnClickListener {
                val term = chip.text.toString()
                SessionManager.addRecentSearch(this, term)
                etSearch.setText(term)
                etSearch.setSelection(etSearch.text.length)
                refreshRecentChips()
            }
        }

        findViewById<View>(R.id.tvClearRecent).setOnClickListener {
            SessionManager.clearRecentSearches(this)
            refreshRecentChips()
        }

        findViewById<Button>(R.id.btnResetSearch).setOnClickListener {
            etSearch.setText("")
        }

        refreshRecentChips()
        filterConcerts(etSearch.text.toString())
        if (savedInstanceState == null && intent.getBooleanExtra("FOCUS_SEARCH", false)) {
            etSearch.requestFocus()
            etSearch.post {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshRecentChips()
        filterConcerts(etSearch.text.toString())
    }

    private fun refreshRecentChips() {
        val recent = SessionManager.getRecentSearches(this)
        chipGroupRecent.removeAllViews()
        if (recent.isEmpty()) {
            layoutRecentSearches.visibility = View.GONE
            return
        }
        layoutRecentSearches.visibility = if (etSearch.text.isNullOrBlank()) View.VISIBLE else View.GONE
        for (term in recent) {
            val chip = Chip(this).apply {
                text = term
                maxWidth = (200 * resources.displayMetrics.density).toInt()
                ellipsize = android.text.TextUtils.TruncateAt.END
                isClickable = true
                setOnClickListener {
                    etSearch.setText(term)
                    etSearch.setSelection(etSearch.text.length)
                }
            }
            chipGroupRecent.addView(chip)
        }
    }

    private fun filterConcerts(query: String) {
        val trimmed = query.trim()
        // Keep the results reachable with the keyboard open, even after five long searches.
        layoutRecentSearches.visibility = if (trimmed.isEmpty() && chipGroupRecent.childCount > 0) View.VISIBLE else View.GONE
        findViewById<View>(R.id.layoutSuggestions).visibility = if (trimmed.isEmpty()) View.VISIBLE else View.GONE
        val results = ConcertRepository.searchConcerts(trimmed)
        adapter.updateData(results)

        tvResultCount.text = if (trimmed.isEmpty()) {
            "${results.size} concerts available"
        } else {
            "${results.size} result(s) for \"$trimmed\""
        }

        val isEmpty = results.isEmpty()
        rvSearchResults.visibility = if (isEmpty) View.GONE else View.VISIBLE
        layoutEmptySearch.visibility = if (isEmpty) View.VISIBLE else View.GONE
    }
}
