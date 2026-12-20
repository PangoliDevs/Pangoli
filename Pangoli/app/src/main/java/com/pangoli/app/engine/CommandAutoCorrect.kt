package com.pangoli.app.engine

object CommandAutoCorrect {
    private val phraseReplacements = listOf(
        Regex("\\binsta\\s*gram\\b", RegexOption.IGNORE_CASE) to "Instagram",
        Regex("\\bwhats\\s*app\\b", RegexOption.IGNORE_CASE) to "WhatsApp",
        Regex("\\bwhat's\\s*app\\b", RegexOption.IGNORE_CASE) to "WhatsApp",
        Regex("\\byou\\s*tube\\b", RegexOption.IGNORE_CASE) to "YouTube",
        Regex("\\btik\\s*tok\\b", RegexOption.IGNORE_CASE) to "TikTok",
        Regex("\\btic\\s*toc\\b", RegexOption.IGNORE_CASE) to "TikTok",
        Regex("\\bface\\s*book\\b", RegexOption.IGNORE_CASE) to "Facebook",
        Regex("\\bsnap\\s*chat\\b", RegexOption.IGNORE_CASE) to "Snapchat",
        Regex("\\bfolow\\b", RegexOption.IGNORE_CASE) to "follow",
        Regex("\\bserch\\b", RegexOption.IGNORE_CASE) to "search",
        Regex("\\bcoment\\b", RegexOption.IGNORE_CASE) to "comment",
        Regex("\\bmesage\\b", RegexOption.IGNORE_CASE) to "message",
        Regex("\\bopen\\s+up\\b", RegexOption.IGNORE_CASE) to "open"
    )

    fun normalize(raw: String): String {
        var text = raw.trim().replace(Regex("\\s+"), " ")
        for ((pattern, replacement) in phraseReplacements) {
            text = pattern.replace(text, replacement)
        }
        return text
    }
}
