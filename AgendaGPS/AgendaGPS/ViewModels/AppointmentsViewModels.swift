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
                    print("Error fetching appointments: \(error.localizedDescription)")
                    return
                }
                
                guard let documents = querySnapshot?.documents else {
                    print("No documents found")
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
            data["status"] = "Scheduled" // Valor por defecto de Android
            appointmentsCollection.document(savedAppointment.id!).setData(data)
            print("Appointment successfully saved!")

            NotificationManager.shared.programarNotificacion(para: savedAppointment, avisar24h: avisar24h, avisar30m: avisar30m)
        } catch {
            print("Error saving appointment: \(error.localizedDescription)")
        }
    }
    
    func updateAppointment(appointment: Appointment) {
        guard let appointmentId = appointment.id else { return }
        do {
            try appointmentsCollection.document(appointmentId).updateModelFields(from: appointment, fields: Appointment.firestoreFields)
            print("Appointment successfully updated!")
        } catch {
            print("Error updating appointment: \(error.localizedDescription)")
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
                print("Error deleting appointment: \(error.localizedDescription)")
            }
        }
    }
    
    // NUEVA FUNCIÓN: Enviar WhatsApp
    func enviarWhatsApp(appointment: Appointment) {
        // 1. Obtenemos el teléfono (si no tiene, usamos vacío)
        let telefonoBase = appointment.clientPhone ?? ""
        
        // 2. Limpiamos el número por si tiene espacios, guiones o paréntesis
        let telefonoLimpio = telefonoBase
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: "-", with: "")
            .replacingOccurrences(of: "(", with: "")
            .replacingOccurrences(of: ")", with: "")
        
        // 3. Formateamos la fecha para que sea legible (Ej: "15 de Ago, 10:00")
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        formatter.locale = Locale(identifier: "es_MX") // Forzamos el idioma español
        let fechaLegible = formatter.string(from: appointment.date)
        
        // 4. Creamos el mensaje personalizado
        let mensaje = "Hola \(appointment.clientName), te recordamos tu cita de \(appointment.serviceName) para el día \(fechaLegible). ¡Te esperamos!"
        
        // 5. Construimos la URL
        let urlString = "https://wa.me/\(telefonoLimpio)?text=\(mensaje.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")"
        
        // 6. Abrimos la app de WhatsApp
        if let url = URL(string: urlString) {
            UIApplication.shared.open(url)
        }
    }
}

