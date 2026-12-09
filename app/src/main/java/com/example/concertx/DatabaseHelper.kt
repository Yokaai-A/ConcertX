package com.example.concertx

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

data class User(val id: Int, val email: String, val username: String, val phone: String)

class DatabaseHelper(context: Context, databaseName: String = "concertx.db") :
    SQLiteOpenHelper(context, databaseName, null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE Users (
                UserID INTEGER PRIMARY KEY AUTOINCREMENT,
                Email TEXT NOT NULL,
                Username TEXT NOT NULL UNIQUE,
                PhoneNumber TEXT NOT NULL,
                Password TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE Concerts (
                ConcertID INTEGER PRIMARY KEY AUTOINCREMENT,
                Title TEXT, Artist TEXT, Venue TEXT, City TEXT,
                Latitude REAL, Longitude REAL, Date TEXT,
                Price INTEGER, Image TEXT, Description TEXT, Stock INTEGER)"""
        )
        db.execSQL(
            """CREATE TABLE "Transaction" (
                TransactionID INTEGER PRIMARY KEY AUTOINCREMENT,
                UserID INTEGER NOT NULL,
                ConcertID INTEGER NOT NULL,
                Quantity INTEGER NOT NULL,
                Zone TEXT,
                FOREIGN KEY (UserID) REFERENCES Users(UserID),
                FOREIGN KEY (ConcertID) REFERENCES Concerts(ConcertID))"""
        )
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE Transactions RENAME TO \"Transaction\"")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE \"Transaction\" ADD COLUMN Zone TEXT")
        }
    }

    private fun hash(password: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun userExists(userId: Int): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM Users WHERE UserID = ?", arrayOf(userId.toString())
    ).use { it.moveToFirst() }

    fun isUsernameTaken(username: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM Users WHERE Username = ?", arrayOf(username)
        ).use { return it.moveToFirst() }
    }

    fun registerUser(email: String, username: String, phone: String, password: String): Boolean {
        val values = ContentValues().apply {
            put("Email", email)
            put("Username", username)
            put("PhoneNumber", phone)
            put("Password", hash(password))
        }
        return writableDatabase.insert("Users", null, values) != -1L
    }

    fun login(username: String, password: String): User? {
        readableDatabase.rawQuery(
            "SELECT UserID, Email, Username, PhoneNumber FROM Users WHERE Username = ? AND Password = ?",
            arrayOf(username, hash(password))
        ).use {
            return if (it.moveToFirst())
                User(it.getInt(0), it.getString(1), it.getString(2), it.getString(3))
            else null
        }
    }

    private fun android.database.Cursor.concert() = Concert(
        getInt(getColumnIndexOrThrow("ConcertID")), getString(getColumnIndexOrThrow("Title")),
        getString(getColumnIndexOrThrow("Artist")), getString(getColumnIndexOrThrow("Venue")),
        getString(getColumnIndexOrThrow("City")), getDouble(getColumnIndexOrThrow("Latitude")),
        getDouble(getColumnIndexOrThrow("Longitude")), getString(getColumnIndexOrThrow("Date")),
        getInt(getColumnIndexOrThrow("Price")), getString(getColumnIndexOrThrow("Image")),
        getString(getColumnIndexOrThrow("Description")), getInt(getColumnIndexOrThrow("Stock"))
    )

    fun getConcerts(query: String = ""): List<Concert> {
        val keyword = "%" + query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        return readableDatabase.rawQuery(
            "SELECT * FROM Concerts WHERE Title LIKE ? ESCAPE '\\' OR Artist LIKE ? ESCAPE '\\' OR City LIKE ? ESCAPE '\\' ORDER BY ConcertID",
            arrayOf(keyword, keyword, keyword)
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.concert()) } }
    }

    fun getConcert(id: Int): Concert? = readableDatabase.rawQuery(
        "SELECT * FROM Concerts WHERE ConcertID = ?", arrayOf(id.toString())
    ).use { if (it.moveToFirst()) it.concert() else null }

    fun saveConcerts(concerts: List<Concert>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            concerts.forEach { concert ->
                val values = ContentValues().apply {
                    put("ConcertID", concert.concertId); put("Title", concert.title)
                    put("Artist", concert.artist); put("Venue", concert.venue); put("City", concert.city)
                    put("Latitude", concert.latitude); put("Longitude", concert.longitude)
                    put("Date", concert.date); put("Price", concert.price); put("Image", concert.image)
                    put("Description", concert.description)
                }
                val exists = db.update("Concerts", values, "ConcertID = ?", arrayOf(concert.concertId.toString()))
                if (exists == 0) {
                    values.put("Stock", concert.stock)
                    db.insertOrThrow("Concerts", null, values)
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun getTransactions(userId: Int): List<TransactionWithConcert> = readableDatabase.rawQuery(
        "SELECT t.TransactionID, t.UserID, t.Quantity, t.Zone, c.* FROM \"Transaction\" t JOIN Concerts c ON c.ConcertID = t.ConcertID WHERE t.UserID = ? ORDER BY t.TransactionID DESC",
        arrayOf(userId.toString())
    ).use { cursor -> buildList {
        while (cursor.moveToNext()) {
            val concert = cursor.concert()
            add(TransactionWithConcert(Transaction(cursor.getInt(0), cursor.getInt(1), concert.concertId, cursor.getInt(2), TicketZone.fromStorage(cursor.getString(3))), concert))
        }
    } }

    fun buyTickets(userId: Int, concertId: Int, quantity: Int, zone: TicketZone? = null): Boolean {
        if (quantity <= 0) return false
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val stock = getConcert(concertId)?.stock ?: return false
            if (quantity > stock) return false
            val values = ContentValues().apply {
                put("UserID", userId); put("ConcertID", concertId); put("Quantity", quantity)
                put("Zone", zone?.name)
            }
            db.insertOrThrow("\"Transaction\"", null, values)
            db.execSQL("UPDATE Concerts SET Stock = Stock - ? WHERE ConcertID = ?", arrayOf(quantity, concertId))
            db.setTransactionSuccessful()
            true
        } catch (_: android.database.SQLException) { false }
        finally { db.endTransaction() }
    }

    fun changeTransaction(userId: Int, transactionId: Int, quantity: Int?): Boolean {
        if (quantity != null && quantity <= 0) return false
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val item = getTransactions(userId).find { it.transaction.transactionId == transactionId } ?: return false
            val difference = (quantity ?: 0) - item.transaction.quantity
            if (difference > item.concert.stock) return false
            if (quantity == null) {
                db.delete("\"Transaction\"", "TransactionID = ? AND UserID = ?", arrayOf(transactionId.toString(), userId.toString()))
            } else {
                val values = ContentValues().apply { put("Quantity", quantity) }
                db.update("\"Transaction\"", values, "TransactionID = ? AND UserID = ?", arrayOf(transactionId.toString(), userId.toString()))
            }
            db.execSQL("UPDATE Concerts SET Stock = Stock - ? WHERE ConcertID = ?", arrayOf(difference, item.concert.concertId))
            db.setTransactionSuccessful()
            true
        } catch (_: android.database.SQLException) { false }
        finally { db.endTransaction() }
    }
}
