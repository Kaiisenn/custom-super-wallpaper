package com.custom.superwallpaper

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaPlayer
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class SuperWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var mp: MediaPlayer? = null
        private var registered = false
        private var hasPlayedSinceLock = false

        private val keyguardManager by lazy {
            getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        }

        private val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_USER_PRESENT -> playUnlockAnimation()
                    Intent.ACTION_SCREEN_OFF -> resetToStart()
                }
            }
        }

        private fun resetToStart() {
            hasPlayedSinceLock = false
            mp?.apply {
                if (isPlaying) pause()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    seekTo(0L, MediaPlayer.SEEK_PREVIOUS_SYNC)
                } else {
                    seekTo(0)
                }
            }
        }

        private fun playUnlockAnimation() {
            if (!hasPlayedSinceLock) {
                hasPlayedSinceLock = true
                mp?.start()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                if (keyguardManager.isKeyguardLocked) {
                    resetToStart()
                } else {
                    playUnlockAnimation()
                }
            } else if (keyguardManager.isKeyguardLocked) {
                resetToStart()
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            mp = MediaPlayer.create(this@SuperWallpaperService, R.raw.wallpaper)?.apply {
                setSurface(holder.surface)
                setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                isLooping = false
                setVolume(0f, 0f)
            }
            resetToStart()

            if (!registered) {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_OFF)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    registerReceiver(receiver, filter)
                }
                registered = true
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            mp?.setSurface(holder.surface)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            if (registered) {
                unregisterReceiver(receiver)
                registered = false
            }
            mp?.release()
            mp = null
        }
    }
}
