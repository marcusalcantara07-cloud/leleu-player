package com.leleu.player.data.cover

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import androidx.annotation.RequiresApi
import com.leleu.player.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Variantes de resolução para evitar tanto o desperdício de memória nas listas
 * quanto a perda de nitidez por upscaling na capa grande do player.
 */
enum class CoverSize(val maxPx: Int) {
    /** Miniaturas (42-48dp): 256px cobre até xxxhdpi sem excesso de RAM. */
    THUMB(256),
    /** Capa principal do player (~336dp): 1024px evita upscaling em telas 1080p+. */
    LARGE(1024)
}

/**
 * Capas incorporadas nos arquivos de áudio.
 *
 * Desempenho e qualidade:
 * - cache separado por variante de tamanho ([CoverSize.THUMB] e [CoverSize.LARGE]);
 * - acerto no cache é respondido na hora, sem trocar de thread;
 * - cada faixa tem no máximo uma decodificação em andamento por tamanho;
 * - no máximo duas decodificações simultâneas;
 * - não amplia capas originalmente menores que o alvo (sem upscaling artificial).
 */
class CoverRepository(context: Context) {

    private val appContext = context.applicationContext

    private val cacheBytes: Int = minOf(
        24L * 1024L * 1024L,
        Runtime.getRuntime().maxMemory() / 8L
    ).toInt()

    private val covers = object : LruCache<CoverCacheKey, Bitmap>(cacheBytes) {
        override fun sizeOf(key: CoverCacheKey, value: Bitmap): Int = value.allocationByteCount
    }

    private val missing = object : LruCache<Long, Boolean>(2 shl 10) {
        override fun sizeOf(key: Long, value: Boolean): Int = 1
    }

    private val decodePermits = Semaphore(2)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val inFlight = HashMap<CoverCacheKey, InFlightEntry>()

    /**
     * Consulta síncrona ao cache em memória, sem suspender nem trocar de thread.
     * Evita compor o placeholder por um quadro quando a capa já está pronta.
     */
    @Suppress("UNUSED_PARAMETER")
    fun peek(
        albumId: Long,
        songId: Long,
        size: CoverSize = CoverSize.THUMB
    ): Bitmap? = covers.get(cacheKey(songId, size))

    fun isKnownMissing(songId: Long): Boolean = missing.get(songId) != null

    /**
     * Devolve o bitmap do cache ou aguarda a decodificação compartilhada.
     * Quando todos os interessados são cancelados (ex.: fling rápido na lista),
     * a decodificação pendente também é cancelada para não congestionar os
     * itens visíveis no destino do scroll.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun load(
        albumId: Long,
        songId: Long,
        size: CoverSize = CoverSize.THUMB
    ): Bitmap? {
        val cacheKey = cacheKey(songId, size)

        covers.get(cacheKey)?.let { return it }
        if (missing.get(songId) != null) return null

        val entry = synchronized(lock) {
            val existing = inFlight[cacheKey]
            if (existing != null && !existing.deferred.isCancelled) {
                existing.waiters++
                existing
            } else {
                val created = InFlightEntry(
                    deferred = scope.async(start = CoroutineStart.LAZY) {
                        try {
                            decode(cacheKey, songId)
                        } finally {
                            synchronized(lock) {
                                if (inFlight[cacheKey]?.deferred === coroutineContext[kotlinx.coroutines.Job]) {
                                    inFlight.remove(cacheKey)
                                }
                            }
                        }
                    },
                    waiters = 1
                )
                inFlight[cacheKey] = created
                created.deferred.start()
                created
            }
        }

        return try {
            entry.deferred.await()
        } finally {
            synchronized(lock) {
                entry.waiters--
                if (entry.waiters <= 0 && !entry.deferred.isCompleted) {
                    if (inFlight[cacheKey] === entry) {
                        inFlight.remove(cacheKey)
                    }
                    entry.deferred.cancel()
                }
            }
        }
    }

    private fun cacheKey(songId: Long, size: CoverSize): CoverCacheKey =
        CoverCacheKey(songId, size)

    /**
     * Invalida capas em cache de uma música após modificação ou remoção no MediaStore.
     */
    @Suppress("UNUSED_PARAMETER")
    fun evict(albumId: Long, songId: Long) {
        missing.remove(songId)
        for (size in CoverSize.entries) {
            covers.remove(cacheKey(songId, size))
        }
    }

    fun clear() {
        covers.evictAll()
        missing.evictAll()
    }

    private suspend fun decode(cacheKey: CoverCacheKey, songId: Long): Bitmap? =
        decodePermits.withPermit {
            currentCoroutineContext().ensureActive()

            covers.get(cacheKey)?.let { return@withPermit it }
            if (missing.get(songId) != null) return@withPermit null

            val start = SystemClock.elapsedRealtime()
            val bitmap = decodeEmbeddedPicture(songId, cacheKey.size.maxPx)

            if (bitmap != null) {
                covers.put(cacheKey, bitmap)
            } else {
                missing.put(songId, true)
            }

            if (BuildConfig.DEBUG) {
                val elapsed = SystemClock.elapsedRealtime() - start
                Log.d(
                    "LeleuPerf",
                    "Capa música=$songId size=${cacheKey.size.name}: " +
                        (if (bitmap != null) "${bitmap.width}x${bitmap.height}" else "ausente") +
                        " em ${elapsed}ms"
                )
            }

            bitmap
        }

    private fun decodeEmbeddedPicture(songId: Long, targetPx: Int): Bitmap? {
        val uri: Uri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            songId
        )
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            val bytes = retriever.embeddedPicture ?: return null
            decodeSampled(bytes, targetPx)
        } catch (error: Exception) {
            if (BuildConfig.DEBUG) Log.d("LeleuPerf", "Capa falhou música=$songId: ${error.message}")
            null
        } catch (error: OutOfMemoryError) {
            covers.evictAll()
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampled(bytes: ByteArray, targetPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { decodeWithImageDecoder(bytes, targetPx) }.getOrNull()?.let { return it }
        }
        return decodeWithBitmapFactory(bytes, targetPx)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(bytes: ByteArray, targetPx: Int): Bitmap? {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false

            val width = info.size.width
            val height = info.size.height
            val longest = max(width, height)
            if (longest > targetPx) {
                val scale = targetPx.toFloat() / longest
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        }
    }

    private fun decodeWithBitmapFactory(bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth / (sample shl 1), bounds.outHeight / (sample shl 1)) >= targetPx) {
            sample = sample shl 1
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= targetPx) return decoded

        val scale = targetPx.toFloat() / longest
        val scaledW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
        val scaledH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
        if (scaled != decoded) decoded.recycle()
        return scaled
    }

    private data class CoverCacheKey(
        val songId: Long,
        val size: CoverSize
    )

    private class InFlightEntry(
        val deferred: Deferred<Bitmap?>,
        var waiters: Int
    )

    companion object {
        @Volatile
        private var instance: CoverRepository? = null

        fun get(context: Context): CoverRepository =
            instance ?: synchronized(this) {
                instance ?: CoverRepository(context.applicationContext).also { instance = it }
            }
    }
}
