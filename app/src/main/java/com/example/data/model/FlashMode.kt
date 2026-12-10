package com.example.data.model

import androidx.camera.core.ImageCapture

enum class FlashMode {
    AUTO,
    ON,
    OFF;

    fun next(): FlashMode = when (this) {
        AUTO -> ON
        ON -> OFF
        OFF -> AUTO
    }

    fun toCameraXFlashMode(): Int = when (this) {
        AUTO -> ImageCapture.FLASH_MODE_AUTO
        ON -> ImageCapture.FLASH_MODE_ON
        OFF -> ImageCapture.FLASH_MODE_OFF
    }

    companion object {
        fun fromName(name: String?): FlashMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}
