package ca.fromgravelhill.gospel.ui

/** Places in the app. Ids contain slashes, so they are encoded in the route. */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val AUDIO = "audio"
    const val SAVED = "saved"
    const val MORE = "more"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYER = "player"

    fun item(kind: String, id: String) = "item/$kind/${encodeArg(id)}"
    fun reader(kind: String, id: String, file: Int = 0) = "reader/$kind/${encodeArg(id)}?file=$file"
    fun group(id: String) = "group/${encodeArg(id)}"
    fun session(id: String) = "session/${encodeArg(id)}"
    fun page(id: String) = "page/$id"

    /** Percent-encodes everything except letters, digits and - . _ ~ (the same as Android's Uri.encode). */
    fun encodeArg(value: String): String = buildString {
        for (b in value.encodeToByteArray()) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '.' || ch == '_' || ch == '~') {
                append(ch)
            } else {
                append('%')
                append(HEX[c shr 4])
                append(HEX[c and 0x0F])
            }
        }
    }

    private const val HEX = "0123456789ABCDEF"
}
