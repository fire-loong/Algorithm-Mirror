package com.algorithmmirror.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.algorithmmirror.PaperSession
import com.algorithmmirror.PrintMode
import com.algorithmmirror.experiment.PaperCrop
import com.algorithmmirror.experiment.problemTextError
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaperImport(paper: PaperSession, original: String?, save: (String) -> Unit) {
    val app = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) paper.load(app, uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        paper.cameraResult(app, ok)
    }
    var replacing by remember { mutableStateOf(false) }
    val page = paper.page
    val text = paper.text
    val active = page != null || paper.busy || text != null
    BackHandler(active) { paper.discard() }
    if (!active) {
        Text("导入印刷题面", style = StudyStyle.heading)
        Text("本机识别简体中文和英文，仅保存确认的文字。相机由系统应用提供。", color = SecondaryText)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = {
                runCatching { picker.launch(arrayOf("image/*", "application/pdf")) }
                    .onFailure { paper.notice = "无法打开系统文件选择器，可手动录入。" }
            }) { Text("选图片或 PDF") }
            OutlinedButton(onClick = {
                runCatching { camera.launch(paper.capture(app)) }.onFailure {
                    paper.cameraResult(app, false)
                    paper.notice = "无法使用系统相机，请改用选图或手动录入。"
                }
            }) { Text("拍照") }
            TextButton(onClick = { paper.edit("") }) { Text("手动录入") }
        }
    }
    if (page != null) {
        val crop = paper.crop
        Text("原图 · 第 ${page.index+1}/${page.count} 页", style = StudyStyle.heading)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val ratio = page.bitmap.width.toFloat() / page.bitmap.height
            val width = minOf(maxWidth, 370.dp * ratio)
            Image(page.bitmap.asImageBitmap(), "原图和识别选区", Modifier.width(width).aspectRatio(ratio).drawWithContent {
                drawContent()
                drawRect(Color(0xff008572), Offset(size.width * crop.left/100, size.height * crop.top/100),
                    Size(size.width*(crop.right-crop.left)/100, size.height*(crop.bottom-crop.top)/100),
                    style = Stroke(2.dp.toPx()))
            }, contentScale = ContentScale.FillBounds)
        }
        if (!paper.busy && text == null) {
            FlowRow {
                if (page.count > 1) {
                    TextButton(onClick = { paper.turn(app,-1) }, enabled = page.index > 0) { Text("上一页") }
                    TextButton(onClick = { paper.turn(app,1) }, enabled = page.index+1 < page.count) { Text("下一页") }
                }
                TextButton(onClick = paper::rotate) { Text("旋转 90°") }
                TextButton(onClick = { paper.crop = PaperCrop() }) { Text("恢复整页") }
            }
            Text("裁剪 · 保留宽度 ${crop.left}%–${crop.right}%，高度 ${crop.top}%–${crop.bottom}%")
            CropRange("左右裁剪", crop.left, crop.right) { a,b -> paper.crop = crop.copy(left = a, right = b) }
            CropRange("上下裁剪", crop.top, crop.bottom) { a,b -> paper.crop = crop.copy(top = a, bottom = b) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PrintMode.entries.forEach { mode ->
                    FilterChip(selected = paper.mode == mode, onClick = { paper.mode = mode },
                        label = { Text(mode.label) }, modifier = Modifier.heightIn(min = StudyStyle.touch))
                }
            }
            Button(onClick = { paper.recognize(app) }) { Text("离线识别选区") }
            TextButton(onClick = { paper.edit("") }) { Text("对照原图手动录入") }
        }
    }
    if (paper.busy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("正在本机处理，首次识别需要加载模型。")
    }
    paper.notice?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Amber) }
    if (text != null) {
        fun commit() {
            save(text)
            paper.discard()
        }
        OutlinedTextField(value = text, onValueChange = paper::edit, label = { Text("核对并修正题面") },
            modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 12)
        Button(enabled = problemTextError(text) == null, onClick = {
            if (original != null && original != text) replacing = true else commit()
        }) { Text("确认并仅保存文字") }
        if (page != null) TextButton(onClick = paper::recrop) { Text("放弃编辑，调整裁剪或模式") }
        if (replacing) AlertDialog(onDismissRequest = { replacing = false },
            title = { Text("替换已有题面？") }, text = { Text("原有文字将被替换，图片不保存。") },
            confirmButton = { TextButton(onClick = { replacing = false; commit() }) { Text("替换") } },
            dismissButton = { TextButton(onClick = { replacing = false }) { Text("返回核对") } })
    }
    if (active) TextButton(onClick = paper::discard) { Text("取消并丢弃预览") }
}

@Composable
private fun CropRange(label: String, low: Int, high: Int, change: (Int, Int) -> Unit) {
    Row {
        TextButton(onClick = { change(low+5, high) }, enabled = high-low >= 15) {
            Text(if (label == "左右裁剪") "左裁 5%" else "上裁 5%")
        }
        TextButton(onClick = { change(low, high-5) }, enabled = high-low >= 15) {
            Text(if (label == "左右裁剪") "右裁 5%" else "下裁 5%")
        }
    }
    RangeSlider(value = low.toFloat()..high.toFloat(), onValueChange = {
        val a = it.start.roundToInt()
        val b = it.endInclusive.roundToInt()
        if (b - a >= 10) change(a,b)
    }, modifier = Modifier.semantics { contentDescription = label }, valueRange = 0f..100f)
}
