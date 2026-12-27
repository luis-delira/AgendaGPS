package com.luisdevlandez.agendagps.util

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.luisdevlandez.agendagps.data.Survey
import com.luisdevlandez.agendagps.data.SurveyAnswers
import java.util.Date
import java.util.concurrent.TimeUnit

/** Avisos de respuestas de las clientas: respuesta a una cita y encuesta respondida. */
object ClientNotices {
    enum class Kind(val collection: String, val dateField: String) {
        CONFIRMED("confirmations", "confirmedAt"), ANSWERED("surveys", "answeredAt")
    }

    private data class Notice(val id: String, val title: String, val body: String)

    private const val WORK = "avisos-de-clientas"

    private fun store(context: Context) = context.getSharedPreferences("avisos", Context.MODE_PRIVATE)

    private fun notice(kind: Kind, document: DocumentSnapshot): Notice? = when (kind) {
        Kind.CONFIRMED -> {
            val status = document.getString("status")
            val name = document.getString("firstName")
            when (status) {
                "confirmed" -> "✅ $name confirmó su cita"
                "reschedule" -> "🔁 $name pide reagendar su cita"
                "cancelled" -> "❌ $name canceló su cita"
                else -> null
            }?.let {
                // Si confirma y luego cambia de idea, es un aviso distinto
                val id = if (status == "confirmed") document.id else "${document.id}-$status"
                Notice(id, it, "${document.getString("serviceName")}: ${document.getString("dateText")}")
            }
        }
        Kind.ANSWERED -> Survey.from(document.id, document.data.orEmpty()).takeIf { it.isAnswered }?.let {
            Notice(it.id, "${SurveyAnswers.face(it.answers!!.attention)} ${it.firstName} respondió tu encuesta", "${it.serviceName}. Mira sus respuestas en Resumen.")
        }
    }

    /**
     * Avisa una sola vez de cada respuesta nueva. Con `isFullList`, los documentos son todos los
     * del servidor: la primera vez solo se anotan, para no avisar de las antiguas.
     */
    @Synchronized
    fun announceNew(context: Context, uid: String, kind: Kind, documents: List<DocumentSnapshot>, isFullList: Boolean) {
        val notices = documents.mapNotNull { notice(kind, it) }
        val key = "${kind.name}-$uid"
        val seen = store(context).getStringSet(key, null)
        if (seen == null && !isFullList) return
        val ids = notices.map { it.id }.toSet()
        val updated = if (isFullList) ids else seen.orEmpty() + ids
        if (updated == seen) return
        store(context).edit { putStringSet(key, updated) }
        if (seen != null) {
            notices.filter { it.id !in seen }.forEach { Reminders.showNow(context, "${kind.name}-${it.id}", it.title, it.body) }
        }
    }

    /** Revisa cada 15 minutos (el mínimo de Android), también con la app cerrada. */
    fun startChecking(context: Context) {
        val request = PeriodicWorkRequestBuilder<NoticesWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun stopChecking(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** Pide solo las respuestas de los últimos dos días, para gastar muy pocas lecturas. */
    fun check(context: Context, uid: String) {
        val since = Timestamp(Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2)))
        for (kind in Kind.entries) {
            val query = FirebaseFirestore.getInstance().collection(kind.collection)
                .whereEqualTo("ownerId", uid).whereGreaterThan(kind.dateField, since)
            val result = Tasks.await(query.get(Source.SERVER), 30, TimeUnit.SECONDS)
            announceNew(context, uid, kind, result.documents, isFullList = false)
        }
    }
}

class NoticesWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return try {
            ClientNotices.check(applicationContext, uid)
            Result.success()
        } catch (e: Exception) {
            Log.w("NoticesWorker", "No se pudieron revisar las respuestas", e)
            Result.success() // Se vuelve a intentar en la siguiente revisión
        }
    }
}
