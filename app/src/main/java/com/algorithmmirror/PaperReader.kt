package com.algorithmmirror

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import com.algorithmmirror.cloud.CloudException
import com.algorithmmirror.cloud.CloudGateway
import com.algorithmmirror.cloud.cloudNotice
import com.algorithmmirror.experiment.PaperCrop
import com.algorithmmirror.experiment.ProblemTextLimit
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.*
import kotlin.math.roundToInt

internal data class PaperPage(val bitmap: Bitmap, val index: Int = 0, val count: Int = 1)

internal fun readPaper(context: Context, uri: Uri, index: Int): PaperPage {
    val resolver = context.contentResolver
    require(uri.scheme == "content")
    if (resolver.getType(uri) == "application/pdf") {
        checkNotNull(resolver.openFileDescriptor(uri, "r")).use { fd ->
            require(fd.statSize <= 64L * 1024 * 1024)
            PdfRenderer(fd).use { pdf ->
                pdf.openPage(index).use { page ->
                    val scale = 2048f / maxOf(page.width, page.height)
                    val bitmap = Bitmap.createBitmap((page.width*scale).roundToInt().coerceAtLeast(1),
                        (page.height*scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return PaperPage(bitmap, index, pdf.pageCount)
                }
            }
        }
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    checkNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth in 1..50000 && options.outHeight in 1..50000)
    options.inJustDecodeBounds = false
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 2600) {
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    }
    options.inPreferredConfig = Bitmap.Config.ARGB_8888
    val image = checkNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it, null, options) }
    return PaperPage(checkNotNull(image))
}

/** 只上传用户裁剪后的压缩图；设备上不再运行任何 OCR 模型。 */
internal object CloudReader {
    private const val MAX_IMAGE_BYTES = 3_000_000
    private const val MAX_SIDE = 2_000

    @Synchronized
    fun recognize(bitmap: Bitmap, crop: PaperCrop): String {
        val (l, t, r, b) = crop.bounds(bitmap.width, bitmap.height)
        val cropped = Bitmap.createBitmap(bitmap, l, t, r - l, b - t)
        val longest = maxOf(cropped.width, cropped.height)
        val prepared = if (longest > MAX_SIDE) {
            val scale = MAX_SIDE.toFloat() / longest
            Bitmap.createScaledBitmap(
                cropped, (cropped.width * scale).roundToInt().coerceAtLeast(1),
                (cropped.height * scale).roundToInt().coerceAtLeast(1), true,
            )
        } else cropped
        val stream = ByteArrayOutputStream()
        check(prepared.compress(Bitmap.CompressFormat.JPEG, 85, stream))
        val bytes = stream.toByteArray()
        if (bytes.size > MAX_IMAGE_BYTES) throw CloudException("image_too_large")
        return CloudGateway.ocr(Base64.encodeToString(bytes, Base64.NO_WRAP)).text
    }
}

internal class PaperSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var task: Job? = null
    private var source: Uri? = null
    private var camera: File? = null
    var page by mutableStateOf<PaperPage?>(null)
        private set
    var crop by mutableStateOf(PaperCrop())
    var confirmUpload by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
    var text by mutableStateOf<String?>(null)
        private set

    fun capture(context: Context): Uri {
        val dir = File(context.cacheDir, "problem-camera").apply { mkdirs() }
        val file = File.createTempFile("paper", ".jpg", dir)
        camera = file
        return FileProvider.getUriForFile(context, context.packageName + ".capture", file)
    }

    fun cameraResult(context: Context, ok: Boolean) {
        val file = camera ?: return
        if (!ok) {
            file.delete()
            camera = null
            return
        }
        load(context, FileProvider.getUriForFile(context, context.packageName + ".capture", file))
    }

    private fun execute(message: String, work: suspend () -> Unit) {
        if (busy) return
        notice = null
        busy = true
        task = scope.launch {
            try {
                work()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                notice = message
            } finally {
                if (isActive) busy = false
            }
        }
    }

    fun load(context: Context, uri: Uri, index: Int = 0) {
        val temp = camera
        execute("无法读取。请检查文件、访问授权或 PDF 是否加密。") {
            try {
                val decoded = withContext(Dispatchers.IO) { readPaper(context, uri, index) }
                page = decoded
                source = if (decoded.count > 1) uri else null
                crop = PaperCrop()
                text = null
            } finally {
                temp?.delete()
                if (camera == temp) camera = null
            }
        }
    }

    fun turn(context: Context, delta: Int) {
        val current = page ?: return
        load(context, source ?: return, current.index + delta)
    }

    fun rotate() {
        val p = page ?: return
        execute("无法旋转图片。") {
            page = withContext(Dispatchers.Default) {
                p.copy(bitmap = Bitmap.createBitmap(p.bitmap, 0, 0, p.bitmap.width, p.bitmap.height,
                    Matrix().apply { postRotate(90f) }, true))
            }
            crop = PaperCrop()
            text = null
        }
    }

    /** 识别前先请求用户确认：图片只在同意后经 HTTPS 网关上传。 */
    fun requestRecognize() {
        if (page == null || busy) return
        notice = null
        confirmUpload = true
    }

    fun cancelUpload() {
        confirmUpload = false
    }

    fun recognize() {
        confirmUpload = false
        val p = page ?: return
        val area = crop
        execute("云端识别失败。可调整裁剪或手动录入。") {
            val result = try {
                withContext(Dispatchers.IO) { CloudReader.recognize(p.bitmap, area) }
            } catch (error: CloudException) {
                notice = cloudNotice(error.code)
                return@execute
            }
            text = result.take(ProblemTextLimit)
            notice = when {
                result.isBlank() -> "未读到文字，可重新裁剪或手动录入。"
                result.length > ProblemTextLimit -> "超过 $ProblemTextLimit 字，仅预览前段，请缩小选区重试。"
                else -> "请逐项核对中文、数字、比较符、上下标和代码缩进。误读时可调整裁剪或手动修正。"
            }
        }
    }

    fun recrop() {
        text = null
        notice = null
    }

    fun edit(value: String) {
        if (value.length <= ProblemTextLimit) text = value else notice = "最多 $ProblemTextLimit 字。"
    }

    fun discard() {
        task?.cancel()
        camera?.delete()
        camera = null
        source = null
        page = null
        text = null
        notice = null
        busy = false
        confirmUpload = false
        crop = PaperCrop()
    }

    fun close() {
        discard()
        scope.cancel()
    }
}
