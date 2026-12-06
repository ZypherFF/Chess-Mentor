package dev.chessmentor.app

import android.app.Application

/** Aplica o idioma salvo assim que o processo nasce, antes de qualquer tela ou do serviço. */
class MentorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LanguageStore(this).apply()
    }
}
