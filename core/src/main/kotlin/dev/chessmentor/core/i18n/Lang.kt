package dev.chessmentor.core.i18n

/** Idiomas do app. O inglês é o padrão. */
enum class Lang(val code: String, val nativeName: String, val flag: String) {
    EN("en", "English", "🇺🇸"),
    PT_BR("pt-BR", "Português (Brasil)", "🇧🇷"),
    ES("es", "Español", "🇪🇸");

    companion object {
        val DEFAULT = EN

        /** Aceita "pt-BR", "pt_br", "PT", "es-MX"… e cai no inglês quando não reconhece. */
        fun fromCode(code: String?): Lang {
            val c = code?.lowercase()?.replace('_', '-') ?: return DEFAULT
            return entries.firstOrNull { it.code.lowercase() == c }
                ?: entries.firstOrNull { it.code.substringBefore('-').lowercase() == c.substringBefore('-') }
                ?: DEFAULT
        }
    }
}

/** Texto em três idiomas, resolvido no momento do uso (então acompanha a troca de idioma). */
class Tr(val en: String, val pt: String, val es: String) {
    fun get(lang: Lang = L.lang): String = when (lang) {
        Lang.EN -> en
        Lang.PT_BR -> pt
        Lang.ES -> es
    }
    override fun toString() = get()
}

/** Idioma ativo + atalhos de tradução. Trocar [lang] muda todo texto gerado dali em diante. */
object L {
    @Volatile var lang: Lang = Lang.DEFAULT

    fun t(en: String, pt: String, es: String): String = when (lang) {
        Lang.EN -> en
        Lang.PT_BR -> pt
        Lang.ES -> es
    }

    fun tr(en: String, pt: String, es: String) = Tr(en, pt, es)
}
