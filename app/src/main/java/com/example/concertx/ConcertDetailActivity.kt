package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.appbar.AppBarLayout

class ConcertDetailActivity : AppCompatActivity() {

    private var concertId: Int = -1
    private lateinit var tvStock: TextView
    private lateinit var tvSubtotal: TextView
    private lateinit var etQuantity: EditText
    private lateinit var btnBuy: Button
    private lateinit var ivFavorite: ImageView
    private var lastQuantityError: String? = null
    private var clearingPurchasedQuantity = false
    private var currentToast: Toast? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_concert_detail)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            .isAppearanceLightStatusBars = false

        concertId = intent.getIntExtra("CONCERT_ID", -1)
        val concert = ConcertRepository.getConcertById(concertId)
        if (concert == null) {
            Toast.makeText(this, "Concert not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val userId = SessionManager.userId(this)

        findViewById<ImageView>(R.id.ivBack).setOnClickListener { finish() }
        ivFavorite = findViewById(R.id.ivFavorite)
        refreshFavoriteIcon(userId, concert.concertId)

        ivFavorite.setOnClickListener {
            ivFavorite.pulseFeedback()
            val saved = ConcertRepository.toggleSaved(userId, concert.concertId)
            refreshFavoriteIcon(userId, concert.concertId)
            toast(if (saved) "Saved to your wishlist" else "Removed from wishlist")
        }

        findViewById<ImageView>(R.id.ivShare).setOnClickListener {
            val shareText = "Check out ${concert.title} by ${concert.artist}!\n" +
                "${concert.venue}, ${concert.city} • ${concert.date}\n" +
                "Tickets from ${ConcertRepository.formatRupiah(concert.price)} on ConcertX."
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, concert.title)
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(shareIntent, "Share Concert"))
        }

        findViewById<ImageView>(R.id.ivPoster)
            .setImageResource(ConcertRepository.posterResId(concert.image))
        findViewById<TextView>(R.id.tvCityBadge).text = concert.city
        findViewById<TextView>(R.id.tvTitle).text = concert.title
        findViewById<TextView>(R.id.tvArtist).text = concert.artist
        findViewById<TextView>(R.id.tvVenue).text = concert.venue
        findViewById<TextView>(R.id.tvCity).text = concert.city
        findViewById<TextView>(R.id.tvDate).text = ConcertRepository.formatDate(concert.date)
        findViewById<TextView>(R.id.tvPrice).text = ConcertRepository.formatRupiah(concert.price)
        findViewById<TextView>(R.id.tvDescription).text = concert.description
        val heading = findViewById<TextView>(R.id.tvDetailHeading)
        heading.text = concert.title
        findViewById<AppBarLayout>(R.id.detailAppBar).addOnOffsetChangedListener(
            AppBarLayout.OnOffsetChangedListener { appBar, offset ->
                val progress = if (appBar.totalScrollRange == 0) 0f
                    else (-offset.toFloat() / appBar.totalScrollRange).coerceIn(0f, 1f)
                heading.alpha = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
            }
        )
        showVenueMap(concert)

        tvStock = findViewById(R.id.tvStock)
        tvSubtotal = findViewById(R.id.tvSubtotal)
        etQuantity = findViewById(R.id.etQuantity)
        btnBuy = findViewById(R.id.btnBuy)

        refreshStock(concert)
        setBuyButtonState(etQuantity.text.toString().trim().toIntOrNull(), concert)

        // Quick preset chips
        findViewById<View>(R.id.chipQty1).setOnClickListener { applyPresetQty(1, concert) }
        findViewById<View>(R.id.chipQty2).setOnClickListener { applyPresetQty(2, concert) }
        findViewById<View>(R.id.chipQty4).setOnClickListener { applyPresetQty(4, concert) }

        findViewById<View>(R.id.btnMinus).setOnClickListener {
            val current = etQuantity.text.toString().trim().toIntOrNull() ?: 0
            if (current > 1) {
                etQuantity.setText((current - 1).toString())
            } else {
                etQuantity.setText("")
            }
        }

        findViewById<View>(R.id.btnPlus).setOnClickListener {
            val current = etQuantity.text.toString().trim().toIntOrNull() ?: 0
            val next = current + 1
            if (concert.stock > 0 && next <= concert.stock) {
                etQuantity.setText(next.toString())
            } else if (concert.stock <= 0) {
                toast("This concert is sold out")
            } else {
                toast("Maximum ${concert.stock} ticket(s) available")
            }
        }

        etQuantity.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString()?.trim().orEmpty()
                val qty = raw.toIntOrNull()
                setBuyButtonState(qty, concert)
                if (!clearingPurchasedQuantity) reportQuantityError(raw, concert)
            }
        })
        etQuantity.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                reportQuantityError(etQuantity.text.toString().trim(), concert, force = true)
            }
            false
        }

        btnBuy.setOnClickListener {
            val raw = etQuantity.text.toString().trim()
            // Recheck current SQLite stock before committing the purchase.
            concert.stock = ConcertRepository.getConcertById(concertId)?.stock ?: 0
            if (reportQuantityError(raw, concert, force = true)) {
                setBuyButtonState(raw.toIntOrNull(), concert)
                refreshStock(concert)
                return@setOnClickListener
            }
            val qty = raw.toInt()

            if (ConcertRepository.buyTickets(userId, concert.concertId, qty)) {
                val total = ConcertRepository.formatRupiah(qty * concert.price)
                toast("Purchased $qty ticket(s) ($total)!")
                concert.stock = ConcertRepository.getConcertById(concertId)?.stock ?: 0
                clearingPurchasedQuantity = true
                etQuantity.setText("")
                clearingPurchasedQuantity = false
                lastQuantityError = null
                refreshStock(concert)

                AlertDialog.Builder(this)
                    .setTitle("Tickets Confirmed!")
                    .setMessage(
                        "You secured $qty ticket(s) for ${concert.title} ($total).\n\n" +
                            "Your order details are now available in My Tickets."
                    )
                    .setPositiveButton("View My E-Tickets") { _, _ ->
                        startActivity(Intent(this, HomeActivity::class.java).apply {
                            putExtra("OPEN_TAB", R.id.nav_transactions)
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        })
                        finish()
                    }
                    .setNegativeButton("Keep Browsing", null)
                    .show()
            } else {
                toast("Unable to complete ticket purchase")
            }
        }
    }

    private fun showVenueMap(concert: Concert) {
        val status = findViewById<TextView>(R.id.tvMapStatus)
        if (getString(R.string.maps_api_key).isBlank()) {
            status.text = "Venue map is currently unavailable."
            return
        }
        val mapFragment = supportFragmentManager.findFragmentByTag("venue-map") as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.venueMapContainer, it, "venue-map")
                    .commitNow()
            }
        mapFragment.getMapAsync { map ->
            if (isFinishing || isDestroyed) return@getMapAsync
            // Coordinates and venue name come from this concert's SQLite row.
            val venueLocation = LatLng(concert.latitude, concert.longitude)
            map.clear()
            map.addMarker(MarkerOptions().position(venueLocation).title(concert.venue))
                ?.showInfoWindow()
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(venueLocation, 15f))
            map.uiSettings.isZoomControlsEnabled = true
            // Keep the surrounding detail page easy to scroll.
            map.uiSettings.isScrollGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            status.visibility = View.GONE
        }
    }

    private fun applyPresetQty(qty: Int, concert: Concert) {
        if (concert.stock <= 0) {
            toast("This concert is sold out")
            return
        }
        etQuantity.setText(qty.coerceAtMost(concert.stock).toString())
        etQuantity.setSelection(etQuantity.text.length)
    }

    private fun refreshFavoriteIcon(userId: Int, concertId: Int) {
        val isSaved = ConcertRepository.isSaved(userId, concertId)
        ivFavorite.contentDescription = if (isSaved) "Remove from saved concerts" else "Save concert"
        ivFavorite.setImageResource(
            if (isSaved) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
        )
        ivFavorite.setColorFilter(
            ContextCompat.getColor(this, if (isSaved) R.color.cx_amber else android.R.color.white)
        )
    }

    private fun refreshStock(concert: Concert) {
        when {
            concert.stock <= 0 -> {
                tvStock.text = "Sold Out"
                tvStock.setBackgroundResource(R.drawable.bg_chip_danger)
                tvStock.setTextColor(ContextCompat.getColor(this, R.color.cx_danger))
            }
            concert.stock <= 20 -> {
                tvStock.text = "Only ${concert.stock} left"
                tvStock.setBackgroundResource(R.drawable.bg_chip_amber)
                tvStock.setTextColor(ContextCompat.getColor(this, R.color.cx_ink))
            }
            else -> {
                tvStock.text = "${concert.stock} tickets left"
                tvStock.setBackgroundResource(R.drawable.bg_chip_success)
                tvStock.setTextColor(ContextCompat.getColor(this, R.color.cx_success))
            }
        }
    }

    private fun setBuyButtonState(qty: Int?, concert: Concert) {
        val isValid = qty != null && qty > 0 && qty <= concert.stock
        btnBuy.isEnabled = isValid
        btnBuy.alpha = if (isValid) 1.0f else 0.45f
        findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilQuantity).error = when {
            etQuantity.text.isNullOrBlank() -> null
            qty == null || qty <= 0 -> "Enter a quantity greater than 0"
            qty > concert.stock -> "Only ${concert.stock} tickets available"
            else -> null
        }
        findViewById<View>(R.id.btnMinus).isEnabled = qty != null && qty > 0
        findViewById<View>(R.id.btnPlus).isEnabled = concert.stock > 0 && (qty ?: 0) < concert.stock
        if (isValid) {
            val total = ConcertRepository.formatRupiah(qty * concert.price)
            tvSubtotal.text = total
            btnBuy.text = if (qty == 1) "Buy 1 ticket" else "Buy $qty tickets"
        } else {
            tvSubtotal.text = "Rp 0"
            btnBuy.text = if (concert.stock == 0) "Sold out" else "Buy tickets"
        }
    }

    /** Returns true for invalid input; identical errors do not queue repeated Toasts. */
    private fun reportQuantityError(raw: String, concert: Concert, force: Boolean = false): Boolean {
        val qty = raw.toIntOrNull()
        val error = when {
            raw.isEmpty() -> "Quantity must be filled"
            qty == null || qty <= 0 -> "Quantity must be a number greater than 0"
            qty > concert.stock -> "Quantity exceeds available ticket stock (${concert.stock} left)"
            else -> null
        }
        if (error != null && (force || error != lastQuantityError)) toast(error)
        lastQuantityError = error
        return error != null
    }

    private fun toast(msg: String) {
        currentToast?.cancel()
        currentToast = Toast.makeText(this, msg, Toast.LENGTH_SHORT).also { it.show() }
    }

    override fun onDestroy() {
        currentToast?.cancel()
        super.onDestroy()
    }
}
