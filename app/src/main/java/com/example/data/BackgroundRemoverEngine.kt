package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import com.example.model.SegmentationMode
import com.example.model.UsedEngine
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TAG = "BackgroundRemoverEngine"

data class RawMaskResult(
    val mask: FloatArray,
    val width: Int,
    val height: Int,
    val engine: UsedEngine
)

class BackgroundRemoverEngine {

    /**
     * Produces a normalized foreground confidence mask (0f = background, 1f = subject).
     * AUTO mode tries:
     * 1) ML Kit Subject Segmentation (works on people, products, pets, objects)
     * 2) Bundled ML Kit Selfie Segmentation (100% offline, instant for portraits)
     * 3) Pure-Kotlin edge-aware Smart Edge segmentation (100% offline, instant for studio/solid backdrops)
     */
    suspend fun computeMask(
        bitmap: Bitmap,
        mode: SegmentationMode,
        sensitivity: Float
    ): RawMaskResult = withContext(Dispatchers.Default) {
        val inferenceBitmap = scaleDownForInference(bitmap, maxSide = 768)

        when (mode) {
            SegmentationMode.PORTRAIT -> {
                val selfie = trySelfieSegmentation(inferenceBitmap)
                if (selfie != null) return@withContext selfie
                return@withContext runSmartEdgeSegmentation(inferenceBitmap, sensitivity)
            }

            SegmentationMode.SMART_EDGE -> {
                return@withContext runSmartEdgeSegmentation(inferenceBitmap, sensitivity)
            }

            SegmentationMode.AUTO -> {
                // 1. Try ML Kit Subject Segmentation (Play Services module)
                val subject = trySubjectSegmentation(inferenceBitmap)
                if (subject != null) {
                    return@withContext subject
                }

                // 2. Try bundled offline ML Kit Selfie Segmentation for people
                val selfie = trySelfieSegmentation(inferenceBitmap)
                if (selfie != null) {
                    return@withContext selfie
                }

                // 3. Fallback to pure-Kotlin edge-aware backdrop removal
                return@withContext runSmartEdgeSegmentation(inferenceBitmap, sensitivity)
            }
        }
    }

    /**
     * Renders the full-resolution RGBA cutout Bitmap from the original photo and raw alpha mask.
     * Applies smooth edge feathering and light border color decontamination.
     */
    suspend fun applyMaskToBitmap(
        source: Bitmap,
        maskResult: RawMaskResult,
        edgeFeather: Float
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = source.width
        val height = source.height
        val maskW = maskResult.width
        val maskH = maskResult.height

        val smoothedMask = if (edgeFeather > 0.02f) {
            val radius = (1 + (edgeFeather * 3f).roundToInt()).coerceIn(1, 4)
            separableBoxBlur(maskResult.mask, maskW, maskH, radius)
        } else {
            maskResult.mask
        }

        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        // Contrast threshold tightens edges cleanly while preserving soft hair/fur transitions
        val lowCut = (0.14f + (1f - edgeFeather) * 0.24f).coerceIn(0.08f, 0.44f)
        val highCut = (0.86f - (1f - edgeFeather) * 0.24f).coerceIn(0.56f, 0.92f)
        val invRange = 1f / max(0.05f, highCut - lowCut)

        // Estimate average border background color for subtle halo decontamination
        val bgSample = estimateAverageBorderColor(pixels, width, height)
        val bgR = Color.red(bgSample)
        val bgG = Color.green(bgSample)
        val bgB = Color.blue(bgSample)

        val xScale = (maskW - 1).toFloat() / max(1, width - 1)
        val yScale = (maskH - 1).toFloat() / max(1, height - 1)

        for (y in 0 until height) {
            val fy = y * yScale
            val y0 = fy.toInt().coerceIn(0, maskH - 1)
            val y1 = min(y0 + 1, maskH - 1)
            val wy = fy - y0
            val invWy = 1f - wy
            val rowOffset = y * width
            val maskRow0 = y0 * maskW
            val maskRow1 = y1 * maskW

            for (x in 0 until width) {
                val fx = x * xScale
                val x0 = fx.toInt().coerceIn(0, maskW - 1)
                val x1 = min(x0 + 1, maskW - 1)
                val wx = fx - x0
                val invWx = 1f - wx

                val top = smoothedMask[maskRow0 + x0] * invWx + smoothedMask[maskRow0 + x1] * wx
                val bottom = smoothedMask[maskRow1 + x0] * invWx + smoothedMask[maskRow1 + x1] * wx
                val rawAlpha = top * invWy + bottom * wy

                // Smoothstep curve for crisp, natural anti-aliased edge
                val t = ((rawAlpha - lowCut) * invRange).coerceIn(0f, 1f)
                val alpha = t * t * (3f - 2f * t)
                val aInt = (alpha * 255f).roundToInt().coerceIn(0, 255)

                val idx = rowOffset + x
                if (aInt <= 1) {
                    pixels[idx] = Color.TRANSPARENT
                } else if (aInt >= 254) {
                    pixels[idx] = pixels[idx] or (0xFF shl 24)
                } else {
                    val p = pixels[idx]
                    val r = Color.red(p)
                    val g = Color.green(p)
                    val b = Color.blue(p)
                    // Gentle decontamination pulls semi-transparent border pixels away from backdrop spill
                    val spillStrength = (1f - alpha) * 0.45f
                    val outR = (r - (bgR - r) * spillStrength).roundToInt().coerceIn(0, 255)
                    val outG = (g - (bgG - g) * spillStrength).roundToInt().coerceIn(0, 255)
                    val outB = (b - (bgB - b) * spillStrength).roundToInt().coerceIn(0, 255)
                    pixels[idx] = Color.argb(aInt, outR, outG, outB)
                }
            }
        }

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        out
    }

    /**
     * Composites a transparent cutout onto a solid background color (used for HD export).
     */
    fun compositeWithBackground(cutout: Bitmap, backgroundColorArgb: Int?): Bitmap {
        if (backgroundColorArgb == null) return cutout
        val result = Bitmap.createBitmap(cutout.width, cutout.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(backgroundColorArgb)
        canvas.drawBitmap(cutout, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return result
    }

    private suspend fun trySubjectSegmentation(bitmap: Bitmap): RawMaskResult? {
        return try {
            val result = withTimeoutOrNull(8_000L) {
                val options = SubjectSegmenterOptions.Builder()
                    .enableForegroundConfidenceMask()
                    .build()
                val segmenter = SubjectSegmentation.getClient(options)
                try {
                    val image = InputImage.fromBitmap(bitmap, 0)
                    val segResult = segmenter.process(image).awaitTask()
                    val buffer = segResult.foregroundConfidenceMask ?: return@withTimeoutOrNull null
                    buffer.rewind()
                    val w = bitmap.width
                    val h = bitmap.height
                    val total = w * h
                    if (buffer.remaining() < total) return@withTimeoutOrNull null
                    val mask = FloatArray(total)
                    buffer.get(mask, 0, total)
                    if (!isMaskUseful(mask)) return@withTimeoutOrNull null
                    RawMaskResult(mask = mask, width = w, height = h, engine = UsedEngine.SUBJECT_AI)
                } finally {
                    segmenter.close()
                }
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit Subject Segmentation unavailable, falling back", e)
            null
        }
    }

    private suspend fun trySelfieSegmentation(bitmap: Bitmap): RawMaskResult? {
        return try {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            val segmenter = Segmentation.getClient(options)
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val segMask = segmenter.process(image).awaitTask()
                val buffer = segMask.buffer
                buffer.rewind()
                val w = segMask.width
                val h = segMask.height
                val total = w * h
                val mask = FloatArray(total)
                for (i in 0 until total) {
                    if (buffer.remaining() >= 4) {
                        mask[i] = buffer.float.coerceIn(0f, 1f)
                    }
                }
                if (!isMaskUseful(mask)) return null
                RawMaskResult(mask = mask, width = w, height = h, engine = UsedEngine.PORTRAIT_AI)
            } finally {
                segmenter.close()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit Selfie Segmentation unavailable, falling back", e)
            null
        }
    }

    /**
     * Pure-Kotlin edge-aware studio/backdrop remover:
     * 1. Clusters dominant border colors (handles subtle studio gradients & floor/wall splits).
     * 2. Computes local Sobel gradient magnitude to guard crisp subject silhouettes.
     * 3. Runs border-seeded flood fill using perceptual color distance + edge penalty.
     * 4. Refines mask with soft matte transition for semi-border pixels.
     */
    private fun runSmartEdgeSegmentation(bitmap: Bitmap, sensitivity: Float): RawMaskResult {
        val w = bitmap.width
        val h = bitmap.height
        val total = w * h
        val pixels = IntArray(total)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Extract RGB floats
        val rArr = FloatArray(total)
        val gArr = FloatArray(total)
        val bArr = FloatArray(total)
        for (i in 0 until total) {
            val p = pixels[i]
            rArr[i] = ((p shr 16) and 0xFF).toFloat()
            gArr[i] = ((p shr 8) and 0xFF).toFloat()
            bArr[i] = (p and 0xFF).toFloat()
        }

        // Sample border pixels to build a palette of dominant background clusters
        val bgPalette = extractBorderPalette(rArr, gArr, bArr, w, h, maxClusters = 6)

        // Compute normalized Sobel gradient magnitude so edges block flood bleed
        val edgeMag = FloatArray(total)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val l = row + x - 1
                val r = row + x + 1
                val u = row - w + x
                val d = row + w + x
                val gx = abs(rArr[r] - rArr[l]) + abs(gArr[r] - gArr[l]) + abs(bArr[r] - bArr[l])
                val gy = abs(rArr[d] - rArr[u]) + abs(gArr[d] - gArr[u]) + abs(bArr[d] - bArr[u])
                edgeMag[row + x] = ((gx + gy) / 3f).coerceIn(0f, 255f)
            }
        }

        // Map user sensitivity (0..1) to perceptual distance thresholds
        val baseThreshold = 26f + sensitivity * 58f
        val edgeBarrier = 18f + (1f - sensitivity) * 32f
        val softBand = 16f + sensitivity * 20f

        val visited = BooleanArray(total)
        val isBg = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        fun seed(idx: Int) {
            if (!visited[idx]) {
                visited[idx] = true
                val dist = minDistanceToPalette(rArr[idx], gArr[idx], bArr[idx], bgPalette)
                if (dist <= baseThreshold * 1.25f) {
                    isBg[idx] = true
                    queue[tail++] = idx
                }
            }
        }

        // Seed all 4 borders
        for (x in 0 until w) {
            seed(x)
            seed((h - 1) * w + x)
        }
        for (y in 0 until h) {
            seed(y * w)
            seed(y * w + (w - 1))
        }

        // 4-connected edge-aware flood fill
        val localThreshold = 14f + sensitivity * 22f
        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % w
            val cy = cur / w
            val cr = rArr[cur]
            val cg = gArr[cur]
            val cb = bArr[cur]

            // Check 4 neighbors
            if (cx > 0) {
                val n = cur - 1
                if (!visited[n] && canFlood(n, cr, cg, cb, rArr, gArr, bArr, edgeMag, bgPalette, baseThreshold, localThreshold, edgeBarrier)) {
                    visited[n] = true
                    isBg[n] = true
                    queue[tail++] = n
                }
            }
            if (cx < w - 1) {
                val n = cur + 1
                if (!visited[n] && canFlood(n, cr, cg, cb, rArr, gArr, bArr, edgeMag, bgPalette, baseThreshold, localThreshold, edgeBarrier)) {
                    visited[n] = true
                    isBg[n] = true
                    queue[tail++] = n
                }
            }
            if (cy > 0) {
                val n = cur - w
                if (!visited[n] && canFlood(n, cr, cg, cb, rArr, gArr, bArr, edgeMag, bgPalette, baseThreshold, localThreshold, edgeBarrier)) {
                    visited[n] = true
                    isBg[n] = true
                    queue[tail++] = n
                }
            }
            if (cy < h - 1) {
                val n = cur + w
                if (!visited[n] && canFlood(n, cr, cg, cb, rArr, gArr, bArr, edgeMag, bgPalette, baseThreshold, localThreshold, edgeBarrier)) {
                    visited[n] = true
                    isBg[n] = true
                    queue[tail++] = n
                }
            }
        }

        // Build continuous soft alpha mask from flood result
        val mask = FloatArray(total)
        for (i in 0 until total) {
            if (isBg[i]) {
                mask[i] = 0f
            } else {
                val dist = minDistanceToPalette(rArr[i], gArr[i], bArr[i], bgPalette)
                // Softly attenuate pixels very close to the background boundary
                val touchesBg = hasBgNeighbor(i, w, h, isBg)
                mask[i] = if (touchesBg && dist < baseThreshold + softBand) {
                    ((dist - (baseThreshold - 10f)) / (softBand + 10f)).coerceIn(0.15f, 1f)
                } else {
                    1f
                }
            }
        }

        val refined = separableBoxBlur(mask, w, h, radius = 1)
        return RawMaskResult(mask = refined, width = w, height = h, engine = UsedEngine.SMART_EDGE)
    }

    private fun hasBgNeighbor(idx: Int, w: Int, h: Int, isBg: BooleanArray): Boolean {
        val x = idx % w
        val y = idx / w
        if (x > 0 && isBg[idx - 1]) return true
        if (x < w - 1 && isBg[idx + 1]) return true
        if (y > 0 && isBg[idx - w]) return true
        if (y < h - 1 && isBg[idx + w]) return true
        return false
    }

    private fun canFlood(
        n: Int,
        cr: Float,
        cg: Float,
        cb: Float,
        rArr: FloatArray,
        gArr: FloatArray,
        bArr: FloatArray,
        edgeMag: FloatArray,
        palette: List<FloatArray>,
        baseThreshold: Float,
        localThreshold: Float,
        edgeBarrier: Float
    ): Boolean {
        val nr = rArr[n]
        val ng = gArr[n]
        val nb = bArr[n]
        val localDist = perceptualDist(cr, cg, cb, nr, ng, nb)
        val paletteDist = minDistanceToPalette(nr, ng, nb, palette)
        if (paletteDist > baseThreshold) return false
        if (edgeMag[n] > edgeBarrier && localDist > localThreshold * 0.7f) return false
        return localDist <= localThreshold || paletteDist <= baseThreshold * 0.72f
    }

    private fun extractBorderPalette(
        rArr: FloatArray,
        gArr: FloatArray,
        bArr: FloatArray,
        w: Int,
        h: Int,
        maxClusters: Int
    ): List<FloatArray> {
        val step = max(2, min(w, h) / 48)
        val samples = ArrayList<FloatArray>()
        val strip = max(2, min(w, h) / 40)

        for (x in 0 until w step step) {
            for (dy in 0 until strip step 2) {
                val top = dy * w + x
                val bot = (h - 1 - dy) * w + x
                samples.add(floatArrayOf(rArr[top], gArr[top], bArr[top]))
                samples.add(floatArrayOf(rArr[bot], gArr[bot], bArr[bot]))
            }
        }
        for (y in 0 until h step step) {
            for (dx in 0 until strip step 2) {
                val left = y * w + dx
                val right = y * w + (w - 1 - dx)
                samples.add(floatArrayOf(rArr[left], gArr[left], bArr[left]))
                samples.add(floatArrayOf(rArr[right], gArr[right], bArr[right]))
            }
        }

        if (samples.isEmpty()) return listOf(floatArrayOf(255f, 255f, 255f))

        // Greedy color quantization clustering
        val centroids = ArrayList<FloatArray>()
        val counts = ArrayList<Int>()
        val clusterRadius = 26f

        for (s in samples) {
            var bestIdx = -1
            var bestDist = clusterRadius
            for (i in centroids.indices) {
                val d = perceptualDist(s[0], s[1], s[2], centroids[i][0], centroids[i][1], centroids[i][2])
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) {
                val c = centroids[bestIdx]
                val n = counts[bestIdx]
                val newN = n + 1
                c[0] = (c[0] * n + s[0]) / newN
                c[1] = (c[1] * n + s[1]) / newN
                c[2] = (c[2] * n + s[2]) / newN
                counts[bestIdx] = newN
            } else {
                centroids.add(floatArrayOf(s[0], s[1], s[2]))
                counts.add(1)
            }
        }

        val ranked = centroids.indices.sortedByDescending { counts[it] }
        return ranked.take(maxClusters).map { centroids[it] }
    }

    private fun minDistanceToPalette(r: Float, g: Float, b: Float, palette: List<FloatArray>): Float {
        var best = Float.MAX_VALUE
        for (c in palette) {
            val d = perceptualDist(r, g, b, c[0], c[1], c[2])
            if (d < best) best = d
        }
        return best
    }

    // Fast redmean perceptual RGB distance approximation
    private fun perceptualDist(
        r1: Float, g1: Float, b1: Float,
        r2: Float, g2: Float, b2: Float
    ): Float {
        val dr = r1 - r2
        val dg = g1 - g2
        val db = b1 - b2
        val rMean = (r1 + r2) * 0.5f
        val wr = 2f + rMean / 256f
        val wg = 4f
        val wb = 2f + (255f - rMean) / 256f
        return sqrt((wr * dr * dr + wg * dg * dg + wb * db * db) / 3f)
    }

    private fun isMaskUseful(mask: FloatArray): Boolean {
        if (mask.isEmpty()) return false
        var fgCount = 0
        for (v in mask) {
            if (v > 0.5f) fgCount++
        }
        val ratio = fgCount.toFloat() / mask.size
        // Reject completely empty or completely solid masks
        return ratio in 0.04f..0.96f
    }

    private fun separableBoxBlur(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val temp = FloatArray(src.size)
        val out = FloatArray(src.size)
        val window = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (k in -radius..radius) {
                sum += src[row + k.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                temp[row + x] = sum / window
                val outIdx = (x - radius).coerceIn(0, w - 1)
                val inIdx = (x + radius + 1).coerceIn(0, w - 1)
                sum += src[row + inIdx] - src[row + outIdx]
            }
        }

        // Vertical pass
        for (x in 0 until w) {
            var sum = 0f
            for (k in -radius..radius) {
                sum += temp[k.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                out[y * w + x] = sum / window
                val outIdx = (y - radius).coerceIn(0, h - 1)
                val inIdx = (y + radius + 1).coerceIn(0, h - 1)
                sum += temp[inIdx * w + x] - temp[outIdx * w + x]
            }
        }
        return out
    }

    private fun estimateAverageBorderColor(pixels: IntArray, w: Int, h: Int): Int {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val step = max(1, min(w, h) / 40)

        fun add(idx: Int) {
            val p = pixels[idx]
            rSum += (p shr 16) and 0xFF
            gSum += (p shr 8) and 0xFF
            bSum += p and 0xFF
            count++
        }

        for (x in 0 until w step step) {
            add(x)
            add((h - 1) * w + x)
        }
        for (y in 0 until h step step) {
            add(y * w)
            add(y * w + (w - 1))
        }
        if (count == 0L) return Color.WHITE
        return Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
    }

    private fun scaleDownForInference(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longest
        val newW = max(1, (w * ratio).roundToInt())
        val newH = max(1, (h * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
