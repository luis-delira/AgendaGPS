import Foundation
import FirebaseFirestore

extension Firestore {
    /// Documento del usuario: `users/{uid}`. Igual que en la app de Android,
    /// las clientas y citas viven dentro de él.
    func userDocument(_ userId: String) -> DocumentReference {
        collection("users").document(userId)
    }
}

enum FirestoreIDs {
    /// Genera un ID numérico para un documento nuevo, compatible con Android
    /// (que usa IDs enteros de Room). Es aleatorio y alto para no chocar con los
    /// IDs consecutivos que crea Android mientras no ha sincronizado.
    static func newNumericId(excluding existing: Set<String>) -> String {
        var id: String
        repeat {
            id = String(Int.random(in: 100_000_000...999_999_999))
        } while existing.contains(id)
        return id
    }
}

extension DocumentReference {
    /// Actualiza solo los campos del modelo de iOS, sin tocar los demás campos del
    /// documento (por ejemplo, los que guarda la app de Android en la misma base).
    /// `setData(from:)` reemplazaría el documento completo y borraría esos campos.
    ///
    /// - Parameter fields: todos los campos que maneja el modelo. Los que lleguen en
    ///   `nil` (p. ej. un email borrado) se eliminan del documento.
    func updateModelFields<T: Encodable>(from value: T, fields: [String]) throws {
        var data = try Firestore.Encoder().encode(value)
        for field in fields where data[field] == nil {
            data[field] = FieldValue.delete()
        }
        updateData(data) { error in
            if let error {
                print("Error actualizando \(self.path): \(error.localizedDescription)")
            }
        }
    }
}
