package org.plentysoftware.talk.calls

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.VoicemailContract
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.plentysoftware.settings.SettingsPage
import org.plentysoftware.settings.SettingsRow
import org.plentysoftware.settings.SettingsSection
import org.plentysoftware.ui.PlentyChoice
import org.plentysoftware.ui.PlentyDialogs
import org.plentysoftware.ui.choose
import java.io.File

/**
 * Voicemail (6 Dec 2026): call it, see its number, open the carrier's voicemail settings, and, where the carrier
 * sends visual voicemail through Android, list each message to play, read (the carrier's words, or transcribed on
 * this phone with nothing sent anywhere), call back or delete.
 *
 * Recording calls isn't here: since Android 10 only apps built into the phone can hear the other person on a call.
 */
object Voicemail {
    const val PAGE = "voicemail"

    class Message(val id: Long, val number: String, val date: Long, val duration: Long, val transcript: String?, val hasAudio: Boolean, val read: Boolean)

    private var cached: List<Message>? = null
    private var player: android.media.MediaPlayer? = null
    private val transcripts = HashMap<Long, String>()

    private fun prefs(context: Context) = context.getSharedPreferences("plenty_voicemail", Context.MODE_PRIVATE)

    @SuppressLint("MissingPermission")
    fun number(context: Context): String? = try {
        (context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager).voiceMailNumber?.ifBlank { null }
    } catch (_: Exception) {
        null
    }

    /** Visual voicemails Android holds for this phone app (none if the carrier doesn't send them). */
    fun messages(context: Context): List<Message> = try {
        context.contentResolver.query(
            VoicemailContract.Voicemails.CONTENT_URI,
            arrayOf(
                VoicemailContract.Voicemails._ID, VoicemailContract.Voicemails.NUMBER, VoicemailContract.Voicemails.DATE,
                VoicemailContract.Voicemails.DURATION, VoicemailContract.Voicemails.TRANSCRIPTION,
                VoicemailContract.Voicemails.HAS_CONTENT, VoicemailContract.Voicemails.IS_READ,
            ),
            "${VoicemailContract.Voicemails.DELETED} = 0", null, "${VoicemailContract.Voicemails.DATE} DESC"
        )?.use { c ->
            val out = ArrayList<Message>()
            while (c.moveToNext()) {
                out.add(Message(c.getLong(0), c.getString(1).orEmpty(), c.getLong(2), c.getLong(3), c.getString(4)?.ifBlank { null }, c.getInt(5) == 1, c.getInt(6) == 1))
            }
            out
        }.orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    fun call(activity: Activity) {
        try {
            val tm = activity.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
            @SuppressLint("MissingPermission")
            tm.placeCall(Uri.fromParts("voicemail", "", null), null)
        } catch (_: Exception) {
            try {
                activity.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("voicemail", "", null)))
            } catch (_: Exception) {
                activity.toast(org.fossify.commons.R.string.no_app_found)
            }
        }
    }

    fun page(activity: SimpleActivity, redraw: () -> Unit): SettingsPage {
        val s = { id: Int -> activity.getString(id) }
        val list = cached ?: emptyList<Message>().also {
            ensureBackgroundThread {
                val found = messages(activity)
                activity.runOnUiThread {
                    cached = found
                    if (!activity.isDestroyed) redraw()
                }
            }
        }
        val fmt = { t: Long -> org.plentysoftware.ui.PlentyUi.ago(activity, t).toString() }
        return SettingsPage(
            PAGE, s(R.string.ts_voicemail), org.fossify.commons.R.drawable.plenty_ic_call, s(R.string.ts_voicemail_desc), listOf(
                SettingsSection(
                    null, listOf(
                        SettingsRow.Action(s(R.string.ts_voicemail_call), value = { number(activity) }, icon = org.fossify.commons.R.drawable.plenty_ic_call) { call(it) },
                        SettingsRow.Action(s(R.string.ts_voicemail_settings), s(R.string.ts_voicemail_settings_info)) { a ->
                            try {
                                a.startActivity(Intent(android.telephony.TelephonyManager.ACTION_CONFIGURE_VOICEMAIL))
                            } catch (_: Exception) {
                                try {
                                    a.startActivity(Intent(android.telecom.TelecomManager.ACTION_SHOW_CALL_SETTINGS))
                                } catch (_: Exception) {
                                    a.toast(org.fossify.commons.R.string.no_app_found)
                                }
                            }
                        },
                    )
                ),
                SettingsSection(
                    s(R.string.ts_voicemail_visual), list.map { m ->
                        val words = m.transcript ?: transcripts[m.id] ?: prefs(activity).getString(m.id.toString(), null)
                        SettingsRow.Action(
                            (if (m.read) "" else "● ") + m.number.ifEmpty { s(R.string.ts_voicemail_unknown) } + (words?.let { "\n“${it.take(120)}”" } ?: ""),
                            value = { fmt(m.date) },
                        ) { a -> open(a, m, redraw) }
                    }.ifEmpty { listOf(SettingsRow.Note(s(R.string.ts_voicemail_none))) }
                ),
                SettingsSection(null, listOf(SettingsRow.Note(s(R.string.ts_no_recording)))),
            )
        )
    }

    private fun open(activity: Activity, m: Message, redraw: () -> Unit) {
        val s = { id: Int -> activity.getString(id) }
        val uri = ContentUris.withAppendedId(VoicemailContract.Voicemails.CONTENT_URI, m.id)
        val words = m.transcript ?: transcripts[m.id] ?: prefs(activity).getString(m.id.toString(), null)
        val choices = listOfNotNull(
            PlentyChoice(s(R.string.ts_voicemail_play)) { play(activity, m, uri) },
            if (words == null) PlentyChoice(s(R.string.ts_voicemail_transcribe), s(R.string.ts_voicemail_transcribe_info)) { transcribe(activity, m, uri, redraw) } else null,
            if (m.number.isNotEmpty()) PlentyChoice(s(R.string.ts_voicemail_call_back)) {
                try {
                    activity.startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", m.number, null)).setPackage(activity.packageName))
                } catch (_: Exception) {
                }
            } else null,
            PlentyChoice(s(org.fossify.commons.R.string.delete), danger = true) {
                ensureBackgroundThread {
                    try {
                        // marked deleted, so the carrier's copy goes too the next time Android syncs it
                        activity.contentResolver.update(uri, android.content.ContentValues().apply { put(VoicemailContract.Voicemails.DELETED, 1) }, null, null)
                    } catch (_: Exception) {
                    }
                    cached = null
                    activity.runOnUiThread { redraw() }
                }
            },
        )
        PlentyDialogs.choose(activity, m.number.ifEmpty { s(R.string.ts_voicemail_unknown) }, words, choices)
        if (!m.read) ensureBackgroundThread {
            try {
                activity.contentResolver.update(uri, android.content.ContentValues().apply { put(VoicemailContract.Voicemails.IS_READ, 1) }, null, null)
            } catch (_: Exception) {
            }
        }
    }

    private fun play(activity: Activity, m: Message, uri: Uri) {
        if (!m.hasAudio) {
            // the message isn't on the phone yet: ask the carrier's voicemail app to fetch it
            try {
                activity.sendBroadcast(Intent(VoicemailContract.ACTION_FETCH_VOICEMAIL, uri))
            } catch (_: Exception) {
            }
            activity.toast(R.string.ts_voicemail_fetching)
            return
        }
        try {
            player?.release()
            player = android.media.MediaPlayer().apply {
                setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build())
                setDataSource(activity, uri)
                setOnCompletionListener { it.release(); if (player == it) player = null }
                prepare()
                start()
            }
            PlentyDialogs.show(activity, m.number, activity.getString(R.string.ts_voicemail_playing), activity.getString(R.string.ts_voicemail_stop), {
                player?.release()
                player = null
            })
        } catch (_: Exception) {
            activity.toast(R.string.ts_voicemail_cant_play)
        }
    }

    /**
     * Turns a voicemail into words on this phone (Android 13 and later, with an on-device speech engine): the audio is
     * decoded here and handed to the phone's own recogniser. Nothing goes over the internet.
     */
    private fun transcribe(activity: Activity, m: Message, uri: Uri, redraw: () -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || !android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(activity)) {
            PlentyDialogs.show(activity, activity.getString(R.string.ts_voicemail_transcribe), activity.getString(R.string.ts_voicemail_no_engine), activity.getString(org.fossify.commons.R.string.ok), {})
            return
        }
        if (!m.hasAudio) return play(activity, m, uri)
        activity.toast(R.string.ts_voicemail_transcribing)
        ensureBackgroundThread {
            val pcm = try {
                decodeToPcm(activity, uri)
            } catch (_: Exception) {
                null
            }
            activity.runOnUiThread {
                if (pcm == null) return@runOnUiThread activity.toast(R.string.ts_voicemail_cant_play)
                recognise(activity, pcm.first, pcm.second) { text ->
                    pcm.first.delete()
                    if (text.isNullOrBlank()) {
                        activity.toast(R.string.ts_voicemail_no_words)
                    } else {
                        transcripts[m.id] = text
                        prefs(activity).edit().putString(m.id.toString(), text).apply()
                        redraw()
                        PlentyDialogs.show(activity, m.number, text, activity.getString(org.fossify.commons.R.string.ok), {})
                    }
                }
            }
        }
    }

    /** The voicemail as 16-bit mono PCM in a work file, and its sample rate. */
    private fun decodeToPcm(context: Context, uri: Uri): Pair<File, Int>? {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        val track = (0 until extractor.trackCount).firstOrNull { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()
        val out = File(context.cacheDir, "voicemail-${System.nanoTime()}.pcm")
        out.outputStream().buffered().use { file ->
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var guard = 0
            while (!outputDone && guard++ < 200_000) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = extractor.readSampleData(buf, 0)
                        if (n < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o >= 0) {
                    val buf = codec.getOutputBuffer(o)!!
                    val bytes = ByteArray(info.size)
                    buf.get(bytes)
                    // keep only the first channel
                    if (channels <= 1) file.write(bytes) else {
                        var p = 0
                        while (p + 1 < bytes.size) {
                            file.write(bytes[p].toInt()); file.write(bytes[p + 1].toInt())
                            p += 2 * channels
                        }
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                }
            }
        }
        codec.stop()
        codec.release()
        extractor.release()
        return out to rate
    }

    @android.annotation.TargetApi(33)
    private fun recognise(activity: Activity, pcm: File, rate: Int, done: (String?) -> Unit) {
        val recogniser = android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(activity)
        val fd = android.os.ParcelFileDescriptor.open(pcm, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        val words = StringBuilder()
        var finished = false
        fun finish(text: String?) {
            if (finished) return
            finished = true
            try { fd.close() } catch (_: Exception) {}
            recogniser.destroy()
            done(text)
        }
        recogniser.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onResults(results: android.os.Bundle?) {
                results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { words.append(it).append(' ') }
                finish(words.toString().trim())
            }
            override fun onSegmentResults(segmentResults: android.os.Bundle) {
                segmentResults.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { words.append(it).append(' ') }
            }
            override fun onEndOfSegmentedSession() = finish(words.toString().trim())
            override fun onError(error: Int) = finish(words.toString().trim().ifEmpty { null })
            override fun onReadyForSpeech(params: android.os.Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE, fd)
            .putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, rate)
            .putExtra(android.speech.RecognizerIntent.EXTRA_SEGMENTED_SESSION, android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE)
        try {
            recogniser.startListening(intent)
        } catch (_: Exception) {
            finish(null)
        }
    }
}
