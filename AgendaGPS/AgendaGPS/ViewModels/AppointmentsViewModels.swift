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

    init(userId: String) {
        self.userId = userId
        fetchAppointments()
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
            return enriched
        }
    }

    deinit {
        listener?.remove()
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
            try appointmentsCollection.document(appointmentId).updateModelFields(from: appointment, fields: Appointment.firestoreFields)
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
    
    func deleteAppointment(at offsets: IndexSet) {
        for index in offsets {
            guard let appointmentId = appointments[index].id else { continue }
            deleteAppointmentById(id: appointmentId)
        }
    }

    func deleteAppointmentById(id: String) {
        // Cancelamos sus recordatorios para que no suenen después de borrarla
        NotificationManager.shared.cancelarNotificacion(id: id)

        appointmentsCollection.document(id).delete { error in
            if let error = error {
                print("Error al borrar la cita: \(error.localizedDescription)")
            }
        }
    }
    
    // Abre WhatsApp con un recordatorio de la cita para la clienta
    func enviarWhatsApp(appointment: Appointment) {
        WhatsApp.send(WhatsApp.appointmentReminderMessage(for: appointment), to: appointment.clientPhone)
    }
}

