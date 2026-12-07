package id.onga.kasir

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL

/**
 * Kasir Onga V.1 — aplikasi Android untuk Kasir Onga versi web.
 *
 * Fitur:
 * - WebView layar penuh (JavaScript + DOM storage aktif, supaya data & tema tersimpan)
 * - Tombol Cetak: mencetak halaman/struk lewat Android Print Framework
 *   (bisa memilih printer Bluetooth / WiFi yang terhubung ke HP)
 * - Bridge JavaScript: halaman web bisa memanggil window.OngaAndroid.print()
 * - Tautan WhatsApp / telepon / SMS dibuka di aplikasi aslinya
 * - Upload file (mis. impor produk) didukung
 * - Tombol Kembali menelusuri riwayat WebView dulu
 */
class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val uris: Array<Uri>? = when {
            result.resultCode != Activity.RESULT_OK -> null
            data?.clipData != null -> Array(data.clipData!!.itemCount) { i ->
                data.clipData!!.getItemAt(i).uri
            }
            data?.data != null -> arrayOf(data.data!!)
            else -> null
        }
        fileUploadCallback?.onReceiveValue(uris)
        fileUploadCallback = null
    }

    /* Sumber pemasangan aplikasi: "com.android.vending" berarti dipasang
       dari Google Play Store. Dipakai web untuk menyalakan mode Play
       (build -94): aplikasi dari Play hanya menampilkan status akun,
       tanpa harga/ajakan membeli/pembayaran luar. Sideload (APK GitHub)
       dan sumber lain menghasilkan false -> tampilan normal. */
    private fun isPlayStoreInstall(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                packageManager.getInstallSourceInfo(packageName).installingPackageName == "com.android.vending"
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(packageName) == "com.android.vending"
            }
        } catch (e: Exception) { false }
    }

    /** Dipanggil dari JavaScript di halaman web: window.OngaAndroid.print() */
    inner class PrintBridge(private val context: Context) {
        /** True bila aplikasi dipasang dari Google Play Store (mode Play, build -94). */
        @JavascriptInterface
        fun isPlayBuild(): Boolean = isPlayStoreInstall()

        @JavascriptInterface
        fun print() {
            (context as? Activity)?.runOnUiThread { printCurrentPage(58) }
        }

        /** Dipanggil dari JavaScript: window.OngaAndroid.printSized(58|80) — kertas struk termal. */
        @JavascriptInterface
        fun printSized(mm: Int) {
            (context as? Activity)?.runOnUiThread { printCurrentPage(if (mm == 80) 80 else 58) }
        }

        /** Daftar printer/perangkat Bluetooth yang SUDAH terpasang (bonded) di HP.
         *  Mengembalikan JSON [{name,address}], atau "PERM" (izin belum ada) / "OFF" (BT mati). */
        @JavascriptInterface
        fun btList(): String {
            if (Build.VERSION.SDK_INT >= 31 &&
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                (context as? Activity)?.runOnUiThread {
                    (context as? Activity)?.requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 771)
                }
                return "PERM"
            }
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return "[]"
            if (!adapter.isEnabled) return "OFF"
            val arr = JSONArray()
            try {
                for (d in adapter.bondedDevices) {
                    val o = JSONObject()
                    o.put("name", d.name ?: "Perangkat")
                    o.put("address", d.address)
                    arr.put(o)
                }
            } catch (e: SecurityException) { return "PERM" }
            return arr.toString()
        }

        /* ---- Pencarian printer Bluetooth di sekitar (discovery) ----
         * btScan() memulai pencarian; hasilnya dibaca berkala lewat btFound()
         * sampai "scanning" false. Perangkat yang belum terpasang bisa
         * dipasangkan lewat btPair(). */
        private val scanLock = Any()
        private val foundDevs = LinkedHashMap<String, JSONObject>()
        @Volatile private var scanning = false
        private var scanReceiver: BroadcastReceiver? = null

        private fun stopScanInternal() {
            try { BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery() } catch (e: Exception) { }
            val r = scanReceiver
            if (r != null) {
                try { context.unregisterReceiver(r) } catch (e: Exception) { }
                scanReceiver = null
            }
            scanning = false
        }

        @Suppress("DEPRECATION")
        private fun startScan(adapter: BluetoothAdapter) {
            stopScanInternal()
            synchronized(scanLock) {
                foundDevs.clear()
                try {
                    for (d in adapter.bondedDevices) {
                        val o = JSONObject()
                        o.put("name", d.name ?: "Perangkat")
                        o.put("address", d.address)
                        o.put("bonded", true)
                        foundDevs[d.address] = o
                    }
                } catch (e: SecurityException) { }
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) as? BluetoothDevice
                            if (dev != null) {
                                try {
                                    val name = dev.name
                                    if (!name.isNullOrBlank()) {
                                        synchronized(scanLock) {
                                            val wasBonded = foundDevs[dev.address]?.optBoolean("bonded") == true
                                            val o = JSONObject()
                                            o.put("name", name)
                                            o.put("address", dev.address)
                                            o.put("bonded", dev.bondState == BluetoothDevice.BOND_BONDED || wasBonded)
                                            foundDevs[dev.address] = o
                                        }
                                    }
                                } catch (e: SecurityException) { }
                            }
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            scanning = false
                            val r = scanReceiver
                            if (r != null) {
                                try { context.unregisterReceiver(r) } catch (e: Exception) { }
                                scanReceiver = null
                            }
                        }
                    }
                }
            }
            scanReceiver = receiver
            val filter = IntentFilter()
            filter.addAction(BluetoothDevice.ACTION_FOUND)
            filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            try { context.registerReceiver(receiver, filter) } catch (e: Exception) { }
            scanning = true
            try { adapter.startDiscovery() } catch (e: SecurityException) { scanning = false }
        }

        /** Mulai mencari perangkat Bluetooth di sekitar.
         *  "SCAN" = pencarian jalan; "PERM" = izin diminta; "OFF" = BT mati. */
        @JavascriptInterface
        fun btScan(): String {
            if (Build.VERSION.SDK_INT >= 31) {
                if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                    (context as? Activity)?.runOnUiThread {
                        (context as? Activity)?.requestPermissions(
                            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT), 772)
                    }
                    return "PERM"
                }
            } else if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                (context as? Activity)?.runOnUiThread {
                    (context as? Activity)?.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 772)
                }
                return "PERM"
            }
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return "OFF"
            if (!adapter.isEnabled) return "OFF"
            startScan(adapter)
            return "SCAN"
        }

        /** Hasil pencarian sejauh ini: {"scanning":bool,"devices":[{name,address,bonded}]} */
        @JavascriptInterface
        fun btFound(): String {
            val o = JSONObject()
            o.put("scanning", scanning)
            val arr = JSONArray()
            synchronized(scanLock) { for ((_, v) in foundDevs) arr.put(v) }
            o.put("devices", arr)
            return o.toString()
        }

        @JavascriptInterface
        fun btStopScan() { stopScanInternal() }

        /** Pasangkan (bonding) perangkat. "BONDED" / "PAIRING" / "PERM" / "OFF" / "ERR". */
        @JavascriptInterface
        fun btPair(address: String): String {
            if (Build.VERSION.SDK_INT >= 31 &&
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return "PERM"
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return "ERR"
            if (!adapter.isEnabled) return "OFF"
            return try {
                val d = adapter.getRemoteDevice(address)
                if (d.bondState == BluetoothDevice.BOND_BONDED) "BONDED"
                else { d.createBond(); "PAIRING" }
            } catch (e: SecurityException) { "PERM" } catch (e: Exception) { "ERR" }
        }

        /** Kirim byte ESC/POS ke printer Bluetooth (utas latar). Hasil -> window.onBtResult.
         *  Anti dobel: error SETELAH data terkirim tetap dilaporkan sukses agar web
         *  tidak mencetak ulang lewat jalur sistem (struk menumpuk). */
        private fun btSend(address: String, bytes: ByteArray) {
            Thread {
                var ok = false
                var msg = "Printer tidak merespons"
                var dataSent = false
                var socket: android.bluetooth.BluetoothSocket? = null
                try {
                    if (Build.VERSION.SDK_INT >= 31 &&
                        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                        msg = "Izin Bluetooth belum diberikan"
                    } else {
                        val adapter = BluetoothAdapter.getDefaultAdapter()
                        if (adapter == null || !adapter.isEnabled) {
                            msg = "Bluetooth HP mati"
                        } else {
                            val device = adapter.getRemoteDevice(address)
                            adapter.cancelDiscovery()
                            val sock = device.createRfcommSocketToServiceRecord(
                                UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"))
                            socket = sock
                            // Pengaman: paksa tutup soket setelah 25 dtk agar connect()
                            // tidak menggantung tanpa batas saat printer mati/jauh.
                            Thread { try { Thread.sleep(25000); if (socket?.isConnected != true) socket?.close() } catch (e: Exception) { } }.start()
                            sock.connect()
                            val out = sock.outputStream
                            out.write(bytes)
                            out.flush()
                            dataSent = true
                            Thread.sleep(400)
                            out.close()
                            ok = true
                            msg = "Tercetak"
                        }
                    }
                } catch (e: Exception) {
                    if (dataSent) { ok = true; msg = "Tercetak" }
                    else msg = "Gagal: " + (e.message ?: "tidak terhubung")
                } finally {
                    try { socket?.close() } catch (e: Exception) { }
                }
                val safeMsg = msg.replace("'", " ").replace("\n", " ").take(90)
                (context as? Activity)?.runOnUiThread {
                    webView.evaluateJavascript("window.onBtResult && window.onBtResult($ok, '$safeMsg')", null)
                }
            }.start()
        }

        /** Cetak teks struk langsung ke printer termal Bluetooth (ESC/POS, SPP). */
        @JavascriptInterface
        fun btPrint(address: String, text: String) {
            val body = text.replace("\n", "\r\n").toByteArray(Charsets.UTF_8)
            val bytes = byteArrayOf(0x1B, 0x40) + body +
                "\r\n\r\n\r\n".toByteArray(Charsets.US_ASCII) +
                byteArrayOf(0x1D, 0x56, 0x42, 0x00)
            btSend(address, bytes)
        }

        /** Cetak payload ESC/POS mentah (Base64) — dipakai bila struk berisi gambar
         *  logo raster hitam-putih yang disusun JavaScript. */
        @JavascriptInterface
        fun btPrintData(address: String, base64: String) {
            val bytes = try { android.util.Base64.decode(base64, android.util.Base64.DEFAULT) }
                catch (e: Exception) { ByteArray(0) }
            if (bytes.isEmpty()) {
                (context as? Activity)?.runOnUiThread {
                    webView.evaluateJavascript("window.onBtResult && window.onBtResult(false, 'Data cetak kosong')", null)
                }
                return
            }
            btSend(address, bytes)
        }

        /** Dipanggil dari JavaScript: window.OngaAndroid.shareImage(dataUrlJpeg, namaFile) */
        @JavascriptInterface
        fun shareImage(base64: String, fileName: String) {
            shareImageInternal(base64, fileName, null, null)
        }

        /** Sama seperti shareImage, dengan teks pendamping (keterangan) yang ikut terkirim, mis. sebagai caption WhatsApp. */
        @JavascriptInterface
        fun shareImageText(base64: String, fileName: String, text: String) {
            shareImageInternal(base64, fileName, text, null)
        }

        /** Kirim gambar + teks langsung ke WhatsApp (tanpa pemilih aplikasi) agar teks
         *  benar-benar menjadi caption; bila WhatsApp tidak ada, jatuh ke pemilih biasa. */
        @JavascriptInterface
        fun shareWhatsApp(base64: String, fileName: String, text: String) {
            shareImageInternal(base64, fileName, text, "com.whatsapp")
        }

        private fun shareImageInternal(base64: String, fileName: String, text: String?, targetPackage: String?) {
            val activity = context as? Activity ?: return
            activity.runOnUiThread {
                try {
                    val bytes = Base64.decode(base64.substringAfter(","), Base64.DEFAULT)
                    val dir = File(activity.cacheDir, "shared").apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { it.write(bytes) }
                    val uri = FileProvider.getUriForFile(activity, "id.onga.kasir.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        if (!text.isNullOrEmpty()) putExtra(Intent.EXTRA_TEXT, text)
                        clipData = android.content.ClipData.newRawUri("struk", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    if (targetPackage != null) {
                        try {
                            @Suppress("DEPRECATION")
                            activity.packageManager.getPackageInfo(targetPackage, 0)
                            intent.setPackage(targetPackage)
                            activity.startActivity(intent)
                            return@runOnUiThread
                        } catch (e: Exception) {
                            intent.setPackage(null)
                        }
                    }
                    activity.startActivity(Intent.createChooser(intent, "Bagikan struk"))
                } catch (e: Exception) { }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)

        /* Android 15+ (targetSdk 36): edge-to-edge dipaksakan sistem.
           Terapkan inset system bar sebagai padding root agar banner &
           WebView tetap mulai di bawah status bar seperti sebelumnya. */
        val rootView = findViewById<View>(android.R.id.content)
        if (android.os.Build.VERSION.SDK_INT >= 35) ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        /* Tombol Kembali: telusuri riwayat WebView dulu (pengganti
           onBackPressed lama — predictive back Android 16). */
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        findViewById<ImageButton>(R.id.btnRefresh).setOnClickListener { webView.reload() }


        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
        }
        webView.addJavascriptInterface(PrintBridge(this), "OngaAndroid")

        webView.webViewClient = object : WebViewClient() {
            /* Tanam flag mode Play sedini mungkin; jalur utama tetap
               OngAndroid.isPlayBuild() yang bisa dipanggil web kapan pun. */
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                view?.evaluateJavascript("window.__PLAY_BUILD__ = " + isPlayStoreInstall() + ";", null)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                val host = url.host ?: ""
                val scheme = url.scheme ?: ""
                val external = scheme == "tel" || scheme == "sms" || scheme == "mailto" ||
                    host.contains("wa.me") || host.contains("api.whatsapp.com") ||
                    host.contains("whatsapp.com")
                return if (external) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, url))
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, "Aplikasi tujuan tidak ditemukan", Toast.LENGTH_SHORT).show()
                    }
                    true
                } else {
                    false
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (e: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        if (savedInstanceState == null) {
            webView.loadUrl(AppConfig.WEB_APP_URL)
        }
        checkForUpdate()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if ((requestCode == 771 || requestCode == 772) && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            webView.evaluateJavascript("if(window.refreshBtList) refreshBtList();", null)
        }
    }

    override fun onResume() {
        super.onResume()
        checkForUpdate()
    }

    /* ---------- force update: cek version.json di server ---------- */
    private var updateDialogShowing = false

    private fun checkForUpdate() {
        Thread {
            try {
                val conn = URL(AppConfig.VERSION_JSON_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                val text = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(text)
                val minCode = json.optInt("minVersionCode", 0)
                val apkUrl = json.optString("apkUrl", AppConfig.APK_DOWNLOAD_URL)
                val msg = json.optString(
                    "message",
                    "Ada versi baru Kasir Onga. Perbarui untuk melanjutkan."
                )
                val info = packageManager.getPackageInfo(packageName, 0)
                val installed = if (Build.VERSION.SDK_INT >= 28) {
                    info.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION") info.versionCode
                }
                if (installed < minCode) {
                    runOnUiThread { showUpdateDialog(msg, apkUrl) }
                }
            } catch (e: Exception) {
                /* gagal cek (mis. offline) tidak mengganggu pemakaian */
            }
        }.start()
    }

    private fun showUpdateDialog(msg: String, apkUrl: String) {
        if (updateDialogShowing || isFinishing) return
        updateDialogShowing = true
        AlertDialog.Builder(this)
            .setTitle("Pembaruan Diperlukan")
            .setMessage(msg)
            .setCancelable(false)
            .setPositiveButton("Perbarui Sekarang") { _, _ ->
                updateDialogShowing = false
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)))
                } catch (e: Exception) {
                    Toast.makeText(this, "Tidak bisa membuka tautan unduhan", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun printCurrentPage(mm: Int) {
        val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "${AppConfig.APP_TITLE} - struk"
        val adapter = webView.createPrintDocumentAdapter(jobName)
        // Kertas gulung printer kasir: lebar 58/80 mm, tinggi 297 mm, tanpa margin.
        val widthMils = if (mm == 58) 2283 else 3149
        val mediaSize = PrintAttributes.MediaSize("ONGA_TERMAL_$mm", "Struk ${mm}mm", widthMils, 11693)
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        webView.restoreState(savedInstanceState)
    }
}
