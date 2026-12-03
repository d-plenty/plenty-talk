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

    fun register(context: Context) {
        appLabel = context.getString(R.string.app_launcher_name)
        org.plentysoftware.share.PlentyData.app = this
    }

    override fun export(context: Context): PlentyExport {
        val name = "plenty-${Flavour.NAME}-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".zip"
        return PlentyExport(name, "application/zip", TalkBackup.make(context))
    }

    override fun import(context: Context, bytes: ByteArray, name: String?): String? {
        val dir = File(context.cacheDir, "plenty-import").apply { deleteRecursively(); mkdirs() }
        val isZip = bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val parts = ArrayList<File>()
        if (isZip) {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val n = entry.name.substringAfterLast('/')
                    if (n in setOf("contacts.vcf", "calls.json", "texts.json")) {
                        parts.add(File(dir, n).apply { writeBytes(zip.readBytes()) })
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
