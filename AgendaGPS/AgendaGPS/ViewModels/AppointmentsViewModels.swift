import Foundation
internal import Combine
import FirebaseFirestore
import UIKit // Importante para usar UIApplication y abrir WhatsApp

class AppointmentsViewModel: ObservableObject {
    // Citas con el nombre y teléfono de la clienta ya completados
    @Published private(set) var appointments: [Appointment] = []
    @Published var isLoading: Bool = true
    
    // Citas tal como llegan de Firestore (Android no guarda el nombre de la clienta)
    private var storedAppointments: [Appointment] = []
    private var clientsById: [String: Client] = [:]
    // Respuesta de la clienta y fecha de la cita a la que respondió, por token
    private var clientAnswers: [String: (status: String, date: Date)] = [:]
    
    private var db: Firestore {
        Firestore.firestore()
    }
    
    // users/{uid}/appointments: la misma colección que usa la app de Android
    private let userId: String
    private var appointmentsCollection: CollectionReference {
        db.userDocument(userId).collection("appointments")
    }
    
    // Listener en tiempo real. Se guarda para no duplicarlo y poder quitarlo.
    private var listener: ListenerRegistration?
    private var confirmationsListener: ListenerRegistration?
    private var confirmationsCollection: CollectionReference { db.collection("confirmations") }

    init(userId: String) {
        self.userId = userId
        fetchAppointments()
        fetchConfirmations()
    }
    
    /// Recibe la lista de clientas para completar nombre y teléfono en cada cita
    func updateClients(_ clients: [Client]) {
        clientsById = Dictionary(clients.compactMap { c in c.id.map { ($0, c) } }, uniquingKeysWith: { a, _ in a })
        rebuildAppointments()
    }
    
    /// Todas las citas de una clienta, de la más reciente a la más antigua
    func appointments(forClient clientId: String) -> [Appointment] {
        appointments
            .filter { $0.clientId == clientId }
            .sorted { $0.date > $1.date }
    }
    
    private func rebuildAppointments() {
        appointments = storedAppointments.map { appointment in
            var enriched = appointment
            if let client = clientsById[appointment.clientId] {
                enriched.clientName = client.name
                enriched.clientPhone = client.phoneNumber
            } else if enriched.clientName.isEmpty {
                enriched.clientName = "Clienta"
            }
            // Si la cita cambió de fecha después de responder, la respuesta ya no vale
            if let token = appointment.confirmationId, let answer = clientAnswers[token],
               abs(answer.date.timeIntervalSince(appointment.date)) < 60 {
                enriched.clientAnswer = answer.status
            }
            return enriched
        }
    }

    deinit {
        listener?.remove()
        confirmationsListener?.remove()
    }

    private func fetchConfirmations() {
        confirmationsListener = confirmationsCollection
            .whereField("ownerId", isEqualTo: userId)
            // Con metadatos: así también avisa cuando el servidor confirma que no hay cambios
            .addSnapshotListener(includeMetadataChanges: true) { [weak self] snapshot, error in
                DispatchQueue.main.async {
                    guard let self else { return }
                    if let error {
                        print("Error al cargar las confirmaciones: \(error.localizedDescription)")
                        return
                    }
                    self.clientAnswers = Dictionary(uniqueKeysWithValues: (snapshot?.documents ?? []).compactMap { document in
                        guard let status = document.get("status") as? String, status != "pending",
                              let date = document.get("date") as? Timestamp else { return nil }
                        return (document.documentID, (status, date.dateValue()))
                    })
                    self.rebuildAppointments()
                    self.applyClientCancellations()
                    if let snapshot, !snapshot.metadata.isFromCache {
                        let notices = snapshot.documents.compactMap { document -> NotificationManager.Notice? in
                            let status = document.get("status") as? String ?? ""
                            let titles = ["confirmed": ("✅", "confirmó su cita"), "reschedule": ("🔁", "pide reagendar su cita"), "cancelled": ("❌", "canceló su cita")]
                            guard let (icon, action) = titles[status] else { return nil }
                            return NotificationManager.Notice(
                                // Si confirma y luego cambia de idea, es un aviso distinto
                                id: status == "confirmed" ? document.documentID : "\(document.documentID)-\(status)",
                                title: "\(icon) \(document.get("firstName") as? String ?? "Una clienta") \(action)",
                                body: "\(document.get("serviceName") as? String ?? "Cita"): \(document.get("dateText") as? String ?? "")"
                            )
                        }
                        NotificationManager.shared.announceNew(notices, kind: "confirmada", userId: self.userId)
                    }
                }
            }
    }

    func fetchAppointments() {
        // Si ya estamos escuchando, no agregamos otro listener
        guard listener == nil else { return }

        listener = appointmentsCollection
            .order(by: "date")
            .addSnapshotListener { [weak self] querySnapshot, error in

            DispatchQueue.main.async {
                guard let self else { return }
                self.isLoading = false
                
                if let error = error {
                    print("Error al cargar las citas: \(error.localizedDescription)")
                    return
                }
                
                guard let documents = querySnapshot?.documents else {
                    print("No se encontraron documentos")
                    return
                }
                
                self.storedAppointments = documents.compactMap { document -> Appointment? in
                    do {
                        var appointment = try document.data(as: Appointment.self)
                        appointment.id = document.documentID
                        return appointment
                    } catch {
                        // Antes se descartaban en silencio; ahora queda registro
                        print("Cita \(document.documentID) con formato no válido: \(error)")
                        return nil
                    }
                }
                self.rebuildAppointments()
                self.applyClientCancellations()
            }
        }
    }
    
    // Guarda la cita y programa sus recordatorios con el ID real del documento,
    // para poder cancelarlos después al editarla o borrarla.
    func addAppointment(appointment: Appointment, avisar24h: Bool, avisar30m: Bool) {
        do {
            // ID numérico, como los que crea Android
            var savedAppointment = appointment
            savedAppointment.id = FirestoreIDs.newNumericId(excluding: Set(storedAppointments.compactMap(\.id)))
            
            var data = try Firestore.Encoder().encode(savedAppointment)
            data["status"] = Appointment.scheduledStatus // Valor por defecto de Android
            appointmentsCollection.document(savedAppointment.id!).setData(data)
            print("Cita guardada")

            NotificationManager.shared.programarNotificacion(para: savedAppointment, avisar24h: avisar24h, avisar30m: avisar30m)
        } catch {
            print("Error al guardar la cita: \(error.localizedDescription)")
        }
    }
    
    func updateAppointment(appointment: Appointment) {
        guard let appointmentId = appointment.id else { return }
        do {
            let previous = storedAppointments.first { $0.id == appointmentId }
            try appointmentsCollection.document(appointmentId).updateModelFields(from: appointment, fields: Appointment.firestoreFields)
            // Otra fecha, clienta o servicio: el enlace que tenía la clienta deja de valer
            if let previous, let token = previous.confirmationId,
               previous.date != appointment.date || previous.clientId != appointment.clientId || previous.serviceName != appointment.serviceName {
                confirmationsCollection.document(token).delete()
                appointmentsCollection.document(appointmentId).updateData(["confirmationId": FieldValue.delete()])
            }
            print("Cita actualizada")
        } catch {
            print("Error al actualizar la cita: \(error.localizedDescription)")
        }
    }
    
    /// Sellos actuales de la tarjeta de una clienta (nil si no existe)
    func loyaltyStamps(forClient clientId: String) -> Int? {
        clientsById[clientId]?.stampCount
    }
    
    // Marca la cita como finalizada (o la vuelve a dejar pendiente) y actualiza la tarjeta
    // de fidelidad. Todo va en una sola escritura: o se guardan los dos cambios o ninguno.
    func setCompleted(_ completed: Bool, appointmentId: String) {
        guard let appointment = storedAppointments.first(where: { $0.id == appointmentId }),
              appointment.isCompleted != completed else { return }
        
        var fields: [String: Any] = [
            "status": completed ? Appointment.completedStatus : Appointment.scheduledStatus
        ]
        if !completed {
            fields["stampClientId"] = FieldValue.delete()
        }
        
        let batch = db.batch()
        if let change = appointment.stampChange(completing: completed, stampsOfClient: loyaltyStamps(forClient:)) {
            let clientRef = db.userDocument(userId).collection("clients").document(change.clientId)
            batch.updateData(["stamps": FieldValue.increment(Int64(change.delta))], forDocument: clientRef)
            if completed {
                fields["stampClientId"] = change.clientId
            }
        }
        batch.updateData(fields, forDocument: appointmentsCollection.document(appointmentId))
        batch.commit { error in
            if let error {
                print("Error al cambiar el estado de la cita: \(error.localizedDescription)")
            }
        }
        
        if completed {
            NotificationManager.shared.cancelarNotificacion(id: appointmentId)
        }
    }
    
    /// Cancela la cita o la vuelve a dejar pendiente. En ambos casos el enlace que tenía la
    /// clienta deja de valer, salvo si fue ella quien canceló.
    func setCancelled(_ cancelled: Bool, appointmentId: String, byClient: Bool = false) {
        let batch = db.batch()
        var fields: [String: Any] = ["status": cancelled ? Appointment.cancelledStatus : Appointment.scheduledStatus]
        if !byClient, let token = storedAppointments.first(where: { $0.id == appointmentId })?.confirmationId {
            batch.deleteDocument(confirmationsCollection.document(token))
            fields["confirmationId"] = FieldValue.delete()
        }
        batch.updateData(fields, forDocument: appointmentsCollection.document(appointmentId))
        batch.commit { error in
            if let error {
                print("Error al cancelar la cita: \(error.localizedDescription)")
            }
        }
        if cancelled {
            NotificationManager.shared.cancelarNotificacion(id: appointmentId)
        }
    }
    
    /// Citas que la clienta canceló desde el enlace
    private func applyClientCancellations() {
        for appointment in appointments where appointment.clientAnswer == "cancelled" && !appointment.isCompleted && !appointment.isCancelled {
            if let id = appointment.id {
                setCancelled(true, appointmentId: id, byClient: true)
            }
        }
    }
    
    func deleteAppointment(at offsets: IndexSet) {
        for index in offsets {
            guard let appointmentId = appointments[index].id else { continue }
            deleteAppointmentById(id: appointmentId)
        }
    }

    func deleteAppointmentById(id: String) {
        // Cancelamos sus recordatorios para que no suenen después de borrarla
        NotificationManager.shared.cancelarNotificacion(id: id)

        if let token = storedAppointments.first(where: { $0.id == id })?.confirmationId {
            confirmationsCollection.document(token).delete()
        }
        appointmentsCollection.document(id).delete { error in
            if let error = error {
                print("Error al borrar la cita: \(error.localizedDescription)")
            }
        }
    }
    
    /// Prepara el enlace para que la clienta confirme su cita y lo entrega cuando el servidor
    /// lo guarda. Si ya tenía uno, reutiliza el mismo.
    func prepareConfirmation(for appointment: Appointment, completion: @escaping (Result<String, SurveyError>) -> Void) {
        SurveysViewModel.withTimeout(completion) { finish in
            guard let id = appointment.id else {
                return finish(.failure(SurveyError(message: "La cita todavía no se ha guardado.")))
            }
            let link = { (token: String) in SurveysViewModel.pageLink("confirmar?v=1", token: token) }
            let handle = { (token: String) in { (error: Error?) in
                finish(error.map { .failure(SurveyError(message: SurveysViewModel.message(for: $0))) } ?? .success(link(token)))
            } }

            // Si ya pidió reagendar o canceló, necesita un enlace nuevo
            if let existing = appointment.confirmationId, appointment.clientAnswer == nil || appointment.isConfirmed {
                // Puede venir de un intento sin conexión: esperamos a que esté en el servidor
                return self.db.waitForPendingWrites(completion: handle(existing))
            }
            let token = SurveysViewModel.newToken()
            let batch = self.db.batch()
            batch.setData([
                "ownerId": self.userId,
                "firstName": String(appointment.clientName.firstWord.prefix(60)),
                "serviceName": String(appointment.serviceName.prefix(120)),
                "date": Timestamp(date: appointment.date),
                "dateText": WhatsApp.longDate(appointment.date),
                "status": "pending",
                "createdAt": FieldValue.serverTimestamp()
            ], forDocument: self.confirmationsCollection.document(token))
            if let previous = appointment.confirmationId {
                batch.deleteDocument(self.confirmationsCollection.document(previous))
            }
            batch.updateData(["confirmationId": token], forDocument: self.appointmentsCollection.document(id))
            batch.commit(completion: handle(token))
        }
    }
}
