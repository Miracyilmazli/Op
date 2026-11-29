package com.deviceoptimizer.app

import android.app.Application

class OptimizerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Room veritabanı ilk kullanımda lazy başlatılır (ScanHistoryDatabase.getInstance).
        // Burada ek bir global init gerekmiyor; gelecekte crash reporting vb. buraya eklenir.
    }
}
