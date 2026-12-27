package com.luisdevlandez.agendagps.data

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.luisdevlandez.agendagps.AgendaApplication
import com.luisdevlandez.agendagps.util.ClientNotices
import com.luisdevlandez.agendagps.util.ClientPhoto
import com.luisdevlandez.agendagps.util.Formats
import com.luisdevlandez.agendagps.util.Reminders
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.util.Date
import kotlin.math.abs
import kotlin.random.Random

data class SessionUser(val uid: String, val email: String, val displayName: String)

/** Datos que se escriben en el formulario de una clienta. */
data class ClientDraft(val name: String, val phone: String, val email: String?, val notes: String?, val birthday: Long?)

/** Datos que se eligen al crear una cita. */
data class AppointmentDraft(
    val clientId: String, val serviceName: String, val price: Double, val date: Long, val endDate: Long, val notes: String?,
)

/**
 * Sesión y datos del salón, compartidos por todas las pantallas. Escucha Firestore en tiempo
 * real: un solo listener por colección, que se quita al cerrar sesión.
 *
 * Cada escritura toca solo los campos que cambian, para no borrar los de la otra app.
 */
class SalonViewModel(app: Application) : AndroidViewModel(app) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    val photos = (app as AgendaApplication).photos

    // MARK: Sesión

    private val _user = MutableStateFlow(currentUser())
    val user: StateFlow<SessionUser?> = _user
    private val _authError = MutableStateFlow("")
    val authError: StateFlow<String> = _authError
    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy

    private val authListener = FirebaseAuth.AuthStateListener {
        _user.value = currentUser()
        listenTo(it.currentUser?.uid)
    }

    private fun currentUser() = auth.currentUser?.let { SessionUser(it.uid, it.email.orEmpty(), it.displayName.orEmpty()) }

    fun signIn(email: String, password: String) = authenticate { auth.signInWithEmailAndPassword(email.trim(), password) }

    fun signUp(email: String, password: String) = authenticate { auth.createUserWithEmailAndPassword(email.trim(), password) }

    private fun authenticate(request: () -> com.google.android.gms.tasks.Task<*>) {
        _authError.value = ""
        _authBusy.value = true
        request().addOnCompleteListener { task ->
            _authBusy.value = false
            task.exception?.let { _authError.value = authMessage(it) }
        }
    }

    fun clearAuthError() { _authError.value = "" }

    fun signOut() {
        Reminders.updateMonthlyBirthdays(getApplication(), emptyList())
        ClientNotices.stopChecking(getApplication())
        auth.signOut()
    }

    fun updateDisplayName(name: String) {
        val request = UserProfileChangeRequest.Builder().setDisplayName(name).build()
        auth.currentUser?.updateProfile(request)?.addOnCompleteListener { task ->
            if (task.isSuccessful) _user.value = currentUser() else logFailure("el nombre", task.exception)
        }
    }

    private fun authMessage(error: Exception): String = when (error) {
        is FirebaseAuthWeakPasswordException -> "La contraseña es demasiado débil."
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo."
        is FirebaseAuthInvalidUserException -> "No hay ninguna cuenta con ese correo."
        is FirebaseAuthInvalidCredentialsException ->
            if (error.errorCode == "ERROR_INVALID_EMAIL") "El correo no es válido." else "El correo o la contraseña no son correctos."
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera un momento y vuelve a probar."
        is FirebaseNetworkException -> "No hay conexión a internet."
        else -> "Error: ${error.localizedMessage}"
    }

    // MARK: Datos en tiempo real

    private var uid: String? = null
    private var listeners = emptyList<ListenerRegistration>()
    private var surveysListener: ListenerRegistration? = null

    private val clientsOrNull = MutableStateFlow<List<Client>?>(null)
    private val storedAppointments = MutableStateFlow<List<Appointment>?>(null)

    /** Respuesta de la clienta y fecha de la cita a la que respondió, por token */
    private val clientAnswers = MutableStateFlow<Map<String, Pair<String, Long>>>(emptyMap())

    /** Clientas en orden alfabético; null mientras cargan */
    val clients: StateFlow<List<Client>?> = clientsOrNull

    /** Citas por fecha, con el nombre y teléfono de la clienta ya completados; null mientras cargan */
    val appointments: StateFlow<List<Appointment>?> = combine(storedAppointments, clientsOrNull, clientAnswers) { stored, clients, answers ->
        val byId = clients.orEmpty().associateBy { it.id }
        stored?.map { appointment ->
            val client = byId[appointment.clientId]
            appointment.copy(
                clientName = client?.name ?: "Clienta",
                clientPhone = client?.phone,
                // Si la cita cambió de fecha después de responder, la respuesta ya no vale
                clientAnswer = answers[appointment.confirmationId]?.takeIf { abs(it.second - appointment.date) < 60_000 }?.first,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _surveys = MutableStateFlow<List<Survey>>(emptyList())
    val surveys: StateFlow<List<Survey>> = _surveys
    private val _surveysError = MutableStateFlow<String?>(null)
    val surveysError: StateFlow<String?> = _surveysError

    private fun userCollection(name: String): CollectionReference =
        db.collection("users").document(checkNotNull(uid) { "Sin sesión" }).collection(name)

    init {
        auth.addAuthStateListener(authListener)
        // Citas que la clienta canceló desde el enlace
        viewModelScope.launch {
            appointments.collect { list ->
                list.orEmpty().filter { it.clientAnswer == "cancelled" && !it.isCompleted && !it.isCancelled }
                    .forEach { setCancelled(it.id, cancelled = true, byClient = true) }
            }
        }
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        stopListening()
    }

    private fun stopListening() {
        listeners.forEach { it.remove() }
        listeners = emptyList()
        surveysListener?.remove()
        surveysListener = null
    }

    private fun listenTo(newUid: String?) {
        if (newUid == uid) return
        stopListening()
        uid = newUid
        clientsOrNull.value = null
        storedAppointments.value = null
        clientAnswers.value = emptyMap()
        _surveys.value = emptyList()
        _surveysError.value = null
        histories.clear()
        if (newUid == null) return
        ClientNotices.startChecking(getApplication())

        listeners = listOf(
            userCollection("clients").addSnapshotListener { snapshot, error ->
                if (error != null) logFailure("las clientas", error)
                clientsOrNull.value = snapshot?.documents?.map { Client.from(it.id, it.data.orEmpty()) }?.sortedByName()
                    ?: clientsOrNull.value.orEmpty()
                if (snapshot != null) Reminders.updateMonthlyBirthdays(getApplication(), clientsOrNull.value.orEmpty())
            },
            userCollection("appointments").orderBy("date", Query.Direction.ASCENDING).addSnapshotListener { snapshot, error ->
                if (error != null) logFailure("las citas", error)
                storedAppointments.value = snapshot?.documents?.mapNotNull { Appointment.from(it.id, it.data.orEmpty()) }
                    ?: storedAppointments.value.orEmpty()
            },
            // Con metadatos: así también llega cuando el servidor confirma que no hay cambios
            db.collection("confirmations").whereEqualTo("ownerId", newUid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) logFailure("las confirmaciones", error)
                announceNew(newUid, ClientNotices.Kind.CONFIRMED, snapshot)
                clientAnswers.value = snapshot?.documents.orEmpty().mapNotNull { document ->
                    val status = document.getString("status")?.takeIf { it != "pending" } ?: return@mapNotNull null
                    document.data.orEmpty().millis("date")?.let { document.id to (status to it) }
                }.toMap()
            },
        )
        fetchSurveys()
    }

    fun fetchSurveys() {
        val owner = uid ?: return
        surveysListener?.remove()
        _surveysError.value = null
        surveysListener = db.collection("surveys").whereEqualTo("ownerId", owner).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                logFailure("las encuestas", error)
                _surveysError.value = firestoreMessage(error)
                return@addSnapshotListener
            }
            _surveys.value = snapshot?.documents?.map { Survey.from(it.id, it.data.orEmpty()) }.orEmpty()
            announceNew(owner, ClientNotices.Kind.ANSWERED, snapshot)
        }
    }

    private fun announceNew(owner: String, kind: ClientNotices.Kind, snapshot: QuerySnapshot?) {
        if (snapshot != null && !snapshot.metadata.isFromCache) {
            ClientNotices.announceNew(getApplication(), owner, kind, snapshot.documents, isFullList = true)
        }
    }

    private fun logFailure(what: String, error: Exception?) = Log.w("SalonViewModel", "Error con $what", error).let {}

    private fun com.google.android.gms.tasks.Task<Void>.logged(what: String) =
        addOnFailureListener { logFailure(what, it) }.let {}

    /** ID numérico alto y aleatorio, para no chocar con los que crean las otras apps. */
    private fun newNumericId(existing: Set<String>): String =
        generateSequence { Random.nextInt(100_000_000, 1_000_000_000).toString() }.first { it !in existing }

    // MARK: Clientas

    fun addClient(draft: ClientDraft, photo: String?): String {
        val id = newNumericId(clientsOrNull.value.orEmpty().map { it.id }.toSet())
        userCollection("clients").document(id).set(
            draft.toFields().filterValues { it != null } +
                mapOf("id" to id.asFirestoreId(), "stamps" to 0, "createdAt" to System.currentTimeMillis()),
        ).logged("la clienta nueva")
        photo?.let { photos.setProfile(photoKey(id), it) }
        Reminders.scheduleBirthday(getApplication(), Client(id, draft.name, draft.phone, birthday = draft.birthday))
        return id
    }

    fun updateClient(id: String, draft: ClientDraft, photo: String?) {
        userCollection("clients").document(id)
            .update(draft.toFields().mapValues { it.value ?: FieldValue.delete() }).logged("los datos de la clienta")
        photo?.let { photos.setProfile(photoKey(id), it) }
        Reminders.scheduleBirthday(getApplication(), Client(id, draft.name, draft.phone, birthday = draft.birthday))
    }

    private fun ClientDraft.toFields(): Map<String, Any?> = mapOf(
        "name" to name, "phone" to phone, "email" to email, "notes" to notes,
        "birthday" to birthday?.let { Timestamp(Date(it)) },
    )

    fun deleteClient(id: String) {
        Reminders.cancelBirthday(getApplication(), id)
        photos.deleteProfile(photoKey(id))
        photos.deleteHistory(uid.orEmpty(), id)
        histories.remove(id)
        userCollection("clients").document(id).delete().logged("el borrado de la clienta")
    }

    fun setStamps(clientId: String, stamps: Int) {
        userCollection("clients").document(clientId)
            .update("stamps", stamps.coerceIn(0, Client.MAX_STAMPS)).logged("los sellos")
    }

    fun updateDiagnosis(clientId: String, diagnosis: HairDiagnosis) {
        val fields = diagnosis.copy(updatedAt = System.currentTimeMillis()).toFields()
        userCollection("clients").document(clientId).update("hairDiagnosis", fields).logged("el diagnóstico")
    }

    // MARK: Fotos (solo en este teléfono)

    fun photoKey(clientId: String) = "${uid.orEmpty()}/$clientId"

    private val histories = mutableMapOf<String, MutableStateFlow<List<ClientPhoto>>>()

    private fun history(clientId: String) = histories.getOrPut(clientId) {
        MutableStateFlow(photos.loadHistory(uid.orEmpty(), clientId))
    }

    fun photoHistory(clientId: String): StateFlow<List<ClientPhoto>> = history(clientId)

    private fun saveHistory(clientId: String, items: List<ClientPhoto>) {
        history(clientId).value = items
        photos.saveHistory(uid.orEmpty(), clientId, items)
    }

    /** Devuelve cuántas fotos no se pudieron guardar. */
    suspend fun addPhotos(clientId: String, uris: List<Uri>): Int {
        val added = uris.mapNotNull { photos.import(it) }
            .map { (filename, date) -> ClientPhoto(filename, date ?: System.currentTimeMillis()) }
        saveHistory(clientId, history(clientId).value + added)
        return uris.size - added.size
    }

    fun updatePhoto(clientId: String, photo: ClientPhoto) =
        saveHistory(clientId, history(clientId).value.map { if (it.filename == photo.filename) photo else it })

    fun deletePhoto(clientId: String, filename: String) {
        photos.delete(filename)
        saveHistory(clientId, history(clientId).value.filter { it.filename != filename })
    }

    // MARK: Citas

    private fun appointment(id: String) = appointments.value?.firstOrNull { it.id == id }

    fun addAppointment(draft: AppointmentDraft, before24h: Boolean, before30m: Boolean) {
        val id = newNumericId(storedAppointments.value.orEmpty().map { it.id }.toSet())
        userCollection("appointments").document(id).set(
            draft.toFields().filterValues { it != null } +
                mapOf("id" to id.asFirestoreId(), "status" to Appointment.SCHEDULED),
        ).logged("la cita nueva")
        Reminders.schedule(getApplication(), draft.preview(id), before24h, before30m)
    }

    /** Cambia los datos con los que se creó la cita y mueve sus recordatorios a la nueva fecha. */
    fun updateAppointmentData(id: String, draft: AppointmentDraft) {
        val current = appointment(id) ?: return
        val fields = draft.toFields().mapValues { it.value ?: FieldValue.delete() }.toMutableMap()
        // Otra fecha, clienta o servicio: el enlace que tenía la clienta deja de valer
        if (current.confirmationId != null &&
            (draft.date != current.date || draft.clientId != current.clientId || draft.serviceName != current.serviceName)
        ) {
            deleteConfirmation(current)
            fields["confirmationId"] = FieldValue.delete()
        }
        userCollection("appointments").document(id).update(fields).logged("los datos de la cita")

        val pending = Reminders.pending(getApplication(), id)
        if (!current.isCompleted && (pending.before24h || pending.before30m)) {
            Reminders.schedule(getApplication(), draft.preview(id), pending.before24h, pending.before30m)
        }
    }

    private fun AppointmentDraft.toFields(): Map<String, Any?> = mapOf(
        "clientId" to clientId.asFirestoreId(), "serviceType" to serviceName,
        "cost" to price, "date" to date, "endDate" to endDate, "notes" to notes,
    )

    private fun AppointmentDraft.preview(id: String): Appointment {
        val client = clientsOrNull.value?.firstOrNull { it.id == clientId }
        return Appointment(id, clientId, client?.name ?: "Clienta", client?.phone, serviceName, price, date, endDate)
    }

    fun setReminders(id: String, before24h: Boolean, before30m: Boolean) {
        val current = appointment(id) ?: return
        if (before24h || before30m) {
            Reminders.schedule(getApplication(), current, before24h, before30m)
        } else {
            Reminders.cancel(getApplication(), id)
        }
    }

    /** Tratamientos y fórmula de una cita finalizada. */
    fun saveServiceRecord(id: String, treatments: Treatments, formula: ColorFormula) {
        userCollection("appointments").document(id).update(
            mapOf(
                "treatments" to (treatments.cleaned()?.toFields() ?: FieldValue.delete()),
                "colorFormula" to (formula.cleaned()?.toFields() ?: FieldValue.delete()),
            ),
        ).logged("los tratamientos")
    }

    /**
     * Marca la cita como finalizada (o la vuelve a dejar pendiente) y actualiza la tarjeta de
     * fidelidad. Todo va en una sola escritura: o se guardan los dos cambios o ninguno.
     */
    fun setCompleted(id: String, completed: Boolean) {
        val current = appointment(id) ?: return
        if (current.isCompleted == completed) return

        val fields = mutableMapOf<String, Any>(
            "status" to if (completed) Appointment.COMPLETED else Appointment.SCHEDULED,
        )
        if (!completed) fields["stampClientId"] = FieldValue.delete()

        val batch = db.batch()
        current.stampChange(completed) { clientId -> clientsOrNull.value?.firstOrNull { it.id == clientId }?.stamps }
            ?.let { (clientId, delta) ->
                batch.update(userCollection("clients").document(clientId), "stamps", FieldValue.increment(delta.toLong()))
                if (completed) fields["stampClientId"] = clientId
            }
        batch.update(userCollection("appointments").document(id), fields)
        batch.commit().logged("el estado de la cita")

        if (completed) Reminders.cancel(getApplication(), id)
    }

    /**
     * Cancela la cita o la vuelve a dejar pendiente. En ambos casos el enlace que tenía la clienta
     * deja de valer, salvo si fue ella quien canceló.
     */
    fun setCancelled(id: String, cancelled: Boolean, byClient: Boolean = false) {
        val token = appointment(id)?.confirmationId.takeIf { !byClient }
        val fields = mutableMapOf<String, Any>("status" to if (cancelled) Appointment.CANCELLED else Appointment.SCHEDULED)
        val batch = db.batch()
        if (token != null) {
            batch.delete(db.collection("confirmations").document(token))
            fields["confirmationId"] = FieldValue.delete()
        }
        batch.update(userCollection("appointments").document(id), fields)
        batch.commit().logged("la cancelación de la cita")
        if (cancelled) Reminders.cancel(getApplication(), id)
    }

    fun deleteAppointment(id: String) {
        Reminders.cancel(getApplication(), id)
        appointment(id)?.let(::deleteConfirmation)
        userCollection("appointments").document(id).delete().logged("el borrado de la cita")
    }

    private fun deleteConfirmation(appointment: Appointment) {
        appointment.confirmationId?.let { db.collection("confirmations").document(it).delete().logged("el enlace anterior") }
    }

    // MARK: Encuestas y confirmaciones

    /** Borra la encuesta y la desvincula de su cita, para poder enviar otra. */
    fun deleteSurvey(id: String) {
        val batch = db.batch().delete(db.collection("surveys").document(id))
        appointments.value?.firstOrNull { it.surveyId == id }?.let {
            batch.update(userCollection("appointments").document(it.id), "surveyId", FieldValue.delete())
        }
        batch.commit().logged("el borrado de la encuesta")
    }

    /** Enlace para responder la encuesta de una cita. */
    fun prepareSurvey(id: String, onLink: (String) -> Unit, onError: (String) -> Unit) =
        prepareLink(id, "surveys", "surveyId", "encuesta?v=2", { it.surveyId }, { emptyMap() }, onLink, onError)

    /** Enlace para que la clienta confirme su cita. */
    fun prepareConfirmation(id: String, onLink: (String) -> Unit, onError: (String) -> Unit) =
        prepareLink(
            // Si ya pidió reagendar o canceló, necesita un enlace nuevo
            id, "confirmations", "confirmationId", "confirmar?v=1", { if (it.clientAnswer == null || it.isConfirmed) it.confirmationId else null },
            { mapOf("date" to Timestamp(Date(it.date)), "dateText" to Formats.fullDateTime(it.date)) }, onLink, onError,
        )

    /**
     * Crea el documento público de una cita y entrega su enlace cuando el servidor lo guarda (si se
     * enviara antes, la clienta podría abrir un enlace que aún no existe). Si la cita ya tiene uno,
     * reutiliza el mismo.
     */
    private fun prepareLink(
        id: String, collection: String, field: String, page: String,
        existing: (Appointment) -> String?, extra: (Appointment) -> Map<String, Any>,
        onLink: (String) -> Unit, onError: (String) -> Unit,
    ) {
        val current = appointment(id) ?: return onError("La cita todavía no se ha guardado.")
        var finished = false
        fun finish(action: () -> Unit) {
            if (!finished) {
                finished = true
                action()
            }
        }
        // Sin conexión, Firestore no responde hasta recuperarla: avisamos a los 10 segundos
        viewModelScope.launch {
            delay(10_000)
            finish { onError("No hay conexión con el servidor. Inténtalo de nuevo cuando tengas internet.") }
        }

        val saved = existing(current)
        val token = saved ?: newToken()
        val request = if (saved != null) {
            // Puede venir de un intento sin conexión: esperamos a que esté en el servidor
            db.waitForPendingWrites()
        } else {
            db.batch()
                .set(
                    db.collection(collection).document(token),
                    mapOf(
                        "ownerId" to uid,
                        "firstName" to current.clientName.firstWord.take(60),
                        "serviceName" to current.serviceName.take(120),
                        "status" to Survey.PENDING,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ) + extra(current),
                )
                .update(userCollection("appointments").document(id), field, token)
                .apply { if (collection == "confirmations") current.confirmationId?.let { delete(db.collection(collection).document(it)) } }
                .commit()
        }
        request
            // El token va después de "#", así no queda en los registros del servidor
            .addOnSuccessListener { finish { onLink("https://${FirebaseApp.getInstance().options.projectId}.web.app/$page#$token") } }
            .addOnFailureListener {
                logFailure("el enlace", it)
                finish { onError(firestoreMessage(it)) }
            }
    }

    private fun newToken(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return String(CharArray(32) { alphabet[random.nextInt(alphabet.length)] })
    }

    private fun firestoreMessage(error: Exception): String =
        if ((error as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            "Firestore no lo permite. Revisa que sus reglas de seguridad estén publicadas."
        } else {
            error.localizedMessage ?: "No se pudo conectar con el servidor."
        }
}
