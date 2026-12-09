package com.example.concertx

import android.app.Application

class ConcertXApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ConcertRepository.initialize(this)
    }
}
