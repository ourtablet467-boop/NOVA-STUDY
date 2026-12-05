package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.domain.model.ImportSourcePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface FileIngestionResult {
    data class Success(
        val pages: List<ImportSourcePage>,
        val extractedPlainText: String? = null
    ) : FileIngestionResult

    data class Failure(val userMessage: String) : FileIngestionResult
}

/**
 * Copies user-selected gallery photos, PDFs, text files, and CameraX captures into
 * private app storage (`filesDir/planner_imports/`) with EXIF orientation normalization,
 * aspect-preserving scaling, and deterministic cleanup so external URIs or temp caches don't leak.
 */
class PlannerFileStorage(private val context: Context) {

    private val importsDir: File
        get() = File(context.filesDir, "planner_imports").apply { if (!exists()) mkdirs() }

    fun createCameraOutputFile(jobId: String): File {
        val jobDir = File(importsDir, jobId).apply { if (!exists()) mkdirs() }
        return File(jobDir, "camera_${UUID.randomUUID().toString().take(8)}.jpg")
    }

    suspend fun normalizeCapturedPhoto(
        jobId: String,
        sourceFile: File,
        pageIndex: Int
    ): FileIngestionResult = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                return@withContext FileIngestionResult.Failure("Captured photo file is empty.")
            }
            val rotation = readExifRotation(sourceFile.absolutePath)
            val decoded = decodeSampledBitmap(sourceFile.absolutePath, MAX_EXPORT_DIM)
                ?: return@withContext FileIngestionResult.Failure("Could not decode captured photo.")
            val oriented = rotateBitmapIfNeeded(decoded, rotation)
            val scaled = scaleBitmapPreservingAspect(oriented, MAX_EXPORT_DIM)

            val jobDir = File(importsDir, jobId).apply { if (!exists()) mkdirs() }
            val normalizedFile = File(jobDir, "page_${pageIndex}_${UUID.randomUUID().toString().take(6)}.jpg")
            FileOutputStream(normalizedFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (sourceFile.absolutePath != normalizedFile.absolutePath) {
                sourceFile.delete()
            }
            val w = scaled.width
            val h = scaled.height
            if (scaled !== oriented) scaled.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            FileIngestionResult.Success(
                pages = listOf(
                    ImportSourcePage(
                        id = "pg_${UUID.randomUUID().toString().take(8)}",
                        pageIndex = pageIndex,
                        displayName = "Captured Photo ${pageIndex + 1}",
                        localFilePath = normalizedFile.absolutePath,
                        mimeType = "image/jpeg",
                        widthPx = w,
                        heightPx = h,
                        rotationDegrees = 0,
                        isPdfPage = false
                    )
                )
            )
        } catch (e: Exception) {
            FileIngestionResult.Failure("Failed to process photo: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    suspend fun rotateSavedPageClockwise(page: ImportSourcePage): ImportSourcePage? =
        withContext(Dispatchers.IO) {
            try {
                val file = File(page.localFilePath)
                if (!file.exists()) return@withContext null
                val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
                val rotated = rotateBitmapIfNeeded(bitmap, 90)
                FileOutputStream(file).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                val newW = rotated.width
                val newH = rotated.height
                if (rotated !== bitmap) rotated.recycle()
                bitmap.recycle()
                page.copy(
                    widthPx = newW,
                    heightPx = newH,
                    rotationDegrees = (page.rotationDegrees + 90) % 360
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun ingestImageUris(
        jobId: String,
        uris: List<Uri>,
        startIndex: Int,
        isScreenshotHint: Boolean = false
    ): FileIngestionResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext FileIngestionResult.Failure("No images selected.")
        val jobDir = File(importsDir, jobId).apply { if (!exists()) mkdirs() }
        val resultPages = mutableListOf<ImportSourcePage>()

        for ((offset, uri) in uris.withIndex()) {
            try {
                val displayName = resolveDisplayName(uri) ?: "Image ${startIndex + offset + 1}"
                val tempCopy = File(jobDir, "raw_${UUID.randomUUID().toString().take(8)}")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempCopy).use { output -> input.copyTo(output) }
                } ?: continue

                val rotation = readExifRotation(tempCopy.absolutePath)
                val decoded = decodeSampledBitmap(tempCopy.absolutePath, MAX_EXPORT_DIM)
                if (decoded == null) {
                    tempCopy.delete()
                    continue
                }
                val oriented = rotateBitmapIfNeeded(decoded, rotation)
                val scaled = scaleBitmapPreservingAspect(oriented, MAX_EXPORT_DIM)
                val finalFile = File(jobDir, "page_${startIndex + offset}_${UUID.randomUUID().toString().take(6)}.jpg")
                FileOutputStream(finalFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                tempCopy.delete()
                val w = scaled.width
                val h = scaled.height
                if (scaled !== oriented) scaled.recycle()
                if (oriented !== decoded) oriented.recycle()
                decoded.recycle()

                resultPages += ImportSourcePage(
                    id = "pg_${UUID.randomUUID().toString().take(8)}",
                    pageIndex = startIndex + resultPages.size,
                    displayName = displayName,
                    localFilePath = finalFile.absolutePath,
                    mimeType = "image/jpeg",
                    widthPx = w,
                    heightPx = h,
                    isPdfPage = false
                )
            } catch (_: Exception) {
                // Continue ingesting remaining valid selections
            }
        }

        if (resultPages.isEmpty()) {
            FileIngestionResult.Failure(
                if (isScreenshotHint) "Could not read selected screenshots."
                else "Could not decode selected image(s). Try PNG or JPEG."
            )
        } else {
            FileIngestionResult.Success(pages = resultPages)
        }
    }

    suspend fun ingestDocumentUri(
        jobId: String,
        uri: Uri,
        startIndex: Int
    ): FileIngestionResult = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val displayName = resolveDisplayName(uri) ?: "Document"
        val isTextDoc = mime.startsWith("text/") ||
            displayName.endsWith(".txt", ignoreCase = true) ||
            displayName.endsWith(".md", ignoreCase = true) ||
            displayName.endsWith(".csv", ignoreCase = true)

        if (isTextDoc) {
            return@withContext try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                }?.trim().orEmpty()
                if (text.isBlank()) {
                    FileIngestionResult.Failure("Selected text file is empty.")
                } else {
                    FileIngestionResult.Success(
                        pages = emptyList(),
                        extractedPlainText = text.take(15_000)
                    )
                }
            } catch (e: Exception) {
                FileIngestionResult.Failure("Unable to read text document: ${e.localizedMessage ?: "Unknown error"}")
            }
        }

        if (mime.startsWith("image/")) {
            return@withContext ingestImageUris(jobId, listOf(uri), startIndex)
        }

        val isPdf = mime == "application/pdf" || displayName.endsWith(".pdf", ignoreCase = true)
        if (!isPdf) {
            return@withContext FileIngestionResult.Failure(
                "Unsupported file format ($displayName). Please choose a PDF, image, screenshot, or .txt note."
            )
        }

        val jobDir = File(importsDir, jobId).apply { if (!exists()) mkdirs() }
        val localPdf = File(jobDir, "source_${UUID.randomUUID().toString().take(6)}.pdf")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(localPdf).use { out -> input.copyTo(out) }
            } ?: return@withContext FileIngestionResult.Failure("Cannot open selected PDF.")

            if (localPdf.length() == 0L) {
                localPdf.delete()
                return@withContext FileIngestionResult.Failure("Selected PDF file is empty (0 bytes).")
            }

            val pfd = ParcelFileDescriptor.open(localPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderedPages = mutableListOf<ImportSourcePage>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount == 0) {
                        return@withContext FileIngestionResult.Failure("PDF contains zero readable pages.")
                    }
                    val maxPages = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                    for (idx in 0 until maxPages) {
                        renderer.openPage(idx).use { page ->
                            val scale = minOf(
                                MAX_EXPORT_DIM.toFloat() / page.width.coerceAtLeast(1),
                                MAX_EXPORT_DIM.toFloat() / page.height.coerceAtLeast(1),
                                2.0f
                            ).coerceAtLeast(1.0f)
                            val w = (page.width * scale).toInt().coerceIn(400, MAX_EXPORT_DIM)
                            val h = (page.height * scale).toInt().coerceIn(400, MAX_EXPORT_DIM)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val pageFile = File(jobDir, "pdf_p${idx + 1}_${UUID.randomUUID().toString().take(5)}.jpg")
                            FileOutputStream(pageFile).use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                            }
                            bmp.recycle()

                            renderedPages += ImportSourcePage(
                                id = "pg_${UUID.randomUUID().toString().take(8)}",
                                pageIndex = startIndex + idx,
                                displayName = "$displayName (Page ${idx + 1}/${renderer.pageCount})",
                                localFilePath = pageFile.absolutePath,
                                mimeType = "image/jpeg",
                                widthPx = w,
                                heightPx = h,
                                isPdfPage = true
                            )
                        }
                    }
                }
            }
            localPdf.delete()
            if (renderedPages.isEmpty()) {
                FileIngestionResult.Failure("No readable pages found inside PDF.")
            } else {
                FileIngestionResult.Success(pages = renderedPages)
            }
        } catch (_: SecurityException) {
            localPdf.delete()
            FileIngestionResult.Failure("This PDF is password-protected or encrypted. Export an unlocked copy or take a screenshot of the pages.")
        } catch (e: Exception) {
            localPdf.delete()
            FileIngestionResult.Failure("PDF could not be opened (${e.localizedMessage ?: "corrupt or unsupported PDF"}). Try taking a screenshot.")
        }
    }

    suspend fun loadBitmapsForPages(pages: List<ImportSourcePage>): List<Pair<String, Bitmap>> =
        withContext(Dispatchers.IO) {
            pages.mapNotNull { page ->
                val bmp = BitmapFactory.decodeFile(page.localFilePath) ?: return@mapNotNull null
                page.displayName to bmp
            }
        }

    fun deleteJobFiles(jobId: String) {
        val jobDir = File(importsDir, jobId)
        if (jobDir.exists()) {
            jobDir.deleteRecursively()
        }
    }

    fun deletePageFile(localPath: String) {
        runCatching { File(localPath).delete() }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun readExifRotation(path: String): Int = runCatching {
        val exif = ExifInterface(path)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    private fun decodeSampledBitmap(path: String, reqMaxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while ((opts.outWidth / sample) > reqMaxDim * 2 || (opts.outHeight / sample) > reqMaxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleBitmapPreservingAspect(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        private const val MAX_EXPORT_DIM = 1600
        private const val MAX_PDF_PAGES = 6
    }
}
