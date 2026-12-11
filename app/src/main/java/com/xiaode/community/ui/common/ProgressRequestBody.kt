package com.xiaode.community.ui.common

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.File

/**
 * UPLOAD_PROGRESS_V1: 带进度回调的 RequestBody
 * 用于视频/图片上传显示进度条
 */
class ProgressRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = file.length()
        if (total <= 0L) return
        var uploaded = 0L
        val buffer = ByteArray(256 * 1024)
        var lastPercent = -1

        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                sink.write(buffer, 0, read)
                uploaded += read
                val percent = ((uploaded * 100) / total).toInt()
                if (percent != lastPercent) {
                    lastPercent = percent
                    onProgress(uploaded.toFloat() / total)
                }
            }
        }
        sink.flush()
        onProgress(1f)
    }
}