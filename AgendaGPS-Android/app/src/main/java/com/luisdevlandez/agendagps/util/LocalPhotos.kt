package com.luisdevlandez.agendagps.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/** Una foto del historial de trabajos de una clienta. */
data class ClientPhoto(
    val filename: String,
    val date: Long,          // Fecha del trabajo (por defecto, cuando se tomó la foto)
    val note: String? = null, // Qué se hizo (opcional)
)

/**
 * Fotos guardadas solo en este teléfono: perfil de cada clienta, historial de trabajos y perfil
 * de la dueña. No se suben a ningún servidor ni se comparten con el iPhone.
 */
class LocalPhotos(private val context: Context) {
    private val images = File(context.filesDir, "ClientImages")
    private val histories = File(context.filesDir, "ClientHistory")
    private val store = context.getSharedPreferences("fotos", Context.MODE_PRIVATE)

    /** Clave ("uid/clienta" o "uid") → archivo de la foto de perfil */
    private val _profiles = MutableStateFlow(store.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())
    val profiles: StateFlow<Map<String, String>> = _profiles

    fun file(filename: String) = File(images, filename)

    // MARK: Fotos de perfil

    fun setProfile(key: String, filename: String) {
        _profiles.value[key]?.let(::delete)
        store.edit { putString(key, filename) }
        _profiles.update { it + (key to filename) }
    }

    fun deleteProfile(key: String) {
        _profiles.value[key]?.let(::delete)
        store.edit { remove(key) }
        _profiles.update { it - key }
    }

    // MARK: Historial de trabajos

    private fun historyFile(uid: String, clientId: String) = File(histories, "$uid/$clientId.json")

    fun loadHistory(uid: String, clientId: String): List<ClientPhoto> = runCatching {
        val array = JSONArray(historyFile(uid, clientId).readText())
        List(array.length()) { i ->
            array.getJSONObject(i).run {
                ClientPhoto(getString("filename"), getLong("date"), optString("note").takeIf { it.isNotEmpty() })
            }
        }
    }.getOrDefault(emptyList())

    fun saveHistory(uid: String, clientId: String, photos: List<ClientPhoto>) {
        val array = JSONArray()
        photos.forEach { array.put(JSONObject().put("filename", it.filename).put("date", it.date).put("note", it.note)) }
        // Se escribe aparte y se renombra: si la app se cierra a medias, no se pierde la lista
        val file = historyFile(uid, clientId).apply { parentFile?.mkdirs() }
        val temp = File(file.path + ".tmp")
        temp.writeText(array.toString())
        temp.renameTo(file)
    }

    fun deleteHistory(uid: String, clientId: String) {
        loadHistory(uid, clientId).forEach { delete(it.filename) }
        historyFile(uid, clientId).delete()
    }

    fun delete(filename: String) {
        file(filename).delete()
    }

    // MARK: Archivos

    /** Guarda la imagen como JPEG, derecha y reducida. Devuelve su nombre y la fecha en que se tomó. */
    suspend fun import(uri: Uri): Pair<String, Long?>? = withContext(Dispatchers.IO) {
        try {
            val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
            val bitmap = decode(MAX_SIZE) { context.contentResolver.openInputStream(uri) } ?: return@withContext null
            val upright = bitmap.rotated(exif)
            val filename = "${UUID.randomUUID()}.jpg"
            images.mkdirs()
            file(filename).outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            filename to exif?.captureDate()
        } catch (e: Exception) {
            Log.w("LocalPhotos", "No se pudo guardar la foto", e)
            null
        }
    }

    /** Versión de la imagen que cabe en `maxSize` píxeles, o null si no está en este teléfono. */
    suspend fun load(filename: String, maxSize: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { decode(maxSize) { file(filename).inputStream() } }.getOrNull()
    }

    /** Archivo temporal para compartir una imagen o recibir una foto de la cámara. */
    fun sharedFile(name: String): Pair<File, Uri> {
        val file = File(context.cacheDir, "compartidos/$name").apply { parentFile?.mkdirs() }
        return file to FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun decode(maxSize: Int, open: () -> java.io.InputStream?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null

        var sample = 1
        while (longest / (sample * 2) >= maxSize) sample *= 2
        val bitmap = open()?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val scale = maxSize.toFloat() / maxOf(bitmap.width, bitmap.height)
        if (scale >= 1) return bitmap
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true,
        )
    }

    private fun Bitmap.rotated(exif: ExifInterface?): Bitmap {
        val matrix = Matrix()
        when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return this
        }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    private fun ExifInterface.captureDate(): Long? =
        getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { text ->
            runCatching { SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(text)?.time }.getOrNull()
        }

    private companion object {
        const val MAX_SIZE = 2048 // Lado más largo, para no llenar el teléfono
    }
}
