package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class ConcertDetailActivity : AppCompatActivity() {

    private var concertId: Int = -1
    private lateinit var tvStock: TextView
    private lateinit var tvSubtotal: TextView
    private lateinit var etQuantity: EditText
    private lateinit var btnBuy: Button
    private lateinit var ivFavorite: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_concert_detail)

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
        findViewById<TextView>(R.id.tvCity).text = "• ${concert.city}"
        findViewById<TextView>(R.id.tvDate).text = concert.date
        findViewById<TextView>(R.id.tvPrice).text = ConcertRepository.formatRupiah(concert.price)
        findViewById<TextView>(R.id.tvDescription).text = concert.description

        findViewById<TextView>(R.id.tvMapMarkerName).text = "${concert.venue}, ${concert.city}"
        findViewById<TextView>(R.id.tvMapCoordinates).text =
            "Lat: ${concert.latitude}, Lng: ${concert.longitude}"

        findViewById<View>(R.id.cardMapPreview).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(concert.venue)
                .setMessage(
                    "City: ${concert.city}\n" +
                        "Latitude: ${concert.latitude}\n" +
                        "Longitude: ${concert.longitude}\n\n" +
                        "Google Maps SDK marker will appear here once Maps integration is enabled."
                )
                .setPositiveButton("OK", null)
                .show()
        }

        tvStock = findViewById(R.id.tvStock)
        tvSubtotal = findViewById(R.id.tvSubtotal)
        etQuantity = findViewById(R.id.etQuantity)
        btnBuy = findViewById(R.id.btnBuy)

        refreshStock(concert)
        setBuyButtonState(null, concert)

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
                val qty = s?.toString()?.trim()?.toIntOrNull()
                setBuyButtonState(qty, concert)
            }
        })

        btnBuy.setOnClickListener {
            val raw = etQuantity.text.toString().trim()
            if (raw.isEmpty()) {
                toast("Quantity must be filled")
                return@setOnClickListener
            }
            val qty = raw.toIntOrNull()
            if (qty == null || qty <= 0) {
                toast("Quantity must be a number greater than 0")
                return@setOnClickListener
            }
            if (qty > concert.stock) {
                toast("Quantity exceeds available ticket stock (${concert.stock} left)")
                return@setOnClickListener
            }

            if (ConcertRepository.buyTickets(userId, concert.concertId, qty)) {
                val total = ConcertRepository.formatRupiah(qty * concert.price)
                toast("Purchased $qty ticket(s) ($total)!")
                etQuantity.setText("")
                refreshStock(concert)

                AlertDialog.Builder(this)
                    .setTitle("Tickets Confirmed!")
                    .setMessage(
                        "You secured $qty ticket(s) for ${concert.title} ($total).\n\n" +
                            "Your e-ticket pass is now ready in My Tickets."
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
        val isValid = qty != null && qty > 0
        btnBuy.isEnabled = isValid
        btnBuy.alpha = if (isValid) 1.0f else 0.45f
        if (qty != null && qty > 0) {
            val total = ConcertRepository.formatRupiah(qty * concert.price)
            tvSubtotal.text = total
            btnBuy.text = if (qty == 1) "Buy 1 Ticket • $total" else "Buy $qty Tickets • $total"
        } else {
            tvSubtotal.text = "Rp 0"
            btnBuy.text = "Buy Ticket"
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
