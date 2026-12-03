package org.plentysoftware.talk

import android.content.Context
import org.plentysoftware.share.ShareSheet
import org.plentysoftware.share.Sharing
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Sharing contact groups. Every contact is on your account (backed up to Plenty Connect, private to you). Share a
 * group (a Family group, a group just for you and Sarah) with the household or some people, each able to edit or
 * only view, and its contacts are shared that way. A group kept on this phone only keeps its contacts off the
 * server. A contact in more than one shared group is shared with everyone those groups are.
 */
object ContactGroups {
    private const val PREFS = "plenty_contact_groups"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun shares(c: Context): MutableMap<String, String> {
        val o = try {
            JSONObject(prefs(c).getString("shares", "{}")!!)
        } catch (_: Exception) {
            JSONObject()
        }
        return o.keys().asSequence().associateWith { o.getString(it) }.toMutableMap()
    }

    private fun local(c: Context): MutableSet<String> = prefs(c).getStringSet("local", emptySet())!!.toMutableSet()

    fun shareOf(c: Context, group: String) = shares(c)[group] ?: Sharing.PRIVATE
    fun isLocal(c: Context, group: String) = group in local(c)

    fun placeOf(c: Context, group: String) = when {
        isLocal(c, group) -> ShareSheet.Place.DEVICE
        Sharing.isShared(shareOf(c, group)) -> ShareSheet.Place.FAMILY
        else -> ShareSheet.Place.ACCOUNT
    }

    fun set(c: Context, group: String, share: String, place: ShareSheet.Place) {
        val s = shares(c)
        val l = local(c)
        if (place == ShareSheet.Place.DEVICE) l.add(group) else l.remove(group)
        if (place == ShareSheet.Place.FAMILY && Sharing.isShared(share)) s[group] = share else s.remove(group)
        prefs(c).edit().putString("shares", JSONObject(s as Map<*, *>).toString()).putStringSet("local", l).apply()
    }

    /** The groups you've shared (by name). */
    fun shared(c: Context): List<String> = shares(c).filter { Sharing.isShared(it.value) }.keys.toList()

    /** A group's record id on the server (the phone's own part). */
    fun idOf(group: String) = "G" + MessageDigest.getInstance("SHA-256").digest(group.toByteArray()).take(12).joinToString("") { "%02x".format(it) }

    /** A contact in these groups: shared with everyone any of them is (each person's best right). */
    fun shareFor(c: Context, groups: List<String>): String {
        val specs = groups.map { Sharing.parse(shareOf(c, it)) }.filter { it.isShared }
        if (specs.isEmpty()) return Sharing.PRIVATE
        if (specs.size == 1) return Sharing.format(specs[0])
        fun best(a: String?, b: String?) = if (a == Sharing.EDIT || b == Sharing.EDIT) Sharing.EDIT else a ?: b
        val house = specs.filter { it.kind == Sharing.Kind.HOUSEHOLD }
        val people = (Sharing.people(c).map { it.first } + specs.flatMap { it.rights.keys }).distinct()
        return if (house.isNotEmpty()) {
            val everyone = house.map { it.everyone }.reduce { a, b -> best(a, b)!! }
            val rights = people.associateWith { p -> specs.map { it.rightOf(p) }.fold(null as String?) { a, b -> best(a, b) } ?: everyone }
            Sharing.format(Sharing.Spec(Sharing.Kind.HOUSEHOLD, everyone, rights.filterValues { it != everyone }))
        } else {
            val rights = people.mapNotNull { p -> specs.map { it.rightOf(p) }.fold(null as String?) { a, b -> best(a, b) }?.let { p to it } }.toMap()
            Sharing.format(Sharing.Spec(Sharing.Kind.PEOPLE, Sharing.VIEW, rights))
        }
    }

    /** Left the server: your groups stay, shared with nobody. */
    fun forget(c: Context) {
        prefs(c).edit().putString("shares", "{}").apply()
    }
}
