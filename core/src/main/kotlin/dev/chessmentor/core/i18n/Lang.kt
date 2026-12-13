package dev.chessmentor.core.i18n

/** App languages. English is the default. */
enum class Lang(val code: String, val nativeName: String, val flag: String) {
    EN("en", "English", "🇺🇸"),
    PT_BR("pt-BR", "Português (Brasil)", "🇧🇷"),
    ES("es", "Español", "🇪🇸");

    companion object {
        val DEFAULT = EN

        /** Accepts "pt-BR", "pt_br", "PT", "es-MX"… and falls back to English. */
        fun fromCode(code: String?): Lang {
            val c = code?.lowercase()?.replace('_', '-') ?: return DEFAULT
            return entries.firstOrNull { it.code.lowercase() == c }
                ?: entries.firstOrNull { it.code.substringBefore('-').lowercase() == c.substringBefore('-') }
                ?: DEFAULT
        }
    }
}

/** Text in three languages, resolved on use so it follows language changes. */
class Tr(val en: String, val pt: String, val es: String) {
    fun get(lang: Lang = L.lang): String = when (lang) {
        Lang.EN -> en
        Lang.PT_BR -> pt
        Lang.ES -> es
    }
    override fun toString() = get()
}

/** Active language and translation helpers. Changing [lang] affects all text generated afterwards. */
object L {
    @Volatile var lang: Lang = Lang.DEFAULT

    fun t(en: String, pt: String, es: String): String = when (lang) {
        Lang.EN -> en
        Lang.PT_BR -> pt
        Lang.ES -> es
    }

    fun tr(en: String, pt: String, es: String) = Tr(en, pt, es)
}
