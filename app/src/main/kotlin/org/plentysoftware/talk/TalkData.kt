package org.plentysoftware.talk

import android.content.Context
import android.content.Intent
import org.plentysoftware.share.PlentyDataSource
import org.plentysoftware.share.PlentyExport
import org.plentysoftware.talk.settings.TalkSettingsActivity
import org.fossify.phone.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Move your data for Plenty Talk, Phone, Messages and Contacts: everything is the same .zip as a backup
 * (contacts.vcf, calls.json, texts.json). Bringing one in opens the app's own import for each part, so you
 * still pick which account contacts go into.
 */
object TalkData : PlentyDataSource {
    override val appName get() = appLabel
    private var appLabel = "Plenty Talk"
    override val kind = "backup"

    /** Where a backup's parts are unpacked (in the app's own cache) before each is brought in. */
    const val IMPORT_DIR = "plenty-import"

    /** The most one part of a backup can be (a bigger one isn't a Plenty Talk backup, and would run out of memory). */
    private const val MAX_PART = 256L * 1024 * 1024

    fun register(context: Context) {
        appLabel = context.getString(R.string.app_launcher_name)
        org.plentysoftware.share.PlentyData.app = this
    }

    override fun export(context: Context): PlentyExport {
        val name = "plenty-${Flavour.NAME}-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".zip"
        return PlentyExport(name, "application/zip", TalkBackup.make(context))
    }

    override fun import(context: Context, bytes: ByteArray, name: String?): String? {
        val dir = File(context.cacheDir, IMPORT_DIR).apply { deleteRecursively(); mkdirs() }
        val isZip = bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val parts = ArrayList<File>()
        if (isZip) {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val n = entry.name.substringAfterLast('/')
                    if (n in setOf("contacts.vcf", "calls.json", "texts.json")) {
                        val f = File(dir, n)
                        f.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val r = zip.read(buf)
                                if (r < 0) break
                                total += r
                                if (total > MAX_PART) throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
                                out.write(buf, 0, r)
                            }
                        }
                        parts.add(f)
                    }
                }
            }
        } else {
            val text = bytes.toString(Charsets.UTF_8).trimStart()
            val n = when {
                text.startsWith("BEGIN:VCARD") -> "contacts.vcf"
                name?.contains("call", true) == true -> "calls.json"
                text.startsWith("[") || text.startsWith("<") -> "texts.json"
                else -> null
            } ?: throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
            parts.add(File(dir, n).apply { writeBytes(bytes) })
        }
        if (parts.isEmpty()) throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
        context.startActivity(
            Intent(context, TalkSettingsActivity::class.java)
                .putExtra(TalkSettingsActivity.EXTRA_IMPORT, parts.map { it.absolutePath }.toTypedArray())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return null
    }

    override fun importText(context: Context, text: String): String? {
        if (!text.trimStart().startsWith("BEGIN:VCARD")) return null
        import(context, text.toByteArray(), "contact.vcf")
        return null
    }
}
