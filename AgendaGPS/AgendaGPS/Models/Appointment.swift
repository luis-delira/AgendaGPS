import Foundation
import FirebaseFirestore

/// Cita. Se guarda en `users/{uid}/appointments/{id}` con el mismo formato que usa
/// la app de Android (fechas en milisegundos, `clientId` numérico, `serviceType`, `cost`).
struct Appointment: Identifiable, Codable {
    var id: String? = nil       // ID del documento (numérico); no es un campo
    var clientId: String
    var clientName: String = "" // No se guarda: se completa con los datos de la clienta
    var clientPhone: String?    // No se guarda: se completa con los datos de la clienta
    var serviceName: String
    var price: Double
    var date: Date
    var endDate: Date? = nil    // Hora de fin (la usa Android)
    var notes: String?
    var status: String? = nil   // Scheduled, Completed o Cancelled (valores de Android)
    var surveyId: String? = nil // Encuesta de satisfacción de esta cita (solo iOS)

    // Nombres de los campos en Firestore (formato de Android)
    enum CodingKeys: String, CodingKey, CaseIterable {
        case numericId = "id"
        case clientId
        case serviceType
        case cost
        case date
        case endDate
        case notes
        case status
        case surveyId
    }

    init(id: String? = nil, clientId: String, clientName: String = "", clientPhone: String? = nil,
         serviceName: String, price: Double, date: Date, endDate: Date? = nil, notes: String? = nil) {
        self.id = id
        self.clientId = clientId
        self.clientName = clientName
        self.clientPhone = clientPhone
        self.serviceName = serviceName
        self.price = price
        self.date = date
        self.endDate = endDate
        self.notes = notes
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        // Android guarda clientId como número
        if let numeric = try? c.decode(Int.self, forKey: .clientId) {
            clientId = String(numeric)
        } else {
            clientId = try c.decodeIfPresent(String.self, forKey: .clientId) ?? ""
        }
        serviceName = try c.decodeIfPresent(String.self, forKey: .serviceType) ?? ""
        price = try c.decodeIfPresent(Double.self, forKey: .cost) ?? 0
        guard let start = c.decodeMillisDate(forKey: .date) else {
            throw DecodingError.dataCorruptedError(forKey: .date, in: c, debugDescription: "Cita sin fecha válida")
        }
        date = start
        endDate = c.decodeMillisDate(forKey: .endDate)
        notes = (try c.decodeIfPresent(String.self, forKey: .notes)).nilIfEmpty
        status = try? c.decodeIfPresent(String.self, forKey: .status)
        surveyId = (try? c.decodeIfPresent(String.self, forKey: .surveyId)).nilIfEmpty
    }

    func encode(to encoder: Encoder) throws {
        // status y surveyId no se escriben aquí: se actualizan aparte, cada uno con su acción
        var c = encoder.container(keyedBy: CodingKeys.self)
        if let id, let numericId = Int(id) {
            try c.encode(numericId, forKey: .numericId)
        }
        if let numericClientId = Int(clientId) {
            try c.encode(numericClientId, forKey: .clientId)
        } else {
            try c.encode(clientId, forKey: .clientId)
        }
        try c.encode(serviceName, forKey: .serviceType)
        try c.encode(price, forKey: .cost)
        try c.encode(date.millisecondsSince1970, forKey: .date)
        try c.encodeIfPresent(endDate?.millisecondsSince1970, forKey: .endDate)
        try c.encodeIfPresent(notes, forKey: .notes)
    }
}

extension Appointment {
    // Campos que maneja la app de iOS (se usan para actualizar sin borrar los demás,
    // como status, promotion o las fotos de antes/después que guarda Android)
    static let firestoreFields = CodingKeys.allCases
        .filter { $0 != .status && $0 != .surveyId }
        .map(\.rawValue)

    static let scheduledStatus = "Scheduled"
    static let completedStatus = "Completed"

    var isCompleted: Bool { status == Self.completedStatus }
}

// MARK: - Fechas en milisegundos (formato de Android)

extension Date {
    var millisecondsSince1970: Int64 {
        Int64((timeIntervalSince1970 * 1000).rounded())
    }

    init(millisecondsSince1970 ms: Int64) {
        self.init(timeIntervalSince1970: TimeInterval(ms) / 1000)
    }
}

extension KeyedDecodingContainer {
    /// Lee una fecha guardada en milisegundos (Android) o como Timestamp.
    /// Devuelve nil si falta o vale 0.
    func decodeMillisDate(forKey key: Key) -> Date? {
        if let ms = try? decode(Int64.self, forKey: key) {
            return ms > 0 ? Date(millisecondsSince1970: ms) : nil
        }
        return try? decode(Date.self, forKey: key)
    }
}

extension Optional where Wrapped == String {
    /// Android guarda "" en lugar de null para los textos vacíos
    var nilIfEmpty: String? {
        guard let self, !self.isEmpty else { return nil }
        return self
    }
}
