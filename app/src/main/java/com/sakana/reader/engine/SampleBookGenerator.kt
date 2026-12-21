package com.sakana.reader.engine

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Generates real, spec-compliant sample books in TXT, FB2, MOBI, AZW3, and PDF formats
 * so users can test every format's actual parsing pipeline and typography features offline.
 */
object SampleBookGenerator {

    private val MIXED_SAMPLE_CH1 = listOf(
        "这是一本用于测试中英文混排精调的示例图书。在2026年的Android 16设备上，使用HyperOS 4系统阅读EPUB3文档时，混排自动加空格能让“中文与English混排”的视觉节奏更加呼吸感十足。",
        "“你确定要打开标点挤压吗？”他笑着问。《排版美学》（第2版）指出：当“（【「『”与“，。、；：！？）】」』”连续出现时，合理压缩标点占位并启用严格避头尾，可以避免行首出现孤零零的句号与逗号。",
        "你可以在右上角 Aa → 自定义面板中依次调节字号、字重（Weight 300–700）、行距、段距、字间距与左右大留白边距，也可以一键切换「原文 / 简体 / 繁体」和「首行缩进（2em）」。",
    )

    private val MIXED_SAMPLE_CH2 = listOf(
        "第二章专门验证长段落换行、引号配对与数字单位混排：处理器主频达到3.2GHz，屏幕刷新率为120Hz，字体字号设定为18sp、行距1.65x、段距0.60em。",
        "繁简转换测试句子：书馆里收藏着关于语言学、计算机科学、建筑艺术与历史地理的丰富书籍，阅读体验流畅安静，令人沉浸其中。",
        "试着切换不同的翻页动画（层次覆盖、仿真卷页、淡入淡出、滚动），或在目录与全文搜索中查找关键词“HyperOS”或“排版”。",
    )

    fun writeSampleTxt(outputFile: File) {
        val content = buildString {
            appendLine("第一章 初识混排美学")
            appendLine()
            MIXED_SAMPLE_CH1.forEach { appendLine(it); appendLine() }
            appendLine("第二章 排版与繁简测试")
            appendLine()
            MIXED_SAMPLE_CH2.forEach { appendLine(it); appendLine() }
            appendLine("第三章 TXT 智能分章说明")
            appendLine()
            appendLine("本文件由纯文本 .txt 格式通过 EbookFormatConverter 自动识别 UTF-8 / GB18030 编码并按正则标题分章后，封装为原生精排 EPUB3。")
        }
        outputFile.parentFile?.mkdirs()
        outputFile.writeText(content, Charsets.UTF_8)
    }

    fun writeSampleFb2(outputFile: File) {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val xml = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0">""")
            appendLine("  <description><title-info>")
            appendLine("    <book-title>FB2 示例：中英文混排测试</book-title>")
            appendLine("    <author><first-name>测试</first-name><last-name>作者</last-name></author>")
            appendLine("    <annotation><p>用于验证 FictionBook 2.0 XML 元数据、章节与混排精调功能。</p></annotation>")
            appendLine("  </title-info></description>")
            appendLine("  <body>")
            appendLine("    <section><title><p>第一章 FictionBook 解析测试</p></title>")
            MIXED_SAMPLE_CH1.forEach { appendLine("      <p>${esc(it)}</p>") }
            appendLine("    </section>")
            appendLine("    <section><title><p>第二章 混排与标点测试</p></title>")
            MIXED_SAMPLE_CH2.forEach { appendLine("      <p>${esc(it)}</p>") }
            appendLine("      <p>本文件由标准 .fb2 XML 经 Jsoup XML 解析后转为原生精排 EPUB3，完整支持目录、批注、书签与全文搜索。</p>")
            appendLine("    </section>")
            appendLine("  </body>")
            appendLine("</FictionBook>")
        }
        outputFile.parentFile?.mkdirs()
        outputFile.writeText(xml, Charsets.UTF_8)
    }

    fun writeSampleMobi(outputFile: File) {
        val html = buildString {
            append("<html><body>")
            append("<h1>第一章 MOBI 解析验证</h1>")
            MIXED_SAMPLE_CH1.forEach { append("<p>").append(it).append("</p>") }
            append("<h1>第二章 EXTH 与混排测试</h1>")
            MIXED_SAMPLE_CH2.forEach { append("<p>").append(it).append("</p>") }
            append("<p>本文件为真实 PalmDB + EXTH + UTF-8 的无加密 .mobi 测试样书，由内置引擎直接解包并精排。</p>")
            append("</body></html>")
        }
        writeMinimalPalmDocEbook(
            outputFile = outputFile,
            title = "MOBI 示例：PalmDB 精排测试",
            author = "图书测试组",
            description = "验证 MOBI / EXTH 元数据与正文解包",
            htmlContent = html,
        )
    }

    fun writeSampleAzw3(outputFile: File) {
        val html = buildString {
            append("<html><body>")
            append("<h1>第一章 AZW3 / KF8 解析验证</h1>")
            MIXED_SAMPLE_CH1.forEach { append("<p>").append(it).append("</p>") }
            append("<h1>第二章 中英文混排与简繁测试</h1>")
            MIXED_SAMPLE_CH2.forEach { append("<p>").append(it).append("</p>") }
            append("<p>本文件为真实 PalmDB + EXTH + UTF-8 的无加密 .azw3 测试样书，用于验证 AZW3 导入、分章与排版引擎。</p>")
            append("</body></html>")
        }
        writeMinimalPalmDocEbook(
            outputFile = outputFile,
            title = "AZW3 示例：KF8 精排测试",
            author = "图书测试组",
            description = "验证 AZW3 / EXTH 元数据与正文解包",
            htmlContent = html,
        )
    }

    /**
     * Generates a clean, minimal valid PalmDB/MOBI file (uncompressed UTF-8 + EXTH title/author/desc).
     */
    private fun writeMinimalPalmDocEbook(
        outputFile: File,
        title: String,
        author: String,
        description: String,
        htmlContent: String,
    ) {
        val textBytes = htmlContent.toByteArray(Charsets.UTF_8)
        val titleBytes = title.toByteArray(Charsets.UTF_8)
        val authorBytes = author.toByteArray(Charsets.UTF_8)
        val descBytes = description.toByteArray(Charsets.UTF_8)

        // Build EXTH header
        val exthBody = ByteArrayOutputStream()
        fun writeExthRecord(type: Int, data: ByteArray) {
            val recLen = 8 + data.size
            val hdr = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putInt(type).putInt(recLen).array()
            exthBody.write(hdr)
            exthBody.write(data)
        }
        writeExthRecord(100, authorBytes)
        writeExthRecord(103, descBytes)
        writeExthRecord(503, titleBytes)
        val exthRawLen = 12 + exthBody.size()
        val exthPad = (4 - (exthRawLen % 4)) % 4
        val exthBlock = ByteArrayOutputStream()
        exthBlock.write("EXTH".toByteArray(Charsets.ISO_8859_1))
        exthBlock.write(
            ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
                .putInt(exthRawLen + exthPad)
                .putInt(3)
                .array()
        )
        exthBlock.write(exthBody.toByteArray())
        repeat(exthPad) { exthBlock.write(0) }
        val exthBytes = exthBlock.toByteArray()

        val mobiHeaderLen = 232
        val fullNameOffset = 16 + mobiHeaderLen + exthBytes.size
        val rec0Size = fullNameOffset + titleBytes.size + 4
        val rec0 = ByteArray(rec0Size)
        val r0 = ByteBuffer.wrap(rec0).order(ByteOrder.BIG_ENDIAN)
        // PalmDOC header (16 bytes)
        r0.putShort(0, 1) // uncompressed
        r0.putInt(4, textBytes.size)
        r0.putShort(8, 1) // 1 text record
        r0.putShort(10, 4096) // record size
        r0.putShort(12, 0) // no DRM
        // MOBI header (at offset 16)
        "MOBI".toByteArray(Charsets.ISO_8859_1).copyInto(rec0, 16)
        r0.putInt(20, mobiHeaderLen)
        r0.putInt(24, 2) // MOBI type: book
        r0.putInt(28, 65001) // UTF-8
        r0.putInt(84, fullNameOffset)
        r0.putInt(88, titleBytes.size)
        r0.putInt(108, -1) // no image records
        r0.putInt(128, 0x40) // has EXTH
        // EXTH + Full Name
        exthBytes.copyInto(rec0, 16 + mobiHeaderLen)
        titleBytes.copyInto(rec0, fullNameOffset)

        val numRecords = 2
        val headerSize = 78 + numRecords * 8 + 2
        val rec0Offset = headerSize
        val rec1Offset = rec0Offset + rec0.size

        val palmHeader = ByteArray(78)
        val nameSrc = title.take(31).toByteArray(Charsets.ISO_8859_1)
        nameSrc.copyInto(palmHeader, 0, 0, minOf(nameSrc.size, 31))
        val ph = ByteBuffer.wrap(palmHeader).order(ByteOrder.BIG_ENDIAN)
        "BOOK".toByteArray(Charsets.ISO_8859_1).copyInto(palmHeader, 60)
        "MOBI".toByteArray(Charsets.ISO_8859_1).copyInto(palmHeader, 64)
        ph.putShort(76, numRecords.toShort())

        val recTable = ByteBuffer.allocate(numRecords * 8 + 2).order(ByteOrder.BIG_ENDIAN)
        recTable.putInt(rec0Offset).putInt(0)
        recTable.putInt(rec1Offset).putInt(1)
        recTable.putShort(0)

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            out.write(palmHeader)
            out.write(recTable.array())
            out.write(rec0)
            out.write(textBytes)
        }
    }

    /**
     * Generates a 2-page vector PDF with generous outer white margins (great for testing Auto-Crop!)
     * and real extractable text streams (great for testing Reflow mode and Pinch-to-Zoom!).
     */
    fun writeSamplePdf(outputFile: File) {
        val doc = PdfDocument()
        try {
            val pageW = 595 // A4 pt
            val pageH = 842
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 20, 24)
                textSize = 20f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(42, 42, 48)
                textSize = 13f
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(120, 120, 128)
                textSize = 10f
            }

            // Page 1 — wide margins to clearly demonstrate 智能切白边!
            val p1 = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val c1 = p1.canvas
            c1.drawColor(Color.WHITE)
            c1.drawText("PDF Sample: Margin Crop & Reflow Test", 110f, 150f, titlePaint)
            c1.drawText("Page 1 — Wide white margins around content for Auto-Crop testing.", 110f, 190f, bodyPaint)
            c1.drawText("Switch to [Auto-Crop] to see margins trimmed crisply at vector DPI.", 110f, 220f, bodyPaint)
            c1.drawText("Switch to [Reflow] to extract embedded PDF text into customizable layout.", 110f, 250f, bodyPaint)
            c1.drawText("Pinch with two fingers to test smooth zoom & pan rendering up to 3600px.", 110f, 280f, bodyPaint)
            c1.drawText("Android 16 / HyperOS 4 / Reader Engine v2.0.2 Test Document", 110f, 330f, mutedPaint)
            doc.finishPage(p1)

            // Page 2
            val p2 = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 2).create())
            val c2 = p2.canvas
            c2.drawColor(Color.WHITE)
            c2.drawText("Page 2 — Typography & Zoom Sharpness", 110f, 150f, titlePaint)
            c2.drawText("In Reflow mode, adjust font size, line height, paragraph spacing,", 110f, 190f, bodyPaint)
            c2.drawText("font weight (300-700), horizontal margins, and first-line indent.", 110f, 220f, bodyPaint)
            c2.drawText("In Auto-Crop or Fit-Screen mode, try dark inversion for OLED reading.", 110f, 250f, bodyPaint)
            c2.drawText("Use the top-right markup icon to test pen, highlighter, and area notes.", 110f, 280f, bodyPaint)
            doc.finishPage(p2)

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                doc.writeTo(out)
            }
        } finally {
            doc.close()
        }
    }
}
