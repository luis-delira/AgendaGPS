import Foundation
import UIKit
internal import Combine

/// Una foto del historial de trabajos de una clienta.
struct ClientPhoto: Identifiable, Codable, Equatable {
    var id = UUID()
    var filename: String   // Archivo en Documents/ClientImages
    var date: Date         // Fecha del trabajo (por defecto, cuando se tomó la foto)
    var note: String?      // Qué se hizo (opcional)
}

/// Historial de fotos de una clienta. Todo se guarda solo en este teléfono:
/// las imágenes en Documents/ClientImages y la lista en
/// Documents/ClientHistory/{clientId}.json. No se sube a Firestore ni a otro servidor.
final class ClientPhotoHistory: ObservableObject {
    @Published private(set) var photos: [ClientPhoto] = []

    let clientId: String

    init(clientId: String) {
        self.clientId = clientId
        photos = Self.load(clientId: clientId)
    }

    /// Agrega fotos al historial. `date` es la fecha en que se tomó, si se conoce.
    func add(_ items: [(image: UIImage, date: Date?)]) {
        for item in items {
            guard let filename = ImageStorageManager.shared.saveImage(item.image) else { continue }
            photos.append(ClientPhoto(filename: filename, date: item.date ?? Date()))
        }
        save()
    }

    func update(_ photo: ClientPhoto) {
        guard let index = photos.firstIndex(where: { $0.id == photo.id }) else { return }
        photos[index] = photo
        save()
    }

    func delete(_ photo: ClientPhoto) {
        ImageStorageManager.shared.deleteImage(named: photo.filename)
        photos.removeAll { $0.id == photo.id }
        save()
    }

    /// Fotos ordenadas de la más reciente a la más antigua
    var sortedPhotos: [ClientPhoto] {
        photos.sorted { $0.date > $1.date }
    }

    // MARK: - Almacenamiento

    /// Borra el historial completo de una clienta (al eliminarla).
    static func deleteAll(clientId: String) {
        for photo in load(clientId: clientId) {
            ImageStorageManager.shared.deleteImage(named: photo.filename)
        }
        if let url = fileURL(clientId: clientId) {
            try? FileManager.default.removeItem(at: url)
        }
    }

    private func save() {
        guard let url = Self.fileURL(clientId: clientId) else { return }
        do {
            let data = try JSONEncoder().encode(photos)
            try data.write(to: url, options: [.atomic, .completeFileProtection])
        } catch {
            print("Error guardando el historial de fotos: \(error.localizedDescription)")
        }
    }

    private static func load(clientId: String) -> [ClientPhoto] {
        guard let url = fileURL(clientId: clientId),
              let data = try? Data(contentsOf: url) else { return [] }
        return (try? JSONDecoder().decode([ClientPhoto].self, from: data)) ?? []
    }

    private static func fileURL(clientId: String) -> URL? {
        guard let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first else { return nil }
        let folder = documents.appendingPathComponent("ClientHistory", isDirectory: true)
        if !FileManager.default.fileExists(atPath: folder.path) {
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        }
        return folder.appendingPathComponent("\(clientId).json")
    }
}
