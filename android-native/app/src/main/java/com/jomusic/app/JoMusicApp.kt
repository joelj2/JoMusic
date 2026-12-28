package com.jomusic.app

import android.app.Application
import com.jomusic.app.data.NewPipeDownloader
import org.schabi.newpipe.extractor.NewPipe

class JoMusicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(NewPipeDownloader.getInstance())
    }
}
