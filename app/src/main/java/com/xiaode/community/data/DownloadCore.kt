package com.xiaode.community.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile

/**
 * DL_V1: 应用内下载器
 * - 支持断点续传（Range 请求）
 * - 实时进度（StateFlow，供 UI 订阅）
 * - 通知栏进度
 * - 下载完成后点击通知直接安装/打开
 */
data class DlTask(
    val id: String,              // 唯一 id（url 的 hash）
    val url: String,
    val fileName: String,
    val title: String,           // 展示名（如「MT管理器」）
    val kind: String = "file",   // apk / file
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: String = "waiting", // waiting/running/paused/done/error
    val error: String = "",
    val speed: Long = 0L,        // 字节/秒
    val createdAt: Long = System.currentTimeMillis(),
    val filePath: String = "",
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressText: String
        get() = when (status) {
            "done" -> "已完成"
            "error" -> "失败"
            "paused" -> "已暂停"
            "waiting" -> "等待中"
            else -> if (totalBytes > 0) "${(progress * 100).toInt()}%" else "下载中"
        }
}

object DownloadCore {
    private const val CH_ID = "xd_download"
    private const val CH_NAME = "下载"
    private const val NOTI_BASE = 9000

    private val _tasks = MutableStateFlow<List<DlTask>>(emptyList())
    val tasks: StateFlow<List<DlTask>> = _tasks.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun taskId(url: String): String =
        Integer.toHexString(url.hashCode())

    /** 下载根目录：优先 App 专属外部目录，无需权限 */
    // DL_CUSTOM_PATH_V339: 用户可在「下载管理」里切换下载目录
    private const val SP_NAME = "dl_prefs"
    private const val SP_PATH = "download_path"

    /** 可选路径列表（展示给用户选的） */
    fun pathOptions(ctx: Context): List<Pair<String, File>> {
        val list = mutableListOf<Pair<String, File>>()
        // 1. 应用私有目录（默认，无需权限）
        val priv = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "downloads")
        list.add("应用内部存储（默认）" to priv)
        // 2. 系统下载目录
        val pub = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "小德社区"
        )
        list.add("系统下载目录 /Download/小德社区" to pub)
        // 3. 手机存储根目录
        list.add("手机存储根目录 /小德社区下载" to File("/sdcard/小德社区下载"))
        return list
    }

    /** 当前使用的下载目录 */
    fun downloadDir(ctx: Context): File {
        val sp = ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)
        val saved = sp.getString(SP_PATH, null)
        val base = if (saved != null) {
            File(saved)
        } else {
            // 默认路径
            if (Build.VERSION.SDK_INT >= 29) {
                File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "downloads")
            } else {
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "小德社区"
                )
            }
        }
        if (!base.exists()) {
            try { base.mkdirs() } catch (_: Exception) {}
        }
        return base
    }

    /** 切换下载目录，返回是否成功 */
    fun setDownloadDir(ctx: Context, dir: File): Boolean {
        return try {
            if (!dir.exists()) dir.mkdirs()
            if (!dir.canWrite()) return false
            ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)
                .edit().putString(SP_PATH, dir.absolutePath).apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** 重置为默认目录 */
    fun resetDownloadDir(ctx: Context) {
        ctx.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)
            .edit().remove(SP_PATH).apply()
    }

    /** 当前路径的显示名 */
    fun currentPathLabel(ctx: Context): String {
        val cur = downloadDir(ctx)
        return pathOptions(ctx).firstOrNull { it.second.absolutePath == cur.absolutePath }?.first
            ?: cur.absolutePath
    }

    fun find(taskId: String): DlTask? = _tasks.value.firstOrNull { it.id == taskId }

    private fun put(t: DlTask) {
        val list = _tasks.value.toMutableList()
        val i = list.indexOfFirst { it.id == t.id }
        if (i >= 0) list[i] = t else list.add(0, t)
        _tasks.value = list
    }

    /**
     * 开始下载。若已存在且未完成，会续传。
     */
    fun start(
        ctx: Context,
        url: String,
        fileName: String,
        title: String,
        kind: String = "file",
    ): String {
        val id = taskId(url)
        val existing = find(id)
        if (existing != null && existing.status == "running") return id

        val safeName = sanitize(fileName)
        val t0 = DlTask(
            id = id,
            url = url,
            fileName = safeName,
            title = title.ifBlank { safeName },
            kind = kind,
            totalBytes = existing?.totalBytes ?: 0L,
            downloadedBytes = existing?.downloadedBytes ?: 0L,
            status = "running",
        )
        put(t0)

        jobs[id]?.cancel()
        jobs[id] = scope.launch { runDownload(ctx.applicationContext, t0) }
        return id
    }

    fun pause(id: String) {
        jobs[id]?.cancel()
        jobs.remove(id)
        find(id)?.let { put(it.copy(status = "paused", speed = 0)) }
    }

    /** 删除模式 */
    enum class DelMode {
        RECORD_ONLY,   // 仅删记录，文件保留
        FILE_ONLY,     // 仅删文件，记录保留（标记文件已删除）
        BOTH,          // 两者都删
    }

    fun remove(ctx: Context, id: String) = remove(ctx, id, DelMode.BOTH)

    fun remove(ctx: Context, id: String, mode: DelMode) {
        jobs[id]?.cancel()
        jobs.remove(id)
        val t = find(id)

        val needFile = mode == DelMode.FILE_ONLY || mode == DelMode.BOTH
        val needRecord = mode == DelMode.RECORD_ONLY || mode == DelMode.BOTH

        if (needFile && t != null) {
            try {
                if (t.filePath.isNotBlank()) {
                    val f = File(t.filePath)
                    if (f.exists()) f.delete()
                }
            } catch (_: Exception) {}
        }

        if (needRecord) {
            _tasks.value = _tasks.value.filterNot { it.id == id }
            try {
                nm(ctx).cancel(NOTI_BASE + id.hashCode())
            } catch (_: Exception) {}
        } else if (needFile && t != null) {
            // 仅删文件：记录保留，把路径清空并标记
            _tasks.value = _tasks.value.map {
                if (it.id == id) it.copy(filePath = "", status = "deleted") else it
            }
        }
    }

    fun clearAll(ctx: Context) {
        _tasks.value.forEach { jobs[it.id]?.cancel() }
        jobs.clear()
        _tasks.value = emptyList()
    }

    /** 打开已下载文件（apk 走安装，其他走系统打开） */
    fun openFile(ctx: Context, t: DlTask) {
        if (t.filePath.isBlank()) return
        val f = File(t.filePath)
        if (!f.exists()) return
        try {
            val uri: Uri = if (Build.VERSION.SDK_INT >= 24) {
                androidx.core.content.FileProvider.getUriForFile(
                    ctx, ctx.packageName + ".fileprovider", f
                )
            } else {
                Uri.fromFile(f)
            }
            val mime = if (t.kind == "apk" || f.name.endsWith(".apk")) {
                "application/vnd.android.package-archive"
            } else {
                "*/*"
            }
            val it = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(it)
        } catch (e: Exception) {
            try {
                android.widget.Toast.makeText(
                    ctx, "无法打开：" + e.message, android.widget.Toast.LENGTH_SHORT
                ).show()
            } catch (_: Exception) {}
        }
    }

    // ══════════════ 内部实现 ══════════════

    private suspend fun runDownload(ctx: Context, init: DlTask) {
        val dir = downloadDir(ctx)
        var file = File(dir, init.fileName)
        // 同名文件加序号
        if (file.exists() && init.downloadedBytes == 0L) {
            val base = init.fileName.substringBeforeLast('.')
            val ext = init.fileName.substringAfterLast('.', "")
            var n = 1
            while (file.exists()) {
                file = File(dir, base + "_" + n + (if (ext.isNotEmpty()) "." + ext else ""))
                n++
            }
        }

        var downloaded = if (file.exists()) file.length() else 0L
        var total = init.totalBytes

        try {
            val reqBuilder = Request.Builder().url(init.url).get()
            if (downloaded > 0) reqBuilder.header("Range", "bytes=" + downloaded + "-")

            val resp = client.newCall(reqBuilder.build()).execute()
            if (!resp.isSuccessful) {
                put(init.copy(status = "error", error = "HTTP " + resp.code))
                return
            }
            val body = resp.body
            if (body == null) {
                put(init.copy(status = "error", error = "空响应"))
                return
            }

            // 服务器是否支持续传
            if (resp.code == 206) {
                val cr = resp.header("Content-Range") ?: ""
                // bytes 100-999/1000
                val totalStr = cr.substringAfterLast('/').trim()
                totalStr.toLongOrNull()?.let { total = it }
            } else {
                // 不支持续传，从头下
                downloaded = 0L
                total = body.contentLength()
            }
            if (total < 0) total = 0L

            put(init.copy(
                status = "running",
                totalBytes = total,
                downloadedBytes = downloaded,
                filePath = file.absolutePath,
            ))

            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(downloaded)
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var lastTick = System.currentTimeMillis()
                    var lastBytes = downloaded
                    while (currentCoroutineContext().isActive) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        raf.write(buf, 0, n)
                        downloaded += n

                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 400) {
                            val speed = ((downloaded - lastBytes) * 1000L) /
                                    (now - lastTick).coerceAtLeast(1)
                            lastTick = now
                            lastBytes = downloaded
                            val cur = find(init.id) ?: init
                            put(cur.copy(
                                downloadedBytes = downloaded,
                                totalBytes = if (total > 0) total else downloaded,
                                status = "running",
                                speed = speed,
                                filePath = file.absolutePath,
                            ))
                            notifyProgress(ctx, cur.copy(
                                downloadedBytes = downloaded,
                                totalBytes = if (total > 0) total else downloaded,
                            ))
                        }
                    }
                }
            }

            val ok = file.exists() && (total <= 0 || file.length() >= total - 1024)
            if (ok) {
                notifyDone(ctx, init, file)
                put(init.copy(
                    status = "done",
                    totalBytes = if (total > 0) total else file.length(),
                    downloadedBytes = file.length(),
                    speed = 0,
                    filePath = file.absolutePath,
                ))
            } else {
                put(init.copy(
                    status = "error",
                    error = "文件不完整",
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    filePath = file.absolutePath,
                ))
            }
        } catch (e: CancellationException) {
            find(init.id)?.let {
                put(it.copy(status = "paused", speed = 0, filePath = file.absolutePath))
            }
            throw e
        } catch (e: Exception) {
            find(init.id)?.let {
                put(it.copy(status = "error", error = e.message ?: "下载失败", speed = 0))
            }
        }
    }

    private fun sanitize(name: String): String {
        var n = name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
        if (n.isEmpty()) n = "download_" + System.currentTimeMillis()
        if (n.length > 100) n = n.take(96) + n.substringAfterLast('.', "")
        return n
    }

    private fun nm(ctx: Context): NotificationManager =
        ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CH_ID, CH_NAME, NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm(ctx).createNotificationChannel(ch)
        }
    }

    private fun notifyProgress(ctx: Context, t: DlTask) {
        try {
            ensureChannel(ctx)
            val b = NotificationCompat.Builder(ctx, CH_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(t.title)
                .setContentText(t.progressText + "  " + fmtSpeed(t.speed))
                .setProgress(1000, (t.progress * 1000).toInt(), t.totalBytes <= 0)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
            nm(ctx).notify(NOTI_BASE + t.id.hashCode(), b.build())
        } catch (_: Exception) {}

        // DL_DONE_TOAST_V339: 下载完成弹黑色轻提示
        try {
            com.xiaode.community.ui.common.QfToast.show("\u4e0b\u8f7d\u5b8c\u6210\uff0c\u6109\u5feb\u73a9\u800d")
        } catch (_: Throwable) {}
    }

    private fun notifyDone(ctx: Context, t: DlTask, f: File) {
        try {
            ensureChannel(ctx)
            val intent = Intent(ctx, Class.forName("com.xiaode.community.MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(
                ctx, NOTI_BASE + t.id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            )
            val b = NotificationCompat.Builder(ctx, CH_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("下载完成")
                .setContentText(t.title + " · " + fmtSize(f.length()))
                .setAutoCancel(true)
                .setContentIntent(pi)
            nm(ctx).notify(NOTI_BASE + t.id.hashCode(), b.build())
        } catch (_: Exception) {}
    }

    fun fmtSize(b: Long): String = when {
        b <= 0 -> "未知"
        b < 1024 -> b.toString() + " B"
        b < 1048576 -> String.format("%.1f KB", b / 1024.0)
        b < 1073741824 -> String.format("%.1f MB", b / 1048576.0)
        else -> String.format("%.2f GB", b / 1073741824.0)
    }

    fun fmtSpeed(bps: Long): String = when {
        bps <= 0 -> ""
        bps < 1024 -> bps.toString() + " B/s"
        bps < 1048576 -> String.format("%.0f KB/s", bps / 1024.0)
        else -> String.format("%.1f MB/s", bps / 1048576.0)
    }
}