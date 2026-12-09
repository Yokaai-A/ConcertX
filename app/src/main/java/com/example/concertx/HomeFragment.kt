package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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
    private var refreshing = false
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
            if (username.isNotEmpty()) "Find your next show, $username."
            else "Your next unforgettable night."

        selectedCity = savedInstanceState?.getString("city") ?: "All"
        savedOnly = savedInstanceState?.getBoolean("savedOnly") ?: false
        sortMode = ConcertRepository.SortMode.entries.getOrElse(savedInstanceState?.getInt("sort") ?: 0) {
            ConcertRepository.SortMode.DEFAULT
        }

        val openSearch = View.OnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java).putExtra("FOCUS_SEARCH", true))
        }
        view.findViewById<View>(R.id.layoutSearchBar).setOnClickListener(openSearch)
        view.findViewById<View>(R.id.tvHomeStatus).setOnClickListener { refreshCatalogue() }

        // Horizontal Featured Carousel
        val rvFeatured = view.findViewById<RecyclerView>(R.id.rvFeatured)
        rvFeatured.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        val snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(rvFeatured)
        featuredAdapter = FeaturedConcertAdapter(ConcertRepository.getFeaturedConcerts()) { concert ->
            openDetail(concert.concertId)
        }
        rvFeatured.adapter = featuredAdapter
        val positionLabel = view.findViewById<TextView>(R.id.tvFeaturedPosition)
        positionLabel.text = if (featuredAdapter.itemCount == 0) "0 / 0" else "1 / ${featuredAdapter.itemCount}"
        fun updateCarouselDepth() {
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return
            val center = rvFeatured.width / 2f
            for (index in 0 until rvFeatured.childCount) {
                val card = rvFeatured.getChildAt(index)
                val distance = kotlin.math.abs((card.left + card.right) / 2f - center)
                val focus = (1f - distance / rvFeatured.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                card.scaleY = 0.96f + 0.04f * focus
                card.alpha = 0.8f + 0.2f * focus
            }
        }
        rvFeatured.post { updateCarouselDepth() }
        rvFeatured.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                updateCarouselDepth()
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return
                val manager = recyclerView.layoutManager ?: return
                val snapped = snapHelper.findSnapView(manager) ?: return
                positionLabel.text = "${manager.getPosition(snapped) + 1} / ${featuredAdapter.itemCount}"
            }
        })

        tvShowCount = view.findViewById(R.id.tvShowCount)
        tvSortLabel = view.findViewById(R.id.tvSortLabel)
        rvConcerts = view.findViewById(R.id.rvConcerts)
        layoutEmptyHome = view.findViewById(R.id.layoutEmptyHome)
        chipGroupCity = view.findViewById(R.id.chipGroupCity)
        tvSortLabel.text = sortMode.label
        chipGroupCity.check(when {
            savedOnly -> R.id.chipSaved
            selectedCity == "Jakarta" -> R.id.chipJakarta
            selectedCity == "Jogjakarta" -> R.id.chipJogja
            selectedCity == "Surabaya" -> R.id.chipSurabaya
            else -> R.id.chipAll
        })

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
        refreshCatalogue()
    }

    private fun refreshCatalogue() {
        if (refreshing || !isAdded || view == null) return
        refreshing = true
        view?.findViewById<View>(R.id.homeLoadingIndicator)?.visibility = View.VISIBLE
        view?.findViewById<View>(R.id.tvHomeStatus)?.visibility = View.GONE
        ConcertRepository.fetchConcerts(requireContext()) { success ->
            refreshing = false
            view?.findViewById<View>(R.id.homeLoadingIndicator)?.visibility = View.GONE
            if (success && isAdded && this@HomeFragment.view != null) {
                featuredAdapter.updateData(ConcertRepository.getFeaturedConcerts())
                this@HomeFragment.view?.findViewById<TextView>(R.id.tvFeaturedPosition)?.text =
                    if (featuredAdapter.itemCount == 0) "0 / 0" else "1 / ${featuredAdapter.itemCount}"
                refreshList()
            } else if (!success && isAdded && this@HomeFragment.view != null) {
                view?.findViewById<TextView>(R.id.tvHomeStatus)?.apply {
                    text = "Couldn’t refresh concerts. Tap to retry."
                    visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("city", selectedCity)
        outState.putBoolean("savedOnly", savedOnly)
        outState.putInt("sort", sortMode.ordinal)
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
        view?.findViewById<TextView>(R.id.tvEmptyHomeTitle)?.text =
            if (savedOnly) "Your wishlist starts here" else if (selectedCity == "All") "No concerts available" else "No concerts in $selectedCity"
        view?.findViewById<TextView>(R.id.tvEmptyHomeMessage)?.text =
            if (savedOnly) "Save a concert with the heart and find it here." else "Try another city or explore all concerts."
    }

    private fun openDetail(concertId: Int) {
        startActivity(Intent(requireContext(), ConcertDetailActivity::class.java).apply {
            putExtra("CONCERT_ID", concertId)
        })
    }
}
