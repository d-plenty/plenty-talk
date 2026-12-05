package org.plentysoftware.talk

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import org.plentysoftware.connect.Connect
import kotlinx.serialization.json.Json
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.ContactsHelper
import org.fossify.commons.helpers.PERMISSION_READ_CALL_LOG
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.PERMISSION_READ_SMS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.contacts.Contact
import org.fossify.contacts.helpers.VcfExporter
import org.plentysoftware.talk.texting.Texting
import org.fossify.phone.helpers.RecentsHelper
import org.fossify.phone.models.RecentCall
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Plenty Talk's backups: one .zip holding contacts.vcf, calls.json and texts.json, the same files the
 * Export buttons in Your data make, so each can be put back with the matching Import button.
 *
 * Saved to a folder you pick (on the phone, or a cloud folder such as Nextcloud, through Android's file
 * picker) and, if you like, to Plenty Connect, which keeps the last 10 from each phone.
 */
object TalkBackup {
    private const val KEEP = 10
    private const val DAY = 24 * 60 * 60 * 1000L
    private val running = AtomicBoolean(false)

    private fun prefs(context: Context) = context.getSharedPreferences("plenty_talk_backup", Context.MODE_PRIVATE)

    fun folder(context: Context): Uri? = prefs(context).getString("folder", null)?.let(Uri::parse)
    fun setFolder(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: Exception) {
        }
        prefs(context).edit().putString("folder", uri.toString()).apply()
    }

    fun folderName(context: Context): String? = folder(context)?.let { DocumentFile.fromTreeUri(context, it)?.name }

    fun toServer(context: Context) = prefs(context).getBoolean("server", true)
    fun setToServer(context: Context, on: Boolean) = prefs(context).edit().putBoolean("server", on).apply()

    fun daily(context: Context) = prefs(context).getBoolean("daily", false)
    fun setDaily(context: Context, on: Boolean) = prefs(context).edit().putBoolean("daily", on).apply()

    fun last(context: Context) = prefs(context).getLong("last", 0)
    fun lastProblem(context: Context): String? = prefs(context).getString("problem", null)

    /** Daily backups happen when Plenty Talk is opened and the last one is over a day old. */
    fun maybeDaily(context: Context) {
        if (daily(context) && System.currentTimeMillis() - last(context) > DAY && (folder(context) != null || canUseServer(context))) {
            backUp(context, null)
        }
    }

    private fun canUseServer(context: Context) = toServer(context) && Connect.client(context).isJoined

    /** Makes a backup now, in the background. [done] gets a problem to show, or null. */
    fun backUp(context: Context, done: ((String?) -> Unit)?) {
        val app = context.applicationContext
        if (!running.compareAndSet(false, true)) {
            done?.invoke(null)
            return
        }
        ensureBackgroundThread {
            val problem = try {
                val bytes = make(app)
                val name = org.plentysoftware.connect.Connect.appKey(app).let { "plenty-$it-" } + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".zip"
                var saved = false
                folder(app)?.let { tree ->
                    saveToFolder(app, tree, name, bytes)
                    saved = true
                }
                if (canUseServer(app)) {
                    Connect.client(app).upload("/api/v1/backups?app=" + org.plentysoftware.connect.Connect.appKey(app) + "&name=" + Uri.encode(name), bytes, "application/zip")
                    saved = true
                }
                if (!saved) app.getString(org.fossify.phone.R.string.tb_nowhere) else null
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            } finally {
                running.set(false)
            }
            prefs(app).edit().putString("problem", problem).apply {
                if (problem == null) putLong("last", System.currentTimeMillis())
            }.apply()
            done?.invoke(problem)
        }
    }

    fun make(context: Context): ByteArray = ByteArrayOutputStream().also { writeTo(context, it) }.toByteArray()

    /** The backup .zip written straight to [out] (Export everything: never the whole zip in memory). */
    /** Every part this flavour has. */
    val ALL_PARTS get() = listOfNotNull(TalkData.CONTACTS, if (Flavour.calls) TalkData.CALLS else null, if (Texting.available) TalkData.TEXTS else null).toSet()

    fun writeTo(context: Context, out: java.io.OutputStream, parts: Set<String> = ALL_PARTS) {
        ZipOutputStream(out).use { zip ->
            if (TalkData.CONTACTS in parts && context.hasPermission(PERMISSION_READ_CONTACTS)) {
                zip.putNextEntry(ZipEntry("contacts.vcf"))
                zip.write(contactsVcf(context))
                zip.closeEntry()
            }
            if (TalkData.CALLS in parts && Flavour.calls && context.hasPermission(PERMISSION_READ_CALL_LOG)) {
                zip.putNextEntry(ZipEntry("calls.json"))
                zip.write(Json.encodeToString(calls(context)).toByteArray())
                zip.closeEntry()
            }
            val texts = if (TalkData.TEXTS in parts && Texting.available && context.hasPermission(PERMISSION_READ_SMS)) Texting.backupTexts(context) else null
            if (texts != null) {
                zip.putNextEntry(ZipEntry("texts.json"))
                zip.write(texts)
                zip.closeEntry()
            }
        }
    }

    private fun contactsVcf(context: Context): ByteArray {
        var contacts: ArrayList<Contact> = ArrayList()
        val got = CountDownLatch(1)
        ContactsHelper(context).getContacts(getAll = true, showOnlyContactsWithNumbers = false) {
            contacts = it
            got.countDown()
        }
        got.await(2, TimeUnit.MINUTES)
        val out = ByteArrayOutputStream()
        if (contacts.isNotEmpty()) {
            val done = CountDownLatch(1)
            VcfExporter().exportContacts(context, out, contacts, showExportingToast = false) { done.countDown() }
            done.await(2, TimeUnit.MINUTES)
        }
        return out.toByteArray()
    }

    private fun calls(context: Context): List<RecentCall> {
        var calls: List<RecentCall> = emptyList()
        val got = CountDownLatch(1)
        RecentsHelper(context).getRecentCalls(queryLimit = Int.MAX_VALUE) {
            calls = it
            got.countDown()
        }
        got.await(2, TimeUnit.MINUTES)
        return calls
    }


    private fun saveToFolder(context: Context, tree: Uri, name: String, bytes: ByteArray) {
        val dir = DocumentFile.fromTreeUri(context, tree) ?: throw IllegalStateException(context.getString(org.fossify.phone.R.string.tb_folder_gone))
        // locked with the backup password, if one is set (Backups, Password for backups)
        val (out, outName) = org.plentysoftware.share.PlentyBackupLock.apply(context, bytes, name)
        val file = dir.createFile(if (outName != name) "application/octet-stream" else "application/zip", outName) ?: throw IllegalStateException(context.getString(org.fossify.phone.R.string.tb_folder_gone))
        context.contentResolver.openOutputStream(file.uri)!!.use { it.write(out) }
        // keep the newest few
        dir.listFiles()
            .filter { it.name?.startsWith("plenty-" + org.plentysoftware.connect.Connect.appKey(context) + "-") == true && (it.name?.endsWith(".zip") == true || it.name?.endsWith(".zip" + org.plentysoftware.share.PlentyProtect.SUFFIX) == true) }
            .sortedByDescending { it.name }
            .drop(KEEP)
            .forEach {
                try {
                    DocumentsContract.deleteDocument(context.contentResolver, it.uri)
                } catch (_: Exception) {
                }
            }
    }
}
