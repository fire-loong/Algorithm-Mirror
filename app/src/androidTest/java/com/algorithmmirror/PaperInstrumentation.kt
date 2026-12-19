package com.algorithmmirror

import android.app.Activity
import android.app.Instrumentation
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.FileProvider
import com.algorithmmirror.experiment.PaperCrop
import java.io.File

/** Self-contained device check. Only generates and opens temporary fixtures in the target cache. */
class PaperInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val ctx = targetContext
        val folder = File(ctx.cacheDir, "problem-camera").apply { mkdirs() }
        val samples = mutableListOf<File>()
        fun fixture(ext: String) = File.createTempFile("fixture", ext, folder).also { samples += it }
        fun read(file: File, index: Int = 0) = readPaper(ctx,
            FileProvider.getUriForFile(ctx, ctx.packageName + ".capture", file), index)
        fun identify(name: String, bitmap: Bitmap, crop: PaperCrop = PaperCrop(), mode: PrintMode = PrintMode.MIXED): String {
            val start = SystemClock.elapsedRealtime()
            val text = LocalReader.recognize(ctx, bitmap, crop, mode)
            result.putString(name, "${SystemClock.elapsedRealtime()-start} ms · $text")
            return text
        }
        try {
            val source = Bitmap.createBitmap(1400, 500, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(source)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 80f; color = Color.BLACK }
            canvas.drawColor(Color.WHITE)
            canvas.drawText("拓扑排序  2026", 90f, 145f, paint)
            paint.typeface = Typeface.MONOSPACE
            canvas.drawText("if (left <= right)", 90f, 270f, paint)
            canvas.drawText("n <= 10^5", 90f, 390f, paint)
            val image = fixture(".png")
            image.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val decoded = read(image).bitmap
            val clear = identify("clear", decoded)
            val crop = identify("crop", decoded, PaperCrop(0, 0, 100, 38))
            val zh = identify("chinese", decoded, PaperCrop(0, 0, 100, 38), PrintMode.CHINESE)
            val code = identify("code", decoded, PaperCrop(0, 38, 100, 100), PrintMode.CODE)
            check(zh.isNotBlank() && code.contains("left") && code.contains("right"))
            val small = Bitmap.createScaledBitmap(source, 150, 54, true)
            identify("blur", Bitmap.createScaledBitmap(small,1400,500,true))
            val rotated = Bitmap.createBitmap(source,0,0,1400,500, Matrix().apply { postRotate(90f) }, true)
            val restored = Bitmap.createBitmap(rotated,0,0,500,1400, Matrix().apply { postRotate(270f) }, true)
            identify("restored", restored)
            val pdf = fixture(".pdf")
            val doc = PdfDocument()
            try {
                for (i in 1..2) {
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(1400, 500, i).create())
                    if (i == 2) page.canvas.drawBitmap(source,0f,0f,null)
                    doc.finishPage(page)
                }
                pdf.outputStream().use(doc::writeTo)
            } finally { doc.close() }
            val page = read(pdf,1)
            check(page.count == 2 && page.index == 1)
            val pdfResult = identify("pdf",page.bitmap)
            check(runCatching { read(fixture(".jpg")) }.isFailure)
            check(clear.contains("2026") && crop.contains("2026") && pdfResult.contains("2026"))
            result.putString("status", "OK")
        } catch (e: Throwable) {
            result.putString("failure", e.stackTraceToString().take(1600))
        } finally {
            samples.forEach { it.delete() }
        }
        finish(if (result.containsKey("failure")) Activity.RESULT_CANCELED else Activity.RESULT_OK, result)
    }
}
