package app.cadence.android.data.parser

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 基于 `pdfbox-android` 的纯本地离线 PDF 坐标级文本提取器。
 */
@Singleton
class PdfScheduleExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val initialized = AtomicBoolean(false)

    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
    }

    suspend fun extractAndParse(uri: Uri): Result<PdfParseResult> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: error("无法打开所选 PDF 文件")

            inputStream.use { stream ->
                PDDocument.load(stream).use { doc ->
                    val pageCount = doc.numberOfPages
                    if (pageCount <= 0) {
                        error("PDF 文件不包含任何页面")
                    }
                    val pages = ArrayList<PdfPageData>(pageCount)
                    for (pageIdx in 0 until pageCount) {
                        val page = doc.getPage(pageIdx)
                        val mediaBox = page.mediaBox
                        val tokens = mutableListOf<PdfTextToken>()

                        val stripper = object : PDFTextStripper() {
                            init {
                                sortByPosition = true
                                startPage = pageIdx + 1
                                endPage = pageIdx + 1
                            }

                            override fun writeString(
                                text: String?,
                                textPositions: MutableList<TextPosition>?,
                            ) {
                                if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
                                val minX = textPositions.minOf { it.xDirAdj }
                                val maxX = textPositions.maxOf { it.xDirAdj + it.widthDirAdj }
                                val minY = textPositions.minOf { it.yDirAdj - it.heightDir }
                                val maxY = textPositions.maxOf { it.yDirAdj }
                                tokens.add(
                                    PdfTextToken(
                                        pageIndex = pageIdx,
                                        text = text,
                                        x = minX,
                                        y = minY,
                                        width = (maxX - minX).coerceAtLeast(1f),
                                        height = (maxY - minY).coerceAtLeast(1f),
                                    ),
                                )
                            }
                        }
                        stripper.writeText(doc, StringWriter())

                        pages.add(
                            PdfPageData(
                                pageIndex = pageIdx,
                                pageWidth = mediaBox.width,
                                pageHeight = mediaBox.height,
                                tokens = tokens,
                            ),
                        )
                    }
                    ScheduleTextParser.parsePages(pages)
                }
            }
        }
    }
}
