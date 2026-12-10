package com.example

import android.content.Context
import com.example.data.local.CameraPrefsStore
import com.example.data.local.RetCamDatabase
import com.example.data.repository.FilmPackRepository
import com.example.data.repository.FilmPreviewCache
import com.example.data.repository.PrintRepository

/**
 * Lightweight manual dependency container for RetCam repositories and persistence.
 */
class RetCamContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database: RetCamDatabase by lazy {
        RetCamDatabase.getInstance(appContext)
    }

    val printRepository: PrintRepository by lazy {
        PrintRepository(appContext, database.printDao())
    }

    val filmPackRepository: FilmPackRepository by lazy {
        FilmPackRepository(appContext)
    }

    val filmPreviewCache: FilmPreviewCache by lazy {
        FilmPreviewCache(appContext)
    }

    val cameraPrefsStore: CameraPrefsStore by lazy {
        CameraPrefsStore(appContext)
    }
}
