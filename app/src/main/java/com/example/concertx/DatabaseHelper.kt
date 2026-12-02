package com.example.concertx

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.security.MessageDigest

data class User(val id: Int, val email: String, val username: String, val phone: String)

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "concertx.db", null, 1) {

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
        // "Transaction" is an SQL keyword, so the table is named Transactions
        db.execSQL(
            """CREATE TABLE Transactions (
                TransactionID INTEGER PRIMARY KEY AUTOINCREMENT,
                UserID INTEGER NOT NULL,
                ConcertID INTEGER NOT NULL,
                Quantity INTEGER NOT NULL,
                FOREIGN KEY (UserID) REFERENCES Users(UserID),
                FOREIGN KEY (ConcertID) REFERENCES Concerts(ConcertID))"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS Transactions")
        db.execSQL("DROP TABLE IF EXISTS Concerts")
        db.execSQL("DROP TABLE IF EXISTS Users")
        onCreate(db)
    }

    private fun hash(password: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray())
            .joinToString("") { "%02x".format(it) }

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

    /** Returns the user if username + password match, otherwise null. */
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
}
