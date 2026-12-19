package app.grapheneos.setupwizard.action

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import app.grapheneos.setupwizard.appContext
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

data class BundledApp(
    val id: String,
    val title: String,
    val summary: String,
    val apkFiles: List<File>,
    val icon: Drawable? = null,
)

object BundledAppsHelper {
    private const val TAG = "BundledAppsHelper"
    private const val BUNDLED_ZIP = "/product/etc/graphium_apps.zip"
    private const val ACTION_INSTALL = "app.grapheneos.setupwizard.ACTION_BUNDLED_INSTALL"
    private val copyStarted = AtomicBoolean(false)
    private val reqCounter = AtomicInteger(2000)

    @Synchronized
    private fun ensureExtracted(): File? {
        val zipFile = File(BUNDLED_ZIP)
        if (!zipFile.isFile) return null
        val outDir = File(appContext.filesDir, "graphium_apps")
        val marker = File(outDir, ".extracted")
        if (marker.isFile && marker.length() == zipFile.length()) {
            return outDir
        }
        outDir.deleteRecursively()
        outDir.mkdirs()
        try {
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.endsWith(".apk")) {
                        val dest = File(outDir, entry.name)
                        if (dest.canonicalPath.startsWith(outDir.canonicalPath + File.separator)) {
                            dest.parentFile?.mkdirs()
                            dest.outputStream().use { out -> zis.copyTo(out) }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            marker.outputStream().use { it.write(ByteArray(0)) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed extracting $BUNDLED_ZIP", e)
            return null
        }
        return outDir
    }

    fun getAvailableApps(): List<BundledApp> {
        val root = ensureExtracted() ?: return emptyList()

        val list = mutableListOf<BundledApp>()

        val fdroid = File(root, "F-Droid.apk")
        if (fdroid.isFile) {
            list.add(
                BundledApp(
                    id = "fdroid",
                    title = "F-Droid",
                    summary = "Open-source Android app repository",
                    apkFiles = listOf(fdroid),
                    icon = loadApkIcon(fdroid),
                )
            )
        }

        val aurora = File(root, "AuroraStore.apk")
        if (aurora.isFile) {
            list.add(
                BundledApp(
                    id = "aurora",
                    title = "Aurora Store",
                    summary = "Alternative client for Google Play",
                    apkFiles = listOf(aurora),
                    icon = loadApkIcon(aurora),
                )
            )
        }

        val gmsDir = File(root, "com.google.android.gms")
        val gmsApks = gmsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }.orEmpty()
        if (gmsApks.isNotEmpty()) {
            val base = gmsApks.firstOrNull { it.name == "base.apk" } ?: gmsApks.first()
            list.add(
                BundledApp(
                    id = "gms",
                    title = "Google Play Services",
                    summary = "Sandboxed Google Play core services",
                    apkFiles = gmsApks,
                    icon = loadApkIcon(base),
                )
            )
        }

        val vendingDir = File(root, "com.android.vending")
        val vendingApks = vendingDir.listFiles()?.filter { it.isFile && it.name.endsWith(".apk") }.orEmpty()
        if (vendingApks.isNotEmpty()) {
            val base = vendingApks.firstOrNull { it.name == "base.apk" } ?: vendingApks.first()
            list.add(
                BundledApp(
                    id = "vending",
                    title = "Google Play Store",
                    summary = "Official Google app store",
                    apkFiles = vendingApks,
                    icon = loadApkIcon(base),
                )
            )
        }

        return list
    }

    private fun loadApkIcon(apk: File): Drawable? {
        return runCatching {
            val pm = appContext.packageManager
            val info = pm.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.PackageInfoFlags.of(0)
            )
            info?.applicationInfo?.apply {
                sourceDir = apk.absolutePath
                publicSourceDir = apk.absolutePath
            }?.loadIcon(pm)
        }.getOrNull()
    }

    fun copyToDownloadsAsync() {
        if (!copyStarted.compareAndSet(false, true)) return
        val resolver = appContext.contentResolver
        Thread {
            try {
                val srcRoot = ensureExtracted() ?: return@Thread
                srcRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".apk") }.forEach { file ->
                    val relParent = file.parentFile?.relativeTo(srcRoot)?.path.orEmpty()
                        .let { if (it == ".") "" else "/$it" }
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                        put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                        put(
                            MediaStore.Downloads.RELATIVE_PATH,
                            "${Environment.DIRECTORY_DOWNLOADS}$relParent"
                        )
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@forEach
                    resolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } catch (e: Exception) {
                Log.e(TAG, "copyToDownloadsAsync failed", e)
            }
        }.start()
    }

    fun deleteFromDownloadsAsync() {
        val resolver = appContext.contentResolver
        Thread {
            try {
                val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ? AND (${MediaStore.Downloads.DISPLAY_NAME} IN (?, ?) OR ${MediaStore.Downloads.RELATIVE_PATH} LIKE ? OR ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?)"
                val args = arrayOf(
                    "${Environment.DIRECTORY_DOWNLOADS}%",
                    "F-Droid.apk",
                    "AuroraStore.apk",
                    "${Environment.DIRECTORY_DOWNLOADS}/com.google.android.gms%",
                    "${Environment.DIRECTORY_DOWNLOADS}/com.android.vending%",
                )
                resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, selection, args)
            } catch (e: Exception) {
                Log.e(TAG, "deleteFromDownloadsAsync failed", e)
            }
        }.start()
    }

    fun installBlocking(context: Context, app: BundledApp): Boolean {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setInstallReason(PackageManager.INSTALL_REASON_USER)
        }
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            app.apkFiles.forEachIndexed { index, file ->
                val splitName = "split_${index}_${file.nameWithoutExtension}.apk"
                session.openWrite(splitName, 0, file.length()).use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed staging ${app.title}", e)
            session.abandon()
            return false
        }

        val latch = CountDownLatch(1)
        var success = false
        val action = "$ACTION_INSTALL.$sessionId"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val status = intent.getIntExtra(
                    PackageInstaller.EXTRA_STATUS,
                    PackageInstaller.STATUS_FAILURE
                )
                success = status == PackageInstaller.STATUS_SUCCESS
                if (!success) {
                    Log.w(
                        TAG,
                        "Install ${app.title} status=$status msg=${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}"
                    )
                }
                latch.countDown()
            }
        }

        val appCtx = context.applicationContext
        appCtx.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
        try {
            val pi = PendingIntent.getBroadcast(
                appCtx,
                reqCounter.incrementAndGet(),
                Intent(action).setPackage(appCtx.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(pi.intentSender)
            session.close()
            latch.await(120, TimeUnit.SECONDS)
        } finally {
            runCatching { appCtx.unregisterReceiver(receiver) }
        }
        return success
    }
}
