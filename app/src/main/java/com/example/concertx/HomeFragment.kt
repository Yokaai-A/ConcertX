package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup

class HomeFragment : Fragment() {

    private lateinit var featuredAdapter: FeaturedConcertAdapter
    private lateinit var adapter: ConcertAdapter
    private lateinit var rvConcerts: RecyclerView
    private lateinit var layoutEmptyHome: View
    private lateinit var tvShowCount: TextView
    private lateinit var tvSortLabel: TextView
    private lateinit var chipGroupCity: ChipGroup

    private var selectedCity: String = "All"
    private var savedOnly: Boolean = false
    private var sortMode: ConcertRepository.SortMode = ConcertRepository.SortMode.DEFAULT

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val username = SessionManager.username(requireContext())
        view.findViewById<TextView>(R.id.tvGreeting).text =
            if (username.isNotEmpty()) "Hey $username, pick your next show"
            else "Front row to every show in Indonesia."

        val openSearch = View.OnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }
        view.findViewById<ImageView>(R.id.ivSearch).setOnClickListener(openSearch)
        view.findViewById<View>(R.id.layoutSearchBar).setOnClickListener(openSearch)

        // Horizontal Featured Carousel
        val rvFeatured = view.findViewById<RecyclerView>(R.id.rvFeatured)
        rvFeatured.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        PagerSnapHelper().attachToRecyclerView(rvFeatured)
        featuredAdapter = FeaturedConcertAdapter(ConcertRepository.getFeaturedConcerts()) { concert ->
            openDetail(concert.concertId)
        }
        rvFeatured.adapter = featuredAdapter

        tvShowCount = view.findViewById(R.id.tvShowCount)
        tvSortLabel = view.findViewById(R.id.tvSortLabel)
        rvConcerts = view.findViewById(R.id.rvConcerts)
        layoutEmptyHome = view.findViewById(R.id.layoutEmptyHome)
        chipGroupCity = view.findViewById(R.id.chipGroupCity)

        rvConcerts.layoutManager = LinearLayoutManager(requireContext())
        adapter = ConcertAdapter(
            items = emptyList(),
            onItemClick = { concert -> openDetail(concert.concertId) },
            onFavoriteClick = { concert ->
                val userId = SessionManager.userId(requireContext())
                val nowSaved = ConcertRepository.toggleSaved(userId, concert.concertId)
                Toast.makeText(
                    requireContext(),
                    if (nowSaved) "Saved ${concert.title}" else "Removed from Saved",
                    Toast.LENGTH_SHORT
                ).show()
                refreshList()
            }
        )
        rvConcerts.adapter = adapter

        chipGroupCity.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipJakarta -> { selectedCity = "Jakarta"; savedOnly = false }
                R.id.chipJogja -> { selectedCity = "Jogjakarta"; savedOnly = false }
                R.id.chipSurabaya -> { selectedCity = "Surabaya"; savedOnly = false }
                R.id.chipSaved -> { selectedCity = "All"; savedOnly = true }
                else -> { selectedCity = "All"; savedOnly = false }
            }
            refreshList()
        }

        view.findViewById<View>(R.id.layoutSort).setOnClickListener {
            showSortDialog()
        }

        view.findViewById<Button>(R.id.btnBrowseAll).setOnClickListener {
            chipGroupCity.check(R.id.chipAll)
        }

        refreshList()
    }

    override fun onResume() {
        super.onResume()
        featuredAdapter.updateData(ConcertRepository.getFeaturedConcerts())
        refreshList()
    }

    private fun showSortDialog() {
        val modes = ConcertRepository.SortMode.entries
        val labels = modes.map { it.label }.toTypedArray()
        val currentIdx = modes.indexOf(sortMode).coerceAtLeast(0)

        AlertDialog.Builder(requireContext())
            .setTitle("Sort Concerts")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                sortMode = modes[which]
                tvSortLabel.text = sortMode.label
                refreshList()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshList() {
        val userId = SessionManager.userId(requireContext())
        val list = ConcertRepository.getConcertsFiltered(selectedCity, savedOnly, userId, sortMode)
        adapter.updateData(list)
        tvShowCount.text = if (list.size == 1) "1 show" else "${list.size} shows"

        val isEmpty = list.isEmpty()
        rvConcerts.visibility = if (isEmpty) View.GONE else View.VISIBLE
        layoutEmptyHome.visibility = if (isEmpty) View.VISIBLE else View.GONE
    }

    private fun openDetail(concertId: Int) {
        startActivity(Intent(requireContext(), ConcertDetailActivity::class.java).apply {
            putExtra("CONCERT_ID", concertId)
        })
    }
}
