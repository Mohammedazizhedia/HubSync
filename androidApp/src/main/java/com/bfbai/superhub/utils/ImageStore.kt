// Built with BFB.AI
package com.bfbai.superhub.utils

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bfbai.superhub.ui.MediaPermissionActivity
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.Executors

internal const val MAX_CLIPBOARD_IMAGE_BYTES = 50L * 1024L * 1024L
internal const val MAX_CLIPBOARD_IMAGE_PIXELS = 100_000_000L

internal fun isAcceptableImageBounds(width: Int, height: Int): Boolean =
    width > 0 && height > 0 &&
        width.toLong() * height.toLong() <= MAX_CLIPBOARD_IMAGE_PIXELS

internal fun sampleSizeFor(width: Int, height: Int, targetPx: Int): Int {
    if (width <= 0 || height <= 0) return 1
    val target = targetPx.coerceAtLeast(1).toLong()
    var sample = 1L
    while (maxOf(width.toLong() / (sample * 2L), height.toLong() / (sample * 2L)) >= target) {
        sample *= 2L
    }
    return sample.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

internal fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long): Long {
    require(maxBytes >= 0L) { "maxBytes must not be negative" }
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        if (total > maxBytes - count.toLong()) {
            throw IOException("Image exceeds the $maxBytes byte limit")
        }
        output.write(buffer, 0, count)
        total += count.toLong()
    }
    return total
}

/** حفظ الصور جوه التطبيق + نسخها ومشاركتها */
object ImageStore {

    // سبب آخر فشل (للتشخيص)
    @Volatile
    var lastError: String? = null

    @Volatile
    private var lastPromptAt: Long = 0L

    private fun dir(ctx: Context): File {
        val d = File(ctx.applicationContext.filesDir, "hubsync_images")
        d.mkdirs()
        return d
    }

    // هل عندنا صلاحية قراءة الصور من المعرض؟
    fun hasMediaPermission(ctx: Context): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED
    }

    // لو الصورة جاية من المعرض (MediaStore) ومفيش صلاحية: نفتح شاشة طلب الصلاحية (مرة كل دقيقة)
    private fun maybePromptMediaPermission(ctx: Context, uri: Uri): Boolean {
        if (uri.authority != "media") return false
        if (hasMediaPermission(ctx)) return false
        val now = System.currentTimeMillis()
        if (now - lastPromptAt < 60_000L) return true
        lastPromptAt = now
        Handler(Looper.getMainLooper()).post {
            try {
                val i = Intent(ctx, MediaPermissionActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            } catch (e: Exception) {
            }
        }
        return true
    }

    // بينسخ الصورة من Uri لملف جوه التطبيق. بيرجع المسار أو null لو فشل
    fun saveFromUri(ctx: Context, uri: Uri): String? {
        val app = ctx.applicationContext
        var out: File? = null
        try {
            val mime = app.contentResolver.getType(uri)
            val ext = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }
            val f = File.createTempFile("img_", ".$ext", dir(app))
            out = f
            val input = app.contentResolver.openInputStream(uri)
            if (input == null) {
                f.delete()
                lastError = "التطبيق المصدر رفض فتح الصورة"
                return null
            }
            input.use { ins ->
                f.outputStream().use { os ->
                    copyBounded(ins, os, MAX_CLIPBOARD_IMAGE_BYTES)
                }
            }

            if (!f.isFile || f.length() <= 0L) {
                f.delete()
                lastError = "الملف طلع فاضي"
                return null
            }

            // Never trust the provider MIME type alone: verify the bytes are a decodable,
            // bounded raster image before keeping them in app-private storage.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            if (!isAcceptableImageBounds(bounds.outWidth, bounds.outHeight)) {
                f.delete()
                lastError = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    "أبعاد الصورة أكبر من الحد المسموح"
                } else {
                    "الملف مش صورة صالحة (النوع: ${mime ?: "غير معروف"})"
                }
                return null
            }

            lastError = null
            return f.absolutePath
        } catch (e: SecurityException) {
            try {
                out?.delete()
            } catch (ignored: Exception) {
            }
            lastError = if (maybePromptMediaPermission(app, uri)) {
                "مفيش صلاحية قراءة الصور. فتحتلك شاشة الصلاحية، اختار السماح واسحب الصورة تاني"
            } else {
                "التطبيق المصدر ما سمحش بقراءة الصورة"
            }
            return null
        } catch (e: Exception) {
            try {
                out?.delete()
            } catch (ignored: Exception) {
            }
            lastError = if (e is IOException && e.message?.contains("limit") == true) {
                "حجم الصورة أكبر من الحد المسموح (50 ميجابايت)"
            } else {
                e.javaClass.simpleName + ": " + (e.message ?: "")
            }
            return null
        }
    }

    // بصمة محتوى الصورة (MD5): بنستخدمها عشان نعرف لو صورتين هما نفس الصورة
    fun hashOf(path: String): String? {
        return try {
            val md = MessageDigest.getInstance("MD5")
            File(path).inputStream().use { ins ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { b -> "%02x".format(b) }
        } catch (e: Exception) {
            null
        }
    }

    fun delete(path: String) {
        try {
            File(path).delete()
        } catch (e: Exception) {
        }
    }

    fun uriFor(ctx: Context, path: String): Uri =
        FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", File(path))

    fun copyImage(ctx: Context, path: String): Boolean {
        return try {
            HistoryRepository.ignoreClipUntil = System.currentTimeMillis() + 1500
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newUri(ctx.contentResolver, "hubsync-image", uriFor(ctx, path)))
            true
        } catch (e: Exception) {
            lastError = e.javaClass.simpleName + ": " + (e.message ?: "")
            false
        }
    }

    fun shareIntent(ctx: Context, path: String): Intent {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "image/*"
        i.putExtra(Intent.EXTRA_STREAM, uriFor(ctx, path))
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(i, "مشاركة الصورة")
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return chooser
    }

    fun decodeSampled(path: String, targetPx: Int): Bitmap? {
        return try {
            val b = BitmapFactory.Options()
            b.inJustDecodeBounds = true
            BitmapFactory.decodeFile(path, b)
            if (!isAcceptableImageBounds(b.outWidth, b.outHeight)) return null
            val o = BitmapFactory.Options()
            o.inSampleSize = sampleSizeFor(b.outWidth, b.outHeight, targetPx)
            BitmapFactory.decodeFile(path, o)
        } catch (t: Throwable) {
            null
        }
    }
}

/** تحميل مصغّرات الصور في الخلفية مع كاش */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 12).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val exec = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    fun load(path: String, targetPx: Int, cb: (Bitmap?) -> Unit) {
        val key = "$path@$targetPx"
        val hit = cache.get(key)
        if (hit != null) {
            cb(hit)
            return
        }
        exec.execute {
            val bmp = ImageStore.decodeSampled(path, targetPx)
            if (bmp != null) cache.put(key, bmp)
            main.post { cb(bmp) }
        }
    }
}
