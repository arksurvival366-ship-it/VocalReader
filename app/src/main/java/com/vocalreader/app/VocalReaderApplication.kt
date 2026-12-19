package com.vocalreader.app

import android.app.Application

class VocalReaderApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContextHolder.context = this
    }
}
