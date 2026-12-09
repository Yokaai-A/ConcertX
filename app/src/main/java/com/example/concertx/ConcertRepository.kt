package com.example.concertx

import android.content.Context
import com.android.volley.Request
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.Volley
import java.text.NumberFormat
import java.util.Locale

/**
 * SQLite-backed catalogue and transactions used by the current UI.
 */
object ConcertRepository {

    private lateinit var appContext: Context
    private lateinit var database: DatabaseHelper

    fun initialize(context: Context) {
        appContext = context.applicationContext
        database = DatabaseHelper(appContext)
    }

    private val concerts: List<Concert> get() = database.getConcerts()

    private val savedByUser = mutableMapOf<Int, MutableSet<Int>>()

    private const val API_URL =
        "https://gist.githubusercontent.com/axelkrnwn/31139c9cfee4aca4acee3a36907a8c7e/raw/f4be1d6783d4331363e92b1bc450bf77259ea07c/concertx.json"

    /** Fetch and parse the assignment JSON. Keep the cached catalogue on network errors. */
    fun fetchConcerts(context: Context, onComplete: (Boolean) -> Unit) {
        val request = JsonArrayRequest(Request.Method.GET, API_URL, null,
            { response ->
                try {
                    val fetched = (0 until response.length()).map { index ->
                        val item = response.getJSONObject(index)
                        Concert(
                            item.getInt("concertId"), item.getString("title"),
                            item.getString("artist"), item.getString("venue"),
                            item.getString("city"), item.getDouble("latitude"),
                            item.getDouble("longitude"), item.getString("date"),
                            item.getInt("price"), item.getString("image"),
                            item.getString("description"), item.getInt("stock")
                        )
                    }
                    if (fetched.isEmpty()) {
                        onComplete(false)
                    } else {
                        database.saveConcerts(fetched)
                        onComplete(true)
                    }
                } catch (_: Exception) {
                    onComplete(false)
                }
            }, { onComplete(false) })
        Volley.newRequestQueue(context.applicationContext).add(request)
    }

    enum class SortMode(val label: String) {
        DEFAULT("Recommended"),
        PRICE_LOW("Lowest Price"),
        PRICE_HIGH("Highest Price"),
        STOCK_LOW("Almost Sold Out")
    }

    fun getAllConcerts(): List<Concert> = concerts.toList()

    fun getFeaturedConcerts(): List<Concert> = concerts.take(3)

    fun getConcertById(concertId: Int): Concert? =
        database.getConcert(concertId)

    fun isSaved(userId: Int, concertId: Int): Boolean =
        savedByUser[userId]?.contains(concertId) == true

    fun toggleSaved(userId: Int, concertId: Int): Boolean {
        val set = savedByUser.getOrPut(userId) { mutableSetOf() }
        return if (set.contains(concertId)) {
            set.remove(concertId)
            false
        } else {
            set.add(concertId)
            true
        }
    }

    fun getSavedCount(userId: Int): Int = savedByUser[userId]?.size ?: 0

    fun getConcertsFiltered(
        city: String,
        savedOnly: Boolean,
        userId: Int,
        sortMode: SortMode
    ): List<Concert> {
        var list = if (city.equals("All", ignoreCase = true)) {
            concerts.toList()
        } else {
            concerts.filter { it.city.equals(city, ignoreCase = true) }
        }
        if (savedOnly) {
            val savedIds = savedByUser[userId].orEmpty()
            list = list.filter { it.concertId in savedIds }
        }
        return when (sortMode) {
            SortMode.DEFAULT -> list
            SortMode.PRICE_LOW -> list.sortedBy { it.price }
            SortMode.PRICE_HIGH -> list.sortedByDescending { it.price }
            SortMode.STOCK_LOW -> list.sortedBy { it.stock }
        }
    }

    fun searchConcerts(query: String): List<Concert> = database.getConcerts(query)

    fun getTransactionsForUser(userId: Int): List<TransactionWithConcert> = database.getTransactions(userId)

    fun buyTickets(userId: Int, concertId: Int, quantity: Int): Boolean =
        database.buyTickets(userId, concertId, quantity)

    fun updateTransactionQuantity(transactionId: Int, newQuantity: Int): Boolean =
        database.changeTransaction(SessionManager.userId(appContext), transactionId, newQuantity)

    fun deleteTransaction(transactionId: Int): Boolean =
        database.changeTransaction(SessionManager.userId(appContext), transactionId, null)

    fun formatRupiah(amount: Int): String {
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${formatter.format(amount)}"
    }

    fun formatDate(date: String): String = runCatching {
        java.time.LocalDate.parse(date).format(
            java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
        )
    }.getOrDefault(date)

    fun posterResId(image: String): Int = when (image) {
        "lany" -> R.drawable.lany
        "niki" -> R.drawable.niki
        "tulus" -> R.drawable.tulus
        "poster_soundwave" -> R.drawable.poster_soundwave
        "poster_harmonies" -> R.drawable.poster_harmonies
        "poster_electric" -> R.drawable.poster_electric
        "poster_senja" -> R.drawable.poster_senja
        "poster_revival" -> R.drawable.poster_revival
        else -> R.drawable.poster_soundwave
    }

    fun getConcertsByCity(city: String): List<Concert> {
        if (city.equals("All", ignoreCase = true)) return getAllConcerts()
        return concerts.filter { it.city.equals(city, ignoreCase = true) }
    }

    fun getTotalTicketsForUser(userId: Int): Int =
        getTransactionsForUser(userId).sumOf { it.transaction.quantity }

    fun getTotalSpentForUser(userId: Int): Int =
        getTransactionsForUser(userId).sumOf { it.transaction.quantity * it.concert.price }
}
