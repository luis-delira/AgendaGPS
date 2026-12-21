import Foundation
internal import Combine
import FirebaseFirestore
import UIKit // Importante para usar UIApplication y abrir WhatsApp

class AppointmentsViewModel: ObservableObject {
    @Published var appointments: [Appointment] = []
    @Published var isLoading: Bool = true
    
    private var db: Firestore {
        Firestore.firestore()
    }
    
    // Listener en tiempo real. Se guarda para no duplicarlo y poder quitarlo.
    private var listener: ListenerRegistration?

    init() {
        fetchAppointments()
    }

    deinit {
        listener?.remove()
    }

    func fetchAppointments() {
        // Si ya estamos escuchando, no agregamos otro listener
        guard listener == nil else { return }

        listener = db.collection("appointments")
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
                
                self.appointments = documents.compactMap { document -> Appointment? in
                    try? document.data(as: Appointment.self)
                }
            }
        }
    }
    
    // Guarda la cita y programa sus recordatorios con el ID real del documento,
    // para poder cancelarlos después al editarla o borrarla.
    func addAppointment(appointment: Appointment, avisar24h: Bool, avisar30m: Bool) {
        do {
            let ref = try db.collection("appointments").addDocument(from: appointment)
            print("Appointment successfully saved!")

            var savedAppointment = appointment
            savedAppointment.id = ref.documentID
            NotificationManager.shared.programarNotificacion(para: savedAppointment, avisar24h: avisar24h, avisar30m: avisar30m)
        } catch {
            print("Error saving appointment: \(error.localizedDescription)")
        }
    }
    
    func updateAppointment(appointment: Appointment) {
        guard let appointmentId = appointment.id else { return }
        do {
            try db.collection("appointments").document(appointmentId).setData(from: appointment)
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

        db.collection("appointments").document(id).delete { error in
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

