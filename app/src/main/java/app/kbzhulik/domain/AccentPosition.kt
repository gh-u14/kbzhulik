package app.kbzhulik.domain

enum class AccentPosition(val key: String) {
    Top("top"),
    Center("center"),
    Bottom("bottom"),
    None("none");

    companion object {
        val Default = Center

        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: Default
    }
}
