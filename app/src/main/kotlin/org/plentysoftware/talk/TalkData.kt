package org.plentysoftware.talk

import android.content.Context
import android.content.Intent
import org.plentysoftware.share.PlentyDataSource
import org.plentysoftware.share.PlentyExport
import org.plentysoftware.talk.settings.TalkSettingsActivity
import org.plentysoftware.talk.texting.Texting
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

    /** The kinds of data, each its own tick box in Your data (and the file names inside a backup). */
    const val CALLS = "calls"
    const val TEXTS = "texts"
    const val CONTACTS = "contacts"
    private val FILE_OF = mapOf(CALLS to "calls.json", TEXTS to "texts.json", CONTACTS to "contacts.vcf")

    override fun parts(context: Context): List<Pair<String, String>> = listOfNotNull(
        if (Flavour.calls) CALLS to context.getString(R.string.ts_calls_data_label) else null,
        if (Texting.available) TEXTS to context.getString(R.string.ts_messages_data_label) else null,
        CONTACTS to context.getString(R.string.ts_contacts_data_label),
    )

    override fun export(context: Context, parts: Set<String>): PlentyExport {
        val name = "plenty-${Flavour.NAME}-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".zip"
        val file = org.plentysoftware.share.PlentyFiles.temp(context, ".zip")
        file.outputStream().use { TalkBackup.writeTo(context, it, parts) }
        return PlentyExport(name, "application/zip", file)
    }

    override fun importFile(context: Context, file: File, name: String?, parts: Set<String>): String? =
        bring(context, name, parts.mapNotNull { FILE_OF[it] }.toSet()) { file.inputStream() }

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
        val file = org.plentysoftware.share.PlentyFiles.temp(context, ".zip")
        file.outputStream().use { TalkBackup.writeTo(context, it) }
        return PlentyExport(name, "application/zip", file)
    }

    override fun import(context: Context, bytes: ByteArray, name: String?): String? =
        bring(context, name) { bytes.inputStream() }

    /** Any size: read from the shared code's copy a piece at a time. */
    override fun importFile(context: Context, file: File, name: String?): String? =
        bring(context, name) { file.inputStream() }

    private fun bring(context: Context, name: String?, wanted: Set<String> = FILE_OF.values.toSet(), open: () -> java.io.InputStream): String? {
        val dir = File(context.cacheDir, IMPORT_DIR).apply { deleteRecursively(); mkdirs() }
        val head = open().use { input -> ByteArray(256).let { b -> b.copyOf(input.read(b).coerceAtLeast(0)) } }
        val isZip = head.size > 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte()
        val parts = ArrayList<File>()
        if (isZip) {
            ZipInputStream(open()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val n = entry.name.substringAfterLast('/')
                    if (n in wanted) {
                        val f = org.plentysoftware.security.PlentyZip.target(dir, n) ?: continue
                        copy(context, zip, f)
                        parts.add(f)
                    }
                }
            }
        } else {
            val text = head.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
            val n = when {
                text.startsWith("BEGIN:VCARD") -> "contacts.vcf"
                name?.contains("call", true) == true -> "calls.json"
                text.startsWith("[") || text.startsWith("<") -> "texts.json"
                else -> null
            } ?: throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
            val f = File(dir, n)
            open().use { copy(context, it, f) }
            parts.add(f)
        }
        if (parts.isEmpty()) throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
        context.startActivity(
            Intent(context, TalkSettingsActivity::class.java)
                .putExtra(TalkSettingsActivity.EXTRA_IMPORT, parts.map { it.absolutePath }.toTypedArray())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return null
    }

    /** One part to [to], a piece at a time, up to [MAX_PART]. */
    private fun copy(context: Context, input: java.io.InputStream, to: File) {
        to.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                total += r
                if (total > MAX_PART) throw IllegalArgumentException(context.getString(R.string.talk_import_unknown))
                out.write(buf, 0, r)
            }
        }
    }

    override fun importText(context: Context, text: String): String? {
        if (!text.trimStart().startsWith("BEGIN:VCARD")) return null
        import(context, text.toByteArray(), "contact.vcf")
        return null
    }
}
