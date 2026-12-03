package com.example.concertx

import java.text.NumberFormat
import java.util.Locale

/**
 * Temporary in-memory repository for Concerts and Transactions.
 * Structured to mirror the ConcertX ERD so SQLite + Volley can be plugged in later
 * without changing UI/UX code.
 */
object ConcertRepository {

    private var nextTransactionId = 1

    // UI fixture copied from the assignment JSON. Persistent storage is deferred.
    private val concerts = mutableListOf(
        Concert(1, "Lany: A Beautiful Blur World Tour", "Lany", "Indonesia Arena", "Jakarta",
            -6.2153, 106.8036, "2026-10-29", 1500000, "lany",
            "Lany brings their dreamy synth-pop sound to Jakarta as part of their world tour, performing fan favorites and songs from their latest album.", 200),
        Concert(2, "NIKI: Buzz World Tour", "NIKI", "Jogja Expo Center", "Jogjakarta",
            -7.7956, 110.3865, "2026-07-04", 950000, "niki",
            "Indonesian-born singer NIKI returns home for an intimate show featuring her soulful vocals and introspective songwriting.", 150),
        Concert(3, "Tulus: Manusia Tour", "Tulus", "Grand City Convex", "Surabaya",
            -7.2575, 112.7521, "2026-05-01", 450000, "tulus",
            "Tulus brings his soulful ballads and latest album tracks to an intimate venue in Surabaya.", 100)
    )

    private val transactions = mutableListOf<Transaction>()
    private val savedByUser = mutableMapOf<Int, MutableSet<Int>>()

    enum class SortMode(val label: String) {
        DEFAULT("Recommended"),
        PRICE_LOW("Lowest Price"),
        PRICE_HIGH("Highest Price"),
        STOCK_LOW("Almost Sold Out")
    }

    fun getAllConcerts(): List<Concert> = concerts.toList()

    fun getFeaturedConcerts(): List<Concert> = concerts.take(3)

    fun getConcertById(concertId: Int): Concert? =
        concerts.find { it.concertId == concertId }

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

    fun searchConcerts(query: String): List<Concert> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return getAllConcerts()
        return concerts.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.city.lowercase().contains(q)
        }
    }

    fun getTransactionsForUser(userId: Int): List<TransactionWithConcert> {
        return transactions
            .filter { it.userId == userId }
            .mapNotNull { tx ->
                val concert = getConcertById(tx.concertId) ?: return@mapNotNull null
                TransactionWithConcert(tx, concert)
            }
    }

    fun buyTickets(userId: Int, concertId: Int, quantity: Int): Boolean {
        val concert = getConcertById(concertId) ?: return false
        if (quantity <= 0 || quantity > concert.stock) return false

        concert.stock -= quantity
        transactions.add(
            Transaction(
                transactionId = nextTransactionId++,
                userId = userId,
                concertId = concertId,
                quantity = quantity
            )
        )
        return true
    }

    fun updateTransactionQuantity(transactionId: Int, newQuantity: Int): Boolean {
        if (newQuantity <= 0) return false
        val tx = transactions.find { it.transactionId == transactionId } ?: return false
        val concert = getConcertById(tx.concertId) ?: return false

        val diff = newQuantity - tx.quantity
        if (diff > concert.stock) return false

        concert.stock -= diff
        tx.quantity = newQuantity
        return true
    }

    fun deleteTransaction(transactionId: Int): Boolean {
        val index = transactions.indexOfFirst { it.transactionId == transactionId }
        if (index == -1) return false
        val tx = transactions.removeAt(index)
        getConcertById(tx.concertId)?.let { it.stock += tx.quantity }
        return true
    }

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
        transactions.filter { it.userId == userId }.sumOf { it.quantity }

    fun getTotalSpentForUser(userId: Int): Int =
        getTransactionsForUser(userId).sumOf { it.transaction.quantity * it.concert.price }
}
