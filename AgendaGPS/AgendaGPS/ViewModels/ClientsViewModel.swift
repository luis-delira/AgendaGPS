import Foundation
import FirebaseFirestore
import UIKit
internal import Combine

class ClientsViewModel: ObservableObject {
    @Published var clients: [Client] = []
    @Published var isLoading: Bool = true
    
    private var db: Firestore {
        Firestore.firestore()
    }
    
    // users/{uid}/clients: la misma colección que usa la app de Android
    private let userId: String
    private var clientsCollection: CollectionReference {
        db.userDocument(userId).collection("clients")
    }
    
    // Listener en tiempo real. Se guarda para no duplicarlo y poder quitarlo.
    private var listener: ListenerRegistration?

    init(userId: String) {
        self.userId = userId
        fetchClients()
    }

    deinit {
        listener?.remove()
    }

    func fetchClients() {
        // Si ya estamos escuchando, no agregamos otro listener
        guard listener == nil else { return }

        listener = clientsCollection.addSnapshotListener { [weak self] querySnapshot, error in
            DispatchQueue.main.async {
                guard let self else { return }
                self.isLoading = false
                
                if let error = error {
                    print("Error al cargar las clientas: \(error.localizedDescription)")
                    return
                }
                
                guard let documents = querySnapshot?.documents else {
                    print("No se encontraron documentos")
                    return
                }
                
                self.clients = documents.compactMap { document -> Client? in
                    do {
                        var client = try document.data(as: Client.self)
                        client.id = document.documentID
                        return client
                    } catch {
                        // Antes se descartaban en silencio; ahora queda registro
                        print("Clienta \(document.documentID) con formato no válido: \(error)")
                        return nil
                    }
                }.sortedByName()
            }
        }
    }
    
    // --- ALMACENAMIENTO LOCAL DE IMÁGENES ---
    // Guarda la foto en el dispositivo y devuelve el nombre del archivo,
    // que se almacena en el campo iosLocalImage de Firestore.
    // Si la clienta tenía una foto anterior, la borramos para no acumular archivos.
    func saveImageLocally(image: UIImage, replacing oldFilename: String? = nil, completion: @escaping (String?) -> Void) {
        if let old = oldFilename, !old.isEmpty {
            ImageStorageManager.shared.deleteImage(named: old)
        }
        completion(ImageStorageManager.shared.saveImage(image))
    }
    
    // --- TARJETA DE FIDELIDAD ---
    // Actualiza el número de sellos (0-6) de la clienta en Firestore.
    // El snapshot listener refresca la UI automáticamente.
    func setLoyaltyStamps(for client: Client, stamps: Int) {
        guard let clientId = client.id else { return }
        let clamped = min(max(stamps, 0), Client.maxLoyaltyStamps)
        clientsCollection.document(clientId).updateData(["stamps": clamped])
    }

    // --- DIAGNÓSTICO CAPILAR ---
    // Guarda solo el campo hairDiagnosis, sin tocar el resto de la clienta.
    func updateHairDiagnosis(for client: Client, diagnosis: HairDiagnosis) {
        guard let clientId = client.id else { return }
        var updated = diagnosis
        updated.updatedAt = Date()
        do {
            let data = try Firestore.Encoder().encode(updated)
            clientsCollection.document(clientId).updateData(["hairDiagnosis": data]) { error in
                if let error {
                    print("Error al guardar el diagnóstico capilar: \(error.localizedDescription)")
                }
            }
        } catch {
            print("Error al preparar el diagnóstico capilar: \(error.localizedDescription)")
        }
    }

    // --- FIRESTORE CRUD ---
    func addClient(client: Client) {
        do {
            // ID numérico, como los que crea Android
            var savedClient = client
            savedClient.id = FirestoreIDs.newNumericId(excluding: Set(clients.compactMap(\.id)))
            
            var data = try Firestore.Encoder().encode(savedClient)
            data["stamps"] = savedClient.stampCount
            data["createdAt"] = Date().millisecondsSince1970 // Android lo usa
            clientsCollection.document(savedClient.id!).setData(data)
            print("Clienta guardada en Firestore")
            
            // Programamos el cumpleaños con el ID ya asignado
            NotificationManager.shared.scheduleBirthdayNotification(for: savedClient)
            
        } catch {
            print("Error al guardar la clienta: \(error.localizedDescription)")
        }
    }
    
    func updateClient(client: Client) {
        guard let clientId = client.id else { return }
        do {
            try clientsCollection.document(clientId).updateModelFields(from: client, fields: Client.firestoreFields)
            print("Clienta actualizada")
            
            // Actualizamos la notificación por si cambió de fecha de cumpleaños
            NotificationManager.shared.scheduleBirthdayNotification(for: client)
            
        } catch {
            print("Error al actualizar la clienta: \(error.localizedDescription)")
        }
    }
    
    // Recibe las clientas y no sus posiciones: la lista puede estar filtrada por el buscador
    func deleteClients(_ clientsToDelete: [Client]) {
        for client in clientsToDelete {
            guard let clientId = client.id else { continue }
            
            // Cancelamos la alerta de cumpleaños al borrar a la clienta
            NotificationManager.shared.cancelBirthdayNotification(id: clientId)

            // Borramos también su foto de perfil y su historial de fotos del teléfono
            if let filename = client.photoFilename, !filename.isEmpty {
                ImageStorageManager.shared.deleteImage(named: filename)
            }
            ClientPhotoHistory.deleteAll(clientId: clientId)

            clientsCollection.document(clientId).delete()
        }
    }
}
