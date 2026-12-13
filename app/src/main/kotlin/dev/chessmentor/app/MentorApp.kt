package dev.chessmentor.app

import android.app.Application

/** Applies the saved language as soon as the process starts. */
class MentorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LanguageStore(this).apply()
    }
}
