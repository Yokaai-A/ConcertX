package com.example.concertx

data class Concert(
    val concertId: Int,
    val title: String,
    val artist: String,
    val venue: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val date: String,
    val price: Int,
    val image: String,
    val description: String,
    var stock: Int
)

data class Transaction(
    val transactionId: Int,
    val userId: Int,
    val concertId: Int,
    var quantity: Int,
    val zone: TicketZone? = null
)

data class TransactionWithConcert(
    val transaction: Transaction,
    val concert: Concert
)

enum class TicketZone(val label: String, val description: String) {
    FESTIVAL("Festival", "Standing floor with room to move."),
    TRIBUNE("Tribune", "Surrounding seating with a wider stage view."),
    VIP("VIP", "Front section, closest to the stage.");

    companion object {
        fun fromStorage(value: String?): TicketZone? = entries.find { it.name == value }
    }
}

enum class VenueLayout(val label: String) {
    STADIUM("Stadium layout"), CONCERT("Concert hall layout");

    companion object {
        fun forVenue(venue: String): VenueLayout =
            if (listOf("arena", "stadium", "stadion").any { venue.contains(it, ignoreCase = true) }) STADIUM
            else CONCERT
    }
}
