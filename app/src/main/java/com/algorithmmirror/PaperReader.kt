package com.algorithmmirror

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import com.algorithmmirror.experiment.PaperCrop
import com.algorithmmirror.experiment.ProblemTextLimit
import com.googlecode.tesseract.android.TessBaseAPI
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

internal enum class PrintMode(val label: String, val language: String) {
    MIXED("中英混合", "chi_sim+eng"), CHINESE("中文题面", "chi_sim"), CODE("英文代码", "eng"),
}

internal object LocalReader {
    // Only model data is copied to private storage. Recognition runs off the main thread.
    @Synchronized
    fun recognize(context: Context, bitmap: Bitmap, crop: PaperCrop, mode: PrintMode = PrintMode.MIXED): String {
        val root = File(context.noBackupFilesDir, "ocr-fast-4.1")
        val data = File(root, "tessdata").apply { mkdirs() }
        for (lang in listOf("chi_sim", "eng")) {
            val file = File(data, "$lang.traineddata")
            if (!file.exists()) {
                val tmp = File(data, "$lang.partial")
                context.assets.open("ocr/${file.name}").use { input ->
                    tmp.outputStream().use { input.copyTo(it) }
                }
                check(tmp.renameTo(file))
            }
        }
        val (l, t, r, b) = crop.bounds(bitmap.width, bitmap.height)
        val api = TessBaseAPI()
        return try {
            check(api.init(root.absolutePath, mode.language, TessBaseAPI.OEM_LSTM_ONLY))
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
            api.setImage(Bitmap.createBitmap(bitmap, l, t, r-l, b-t))
            api.getUTF8Text().orEmpty()
        } finally {
            api.recycle()
        }
    }
}

internal class PaperSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var task: Job? = null
    private var source: Uri? = null
    private var camera: File? = null
    var page by mutableStateOf<PaperPage?>(null)
        private set
    var mode by mutableStateOf(PrintMode.MIXED)
    var crop by mutableStateOf(PaperCrop())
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
            } catch (_: LinkageError) {
                notice = "本设备无法加载识别库，可改用手动录入。"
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

    fun recognize(context: Context) {
        val p = page ?: return
        val area = crop
        val language = mode
        execute("识别失败。可调整裁剪或手动录入。") {
            val result = withContext(Dispatchers.Default) { LocalReader.recognize(context, p.bitmap, area, language) }
            text = result.take(ProblemTextLimit)
            notice = when {
                result.isBlank() -> "未读到文字，可重新裁剪或手动录入。"
                result.length > ProblemTextLimit -> "超过 $ProblemTextLimit 字，仅预览前段，请缩小选区重试。"
                else -> "请逐项核对中文、数字、比较符、上下标和代码缩进。误读时可更换模式或手动修正。"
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
        crop = PaperCrop()
    }

    fun close() {
        discard()
        scope.cancel()
    }
}
