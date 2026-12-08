package me.yoganata.zyn.data.update

/** One renderable line of the release notes carried by `version.json`. */
data class ReleaseNoteLine(
    val text: String,
    val heading: Boolean = false,
    val bullet: Boolean = false
)

/**
 * Flattens the Markdown in `version.json` into headings, bullets, and plain
 * lines. The update dialog cannot render Markdown, and showing the raw
 * `### Added` / `-` text looked broken. Continuation lines of a wrapped bullet
 * are joined back into one line so each bullet reads as a sentence.
 */
fun parseReleaseNotes(notes: String): List<ReleaseNoteLine> {
    val lines = mutableListOf<ReleaseNoteLine>()
    var bullet: StringBuilder? = null

    fun flushBullet() {
        val text = bullet?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) lines += ReleaseNoteLine(text = text, bullet = true)
        bullet = null
    }

    notes.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.isEmpty() -> flushBullet()
            line.startsWith("#") -> {
                flushBullet()
                val heading = line.trimStart('#').trim()
                if (heading.isNotEmpty()) {
                    lines += ReleaseNoteLine(text = heading, heading = true)
                }
            }
            (line.startsWith("-") || line.startsWith("*")) &&
                (line.length == 1 || line[1] == ' ') -> {
                flushBullet()
                bullet = StringBuilder(line.drop(1).trim())
            }
            bullet != null -> bullet!!.append(' ').append(line)
            else -> lines += ReleaseNoteLine(text = line)
        }
    }
    flushBullet()
    return lines
}
