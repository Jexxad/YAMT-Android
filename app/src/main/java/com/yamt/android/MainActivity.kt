package com.yamt.android

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.os.Build
import android.os.Bundle
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity(), NfcAdapter.ReaderCallback {
    private var nfc: NfcAdapter? = null
    private var dump: ByteArray? = null
    private lateinit var status: TextView
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfc = NfcAdapter.getDefaultAdapter(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        status = TextView(this).apply { textSize = 18f; setPadding(0, pad, 0, pad) }
        log = TextView(this).apply { setTextIsSelectable(true); typeface = android.graphics.Typeface.MONOSPACE }
        val select = Button(this).apply {
            text = "Select dump"
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }, PICK)
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Android 15 draws edge-to-edge, so keep content clear of the status/nav bars.
            setOnApplyWindowInsetsListener { v, i ->
                v.setPadding(pad, pad + i.systemWindowInsetTop, pad, pad + i.systemWindowInsetBottom); i
            }
            addView(select); addView(status)
            addView(ScrollView(this@MainActivity).apply { addView(log) })
        })
        status.text = when {
            nfc == null -> "This phone has no NFC."
            else -> "Step 1: tap Select dump, or press SEND TO PHONE in YAMT on your PC (same Wi-Fi)."
        }
    }

    // ---------- PC link: UDP "YAMT?" discovery + TCP "<name>\n" + 1024-byte dump, progress lines sent back ----------
    private var udp: DatagramSocket? = null
    private var server: ServerSocket? = null
    @Volatile private var pc: Socket? = null
    private val pcOut = Executors.newSingleThreadExecutor()

    private fun startLink() {
        thread {
            runCatching {
                DatagramSocket(PORT).also { udp = it }.use { s ->
                    val buf = ByteArray(64)
                    while (true) {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        if (String(p.data, 0, p.length) != "YAMT?") continue
                        val r = "YAMT! ${Build.MODEL}".toByteArray()
                        s.send(DatagramPacket(r, r.size, p.address, p.port))
                    }
                }
            }
        }
        thread {
            runCatching {
                ServerSocket(PORT).also { server = it }.use { ss ->
                    while (true) {
                        val c = ss.accept()
                        runCatching { receive(c) }.onFailure { c.close() }
                    }
                }
            }
        }
    }

    private fun stopLink() {
        udp?.close(); server?.close()
        finishPc()
    }

    private fun receive(c: Socket) {
        c.soTimeout = 10_000
        val inp = DataInputStream(c.getInputStream())
        val name = ByteArrayOutputStream().apply {
            while (true) { val b = inp.read(); if (b == -1 || b == '\n'.code) break; if (size() < 256) write(b) }
        }.toString("UTF-8")
        val bytes = ByteArray(Skylander.DUMP_SIZE).also { inp.readFully(it) }
        c.soTimeout = 0
        pc?.close()
        pc = c
        dump = bytes
        runOnUiThread { log.text = "" }
        ui("Loaded $name from PC. Hold a card to the back of the phone.")
    }

    private fun sendToPc(msg: String) {
        val s = pc ?: return
        pcOut.execute { runCatching { s.getOutputStream().write((msg + "\n").toByteArray()) } }
    }

    private fun finishPc() {
        val s = pc ?: return
        pc = null
        pcOut.execute { runCatching { s.close() } }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (requestCode != PICK || resultCode != RESULT_OK) return
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.size != Skylander.DUMP_SIZE) {
            status.text = "Invalid dump: must be exactly 1024 bytes (got ${bytes?.size ?: 0})."
            dump = null
            return
        }
        dump = bytes
        status.text = "Loaded ${name(uri)}. Step 2: hold a card to the back of the phone."
        log.text = ""
    }

    private fun name(uri: Uri) = contentResolver.query(uri, null, null, null, null)?.use {
        if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
    } ?: uri.lastPathSegment

    override fun onResume() {
        super.onResume()
        nfc?.enableReaderMode(this, this,
            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS, null)
        startLink()
    }

    override fun onPause() {
        super.onPause()
        nfc?.disableReaderMode(this)
        stopLink()
    }

    // Runs on an NFC binder thread, so blocking IO is fine here.
    override fun onTagDiscovered(tag: Tag) {
        val d = dump ?: return ui("Select a dump first.")
        val mfc = MifareClassic.get(tag)
            ?: return ui("Not a MIFARE Classic card, or this phone's NFC chip can't talk MIFARE Classic (needs an NXP chip).")
        ui("Writing… keep the card still.")
        try {
            mfc.use { write(it, tag.id, d) }
        } catch (e: Exception) {
            line("Error: ${e.message ?: e.javaClass.simpleName}")
            ui("Write failed. Card moved or not supported. See log.")
        } finally {
            finishPc()
        }
    }

    private fun write(mfc: MifareClassic, uid: ByteArray, dump: ByteArray) {
        mfc.connect()
        if (uid.size != 4) return ui("Card has a ${uid.size}-byte UID. Use a 4-byte UID MIFARE S50 1K card.")
        fun auth(s: Int) = mfc.authenticateSectorWithKeyA(s, Skylander.FACTORY_KEY) ||
            mfc.authenticateSectorWithKeyA(s, Skylander.keyA(s, uid))
        fun acs(s: Int) = mfc.readBlock(s * 4 + 3).copyOfRange(6, 10)

        line("UID: ${hex(uid)}")
        if (!auth(0)) return ui("Sector 0 uses an unknown key. Use another card.")
        val block0 = mfc.readBlock(0)
        val sector0Unlocked = acs(0).contentEquals(Skylander.UNLOCKED_ACS)
        line("Sector 0: ${if (sector0Unlocked) "unlocked" else "locked"}")

        var writeBlock0 = false
        val data = when {
            block0.contentEquals(dump.copyOf(16)) -> Skylander.fromDump(dump)
            !sector0Unlocked -> return ui("Sector 0 is locked and the UID differs from the dump. Use another card.")
            !Skylander.hasSignature(dump) -> Skylander.fromScratch(block0, dump)
            else -> {
                // Imaginators must keep their UID, so the card must be a Gen2 CUID (writable block 0).
                try {
                    mfc.writeBlock(0, block0)
                } catch (e: Exception) {
                    return ui("Imaginators need a Gen2 CUID card. This card's UID can't be changed.")
                }
                if (!auth(1) || !acs(1).contentEquals(Skylander.UNLOCKED_ACS))
                    return ui("This Gen2 card was already used. Imaginators need an unused Gen2 card.")
                writeBlock0 = true
                Skylander.fromDump(dump)
            }
        }

        for (s in 0 until 16) {
            if (!auth(s)) return ui("Sector $s: authentication failed. Card may hold another game's keys.")
            val unlocked = if (s == 0) sector0Unlocked else acs(s).contentEquals(Skylander.UNLOCKED_ACS)
            if (s == 0 && !unlocked) { line("Sector 0 skipped (locked, same toy)."); continue }
            for (b in (if (s == 0) 1 else 0)..3) {
                if (b == 3 && !unlocked) continue // trailer is read-only once written; keys already match
                mfc.writeBlock(s * 4 + b, data.copyOfRange((s * 4 + b) * 16, (s * 4 + b + 1) * 16))
            }
            line("Sector $s written.")
        }

        if (writeBlock0) {
            // Sector 0's key A is UID-independent, so this still authenticates after re-keying.
            if (!auth(0)) return ui("Sector 0 re-auth failed before writing UID.")
            mfc.writeBlock(0, data.copyOf(16))
            line("Block 0 (UID) written: ${hex(data.copyOf(4))}")
        }
        ui("Done. Toy written. Tap another card to write again.")
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02X".format(it) }
    private fun ui(msg: String) { sendToPc(msg); runOnUiThread { status.text = msg } }
    private fun line(msg: String) { sendToPc(msg); runOnUiThread { log.append(msg + "\n") } }

    companion object {
        private const val PICK = 1
        private const val PORT = 8732
    }
}
