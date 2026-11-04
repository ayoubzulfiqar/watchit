package com.ayoubzulfiqar.watchit.player

expect object PlatformMediaHandler {
    /** Opens a downloaded local file with the platform's default handler (external player). */
    fun openFile(filePath: String, mimeType: String): Boolean

    /** Shares a local file through the platform share sheet. */
    fun shareFile(filePath: String, mimeType: String): Boolean

    /** Hands a remote stream URL to an external media player (VLC, MX Player, QuickTime...). */
    fun openExternalUrl(url: String, mimeType: String, referer: String? = null): Boolean

    /** Opens a web page in the system browser. */
    fun openInBrowser(url: String): Boolean

    /** Shares plain text (e.g. a page link). */
    fun shareText(text: String, subject: String = ""): Boolean

    fun fileExists(filePath: String): Boolean

    fun deleteFile(filePath: String): Boolean
}
