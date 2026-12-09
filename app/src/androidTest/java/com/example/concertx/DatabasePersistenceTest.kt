package com.example.concertx

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabasePersistenceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun persistenceStockOwnershipAndForeignKeys() {
        val name = "sqlite-check-${System.nanoTime()}.db"
        var helper = DatabaseHelper(context, name)
        try {
            assertTrue(helper.registerUser("test@example.com", "buyer", "081234567890", "secret"))
            val user = helper.login("buyer", "secret")!!
            val concert = Concert(1, "Test Concert", "NIKI", "Arena", "Jakarta", -6.2, 106.8,
                "2026-10-29", 100000, "niki", "Test", 10)
            helper.saveConcerts(listOf(concert))
            assertEquals(1, helper.getConcerts("nIk").size)
            assertTrue(helper.getConcerts("%").isEmpty())
            assertFalse(helper.buyTickets(999999, 1, 2))
            assertEquals(10, helper.getConcert(1)!!.stock)
            assertFalse(helper.buyTickets(user.id, 1, 11))
            assertTrue(helper.buyTickets(user.id, 1, 3, TicketZone.VIP))
            helper.close()
            helper = DatabaseHelper(context, name)
            assertEquals(7, helper.getConcert(1)!!.stock)
            val order = helper.getTransactions(user.id).single().transaction
            assertEquals(3, order.quantity)
            assertEquals(TicketZone.VIP, order.zone)
            assertTrue(helper.getTransactions(999999).isEmpty())
            assertFalse(helper.changeTransaction(999999, order.transactionId, 1))
            assertFalse(helper.changeTransaction(user.id, order.transactionId, 11))
            assertFalse(helper.changeTransaction(user.id, order.transactionId, 0))
            assertTrue(helper.changeTransaction(user.id, order.transactionId, 5))
            assertEquals(TicketZone.VIP, helper.getTransactions(user.id).single().transaction.zone)
            assertEquals(5, helper.getConcert(1)!!.stock)
            helper.saveConcerts(listOf(concert.copy(title = "Updated")))
            assertEquals(5, helper.getConcert(1)!!.stock)
            assertTrue(helper.changeTransaction(user.id, order.transactionId, 2))
            assertEquals(8, helper.getConcert(1)!!.stock)
            assertTrue(helper.changeTransaction(user.id, order.transactionId, null))
            assertEquals(10, helper.getConcert(1)!!.stock)
            assertTrue(helper.getTransactions(user.id).isEmpty())
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun upgradePreservesExistingAccountsAndOrders() {
        val name = "migration-check-${System.nanoTime()}.db"
        try {
            SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { db ->
                db.execSQL("CREATE TABLE Users (UserID INTEGER PRIMARY KEY, Email TEXT, Username TEXT, PhoneNumber TEXT, Password TEXT)")
                db.execSQL("CREATE TABLE Concerts (ConcertID INTEGER PRIMARY KEY, Title TEXT, Artist TEXT, Venue TEXT, City TEXT, Latitude REAL, Longitude REAL, Date TEXT, Price INTEGER, Image TEXT, Description TEXT, Stock INTEGER)")
                db.execSQL("CREATE TABLE Transactions (TransactionID INTEGER PRIMARY KEY, UserID INTEGER, ConcertID INTEGER, Quantity INTEGER, FOREIGN KEY (UserID) REFERENCES Users(UserID), FOREIGN KEY (ConcertID) REFERENCES Concerts(ConcertID))")
                db.execSQL("INSERT INTO Users VALUES (1, 'a@b.com', 'existing', '081234567890', 'hash')")
                db.execSQL("INSERT INTO Concerts VALUES (1, 'Show', 'Artist', 'Arena', 'Jakarta', 0, 0, '2026-10-29', 100, 'niki', 'Description', 8)")
                db.execSQL("INSERT INTO Transactions VALUES (1, 1, 1, 2)")
                db.version = 1
            }
            DatabaseHelper(context, name).use { helper ->
                assertTrue(helper.isUsernameTaken("existing"))
                assertEquals(2, helper.getTransactions(1).single().transaction.quantity)
                assertEquals(8, helper.getConcert(1)!!.stock)
                assertEquals(3, helper.readableDatabase.version)
                assertNull(helper.getTransactions(1).single().transaction.zone)
            }
        } finally { context.deleteDatabase(name) }
    }
}
