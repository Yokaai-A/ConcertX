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
    var quantity: Int
)

data class TransactionWithConcert(
    val transaction: Transaction,
    val concert: Concert
)
