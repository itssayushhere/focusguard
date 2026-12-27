package com.focusguard

import android.content.Context
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import java.io.File

/** The user's own pictures and lines for the block screens. With none, the screens show quotes. */
object BlockMedia {
    private const val LINES_KEY = "own_lines"
    private const val MAX_BYTES = 20L * 1024 * 1024

    // noBackupFilesDir: personal photos must not end up in Android's cloud backup.
    fun dir(c: Context) = File(c.noBackupFilesDir, "pictures").apply { mkdirs() }

    fun pictures(c: Context): List<File> =
        dir(c).listFiles().orEmpty().filterNot { it.name.endsWith(".tmp") }.sortedBy { it.name }

    /** Keeps a copy, so the picture stays even if the original is deleted. False if it isn't a usable picture. */
    fun add(c: Context, uri: Uri): Boolean {
        val tmp = File(dir(c), "${System.nanoTime()}.tmp")
        val ok = runCatching {
            c.contentResolver.openInputStream(uri)!!.use { input ->
                tmp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES)
                        out.write(buffer, 0, n)
                    }
                }
            }
            load(tmp, 64) != null && tmp.renameTo(File(tmp.parentFile, tmp.nameWithoutExtension))
        }.getOrDefault(false)
        if (!ok) tmp.delete()
        return ok
    }

    /** Decoded no larger than needed, so a huge photo can't run the app out of memory. GIFs come back animatable. */
    fun load(file: File, maxPx: Int): Drawable? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > maxPx) decoder.setTargetSize(
                    (info.size.width * maxPx / longest).coerceAtLeast(1), (info.size.height * maxPx / longest).coerceAtLeast(1))
            }
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            options.inSampleSize = Integer.highestOneBit((maxOf(options.outWidth, options.outHeight) / maxPx).coerceAtLeast(1))
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(file.path, options)?.let { BitmapDrawable(Resources.getSystem(), it) }
        }
    }.getOrNull()

    fun lines(c: Context): Set<String> = WatchList.prefs(c).getStringSet(LINES_KEY, null) ?: emptySet()

    fun setLines(c: Context, lines: Set<String>) = WatchList.prefs(c).edit().putStringSet(LINES_KEY, lines.toSet()).apply()

    fun message(c: Context): String = lines(c).randomOrNull() ?: Quotes.random()
}
