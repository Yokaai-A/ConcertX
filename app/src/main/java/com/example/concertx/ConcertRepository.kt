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

    private val concerts = mutableListOf(
        Concert(
            concertId = 1,
            title = "Nusantara Soundwave Tour 2026",
            artist = "Hindia & .Feast",
            venue = "Indonesia Arena",
            city = "Jakarta",
            latitude = -6.2153,
            longitude = 106.8036,
            date = "14 Nov 2026",
            price = 750000,
            image = "poster_soundwave",
            description = "An electrifying full-production arena night celebrating Indonesian alternative rock and indie anthems with 360-degree stage visuals and special guest collaborations.",
            stock = 45
        ),
        Concert(
            concertId = 2,
            title = "Midnight Harmonies Live",
            artist = "Tulus",
            venue = "Jogja Expo Center",
            city = "Jogjakarta",
            latitude = -7.7956,
            longitude = 110.3865,
            date = "22 Nov 2026",
            price = 550000,
            image = "poster_harmonies",
            description = "An intimate orchestral concert experience featuring rearranged classics, acoustic storytelling, and warm stage lighting in the heart of Jogjakarta.",
            stock = 30
        ),
        Concert(
            concertId = 3,
            title = "East Java Electric Fest",
            artist = "Rich Brian & NIKI",
            venue = "Grand City Convex",
            city = "Surabaya",
            latitude = -7.2575,
            longitude = 112.7521,
            date = "05 Dec 2026",
            price = 950000,
            image = "poster_electric",
            description = "A high-energy homecoming showcase bringing world-class hip-hop, R&B, and synth-pop performances to Surabaya's premier convention hall.",
            stock = 60
        ),
        Concert(
            concertId = 4,
            title = "Senja Akustik Sessions",
            artist = "Payung Teduh x Pusakata",
            venue = "Jogja Expo Center",
            city = "Jogjakarta",
            latitude = -7.7956,
            longitude = 110.3865,
            date = "12 Dec 2026",
            price = 420000,
            image = "poster_senja",
            description = "A poetic evening of folk-jazz melodies, brass arrangements, and timeless sing-along ballads under warm amber stage lights.",
            stock = 25
        ),
        Concert(
            concertId = 5,
            title = "Jakarta Rock Revival",
            artist = "Sheila On 7",
            venue = "Indonesia Arena",
            city = "Jakarta",
            latitude = -6.2153,
            longitude = 106.8036,
            date = "19 Dec 2026",
            price = 680000,
            image = "poster_revival",
            description = "Relive two decades of iconic Indonesian pop-rock hits in a massive stadium sing-along celebration.",
            stock = 18
        )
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

    fun posterResId(image: String): Int = when (image) {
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
