package com.ayoubzulfiqar.watchit

import android.app.Application
import com.ayoubzulfiqar.watchit.data.local.PlatformStorage
import com.ayoubzulfiqar.watchit.player.PlatformDownloader
import com.ayoubzulfiqar.watchit.player.PlatformMediaHandler

class WatchItApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PlatformStorage.init(this)
        PlatformMediaHandler.init(this)
        PlatformDownloader.init(this)
    }
}
