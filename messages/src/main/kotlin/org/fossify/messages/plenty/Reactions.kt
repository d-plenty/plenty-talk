package org.fossify.messages.plenty

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import org.fossify.messages.models.Message

/**
 * Reactions that arrive as plain texts. iPhones and Google Messages send a reaction to someone without RCS as a
 * text like `Loved “see you soon”` or `Reacted 😂 to “see you soon”`. Plenty Talk can't send or receive RCS (Google
 * keeps it to Google Messages), so it does the next best thing: it puts the emoji on the message the reaction is
 * about, and hides the extra text. If it can't find that message, the text stays as it came.
 */
object Reactions {
    private const val QUOTE = "[\"“”„«»'‘’]"
    private val WORDS = mapOf(
        "loved" to "❤️", "liked" to "👍", "disliked" to "👎", "laughed at" to "😂",
        "emphasized" to "‼️", "emphasised" to "‼️", "questioned" to "❓",
    )
    private val TAPBACK = Regex("^(Loved|Liked|Disliked|Laughed at|Emphasi[sz]ed|Questioned)\\s+$QUOTE(.+?)$QUOTE?\\s*$", RegexOption.DOT_MATCHES_ALL)
    private val REACTED = Regex("^Reacted\\s+(\\S{1,16})\\s+to\\s+$QUOTE(.+?)$QUOTE?\\s*$", RegexOption.DOT_MATCHES_ALL)
    private val REMOVED = Regex("^Removed an? .{1,40}? from\\s+$QUOTE(.+?)$QUOTE?\\s*$", RegexOption.DOT_MATCHES_ALL)

    /** A reaction: the emoji, and the start of the text it's about (cut where the other phone cut it). */
    class Parsed(val emoji: String?, val about: String)

    fun parse(body: String?): Parsed? {
        val b = body?.trim() ?: return null
        if (b.length > 1200) return null
        TAPBACK.find(b)?.let { m -> return Parsed(WORDS[m.groupValues[1].lowercase()] ?: "👍", clean(m.groupValues[2])) }
        REACTED.find(b)?.let { m -> return Parsed(m.groupValues[1], clean(m.groupValues[2])) }
        REMOVED.find(b)?.let { m -> return Parsed(null, clean(m.groupValues[1])) }
        return null
    }

    private fun clean(about: String) = about.trim().trimEnd('…').removeSuffix("...").trim()

    /** What [collect] found: emojis by the message they're about, and the reaction texts to leave out. */
    class Found(val onMessage: Map<Long, List<String>>, val hidden: Set<Long>)

    /** Works through a conversation (oldest first) and matches each reaction to the latest earlier message it quotes. */
    fun collect(messages: List<Message>): Found {
        val on = LinkedHashMap<Long, MutableList<String>>()
        val hidden = HashSet<Long>()
        messages.forEachIndexed { i, m ->
            val r = parse(m.body) ?: return@forEachIndexed
            if (r.about.length < 2) return@forEachIndexed
            val target = (i - 1 downTo 0).asSequence().map { messages[it] }
                .firstOrNull { other -> other.id !in hidden && parse(other.body) == null && matches(other.body, r.about) } ?: return@forEachIndexed
            val list = on.getOrPut(target.id) { ArrayList() }
            if (r.emoji == null) list.clear() else list.add(r.emoji)
            hidden.add(m.id)
        }
        return Found(on.filterValues { it.isNotEmpty() }, hidden)
    }

    private fun norm(s: String) = s.replace(Regex("\\s+"), " ").replace(Regex(QUOTE), "").trim()

    private fun matches(body: String, about: String): Boolean {
        val b = norm(body)
        val a = norm(about)
        return a.isNotEmpty() && (b == a || (a.length >= 8 && b.startsWith(a)))
    }

    /** The message's words with its reactions underneath, a little smaller. */
    fun withReactions(body: String, emojis: List<String>?): CharSequence {
        if (emojis.isNullOrEmpty()) return body
        val counted = emojis.groupingBy { it }.eachCount().entries.joinToString("  ") { (e, n) -> if (n > 1) "$e $n" else e }
        val out = SpannableStringBuilder(body).append("\n")
        val start = out.length
        out.append(counted)
        out.setSpan(RelativeSizeSpan(0.85f), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }
}
