package app.kbzhulik.data

import app.kbzhulik.domain.Validation
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Колонка `tags`: JSON-массив строк. Пустая колонка и `[]` — нет тэгов. */
internal object TagColumn {
    private val json = Json
    private val list = ListSerializer(String.serializer())

    fun encode(tags: List<String>): String {
        val clean = Validation.normalizeTags(tags)
        if (clean.isEmpty()) return ""
        return json.encodeToString(list, clean)
    }

    fun decode(stored: String): List<String> {
        val text = stored.trim()
        if (text.isEmpty() || text == "[]") return emptyList()
        return Validation.normalizeTags(json.decodeFromString(list, text))
    }
}
