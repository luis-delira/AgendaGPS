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
    var endDate: Date? = nil    // Hora de término planeada
    var notes: String?
    var status: String? = nil   // Scheduled, Completed o Cancelled (valores de Android)
    var surveyId: String? = nil // Encuesta de satisfacción de esta cita (solo iOS)
    var treatments: AppointmentTreatments? = nil // Lo que se aplicó (solo iOS)
    var colorFormula: ColorFormula? = nil // Fórmula de colorimetría (solo iOS)
    var confirmationId: String? = nil // Enlace para que la clienta confirme (colección confirmations)
    var clientAnswer: String? = nil // No se guarda: confirmed, reschedule o cancelled, según responda la clienta
    var stampClientId: String? = nil // Clienta que recibió el sello de esta cita (solo iOS)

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
        case treatments
        case colorFormula
        case stampClientId
        case confirmationId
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
        treatments = try? c.decodeIfPresent(AppointmentTreatments.self, forKey: .treatments)
        colorFormula = try? c.decodeIfPresent(ColorFormula.self, forKey: .colorFormula)
        confirmationId = (try? c.decodeIfPresent(String.self, forKey: .confirmationId)).nilIfEmpty
        stampClientId = (try? c.decodeIfPresent(String.self, forKey: .stampClientId)).nilIfEmpty
    }

    func encode(to encoder: Encoder) throws {
        // status, surveyId, confirmationId y stampClientId no se escriben aquí: se actualizan aparte, con su acción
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
        try c.encodeIfPresent(treatments, forKey: .treatments)
        try c.encodeIfPresent(colorFormula, forKey: .colorFormula)
    }
}

extension Appointment {
    // Campos que maneja la app de iOS (se usan para actualizar sin borrar los demás,
    // como status, promotion o las fotos de antes/después que guarda Android)
    static let firestoreFields = CodingKeys.allCases
        .filter { ![.status, .surveyId, .confirmationId, .stampClientId].contains($0) }
        .map(\.rawValue)

    static let scheduledStatus = "Scheduled"
    static let completedStatus = "Completed"
    static let cancelledStatus = "Cancelled"

    var isCompleted: Bool { status == Self.completedStatus }
    var isCancelled: Bool { status == Self.cancelledStatus }

    var isConfirmed: Bool { clientAnswer == "confirmed" }
    var wantsReschedule: Bool { clientAnswer == "reschedule" }

    /// Citas pendientes de hoy en adelante: las únicas en las que importa si confirmó
    var needsConfirmation: Bool {
        !isCompleted && !isCancelled && date >= Calendar.current.startOfDay(for: Date())
    }

    /// Sello que se suma al finalizar la cita (+1) o se quita al dejarla pendiente (-1).
    /// Cada cita da un sello como máximo. Devuelve nil si la tarjeta no cambia: ya está
    /// completa, la cita ya dio su sello o la clienta no existe.
    func stampChange(completing: Bool, stampsOfClient: (String) -> Int?) -> (clientId: String, delta: Int)? {
        if completing {
            guard stampClientId == nil,
                  let stamps = stampsOfClient(clientId), stamps < Client.maxLoyaltyStamps else { return nil }
            return (clientId, 1)
        }
        guard let stampClientId, let stamps = stampsOfClient(stampClientId), stamps > 0 else { return nil }
        return (stampClientId, -1)
    }
}

// MARK: - Horario

extension Appointment {
    /// Duración que se propone al crear una cita
    static let defaultDuration: TimeInterval = 60 * 60

    /// Hora de término, solo si es posterior al inicio
    var validEndDate: Date? {
        endDate.flatMap { $0 > date ? $0 : nil }
    }

    static func time(_ date: Date) -> String {
        date.formatted(.dateTime.hour().minute().locale(Locale(identifier: "es_MX")))
    }

    /// "10:00 a.m. – 12:00 p.m.", o solo el inicio si no tiene hora de término
    var timeRange: String {
        [date, validEndDate].compactMap { $0 }.map(Self.time).joined(separator: " – ")
    }
}

extension Array where Element == Appointment {
    /// Primera cita que se empalma con ese horario. Las canceladas no cuentan, y una cita
    /// que empieza justo cuando termina otra no se empalma.
    func overlapping(start: Date, end: Date, excluding id: String?) -> Appointment? {
        // Por minutos: unos segundos de más no deben empalmar dos citas seguidas
        func minute(_ date: Date) -> Int { Int((date.timeIntervalSince1970 / 60).rounded(.down)) }
        let (start, end) = (minute(start), minute(end))

        return first { other in
            guard other.id != id || id == nil, !other.isCancelled else { return false }
            let otherStart = minute(other.date)
            if let otherEnd = other.validEndDate.map(minute) {
                return start < otherEnd && otherStart < end
            }
            return otherStart >= start && otherStart < end // Sin hora de término: solo cuenta su inicio
        }
    }
}

/// Tratamientos utilizados en una cita finalizada: qué se aplicó en cada uno.
/// Android ignora este campo y no lo borra.
struct AppointmentTreatments: Codable, Equatable {
    var dye: String?           // Tinte
    var bleach: String?        // Decoloración
    var straightening: String? // Alisado

    /// Devuelve nil si no se escribió nada, para no guardar un campo vacío
    init?(dye: String, bleach: String, straightening: String) {
        self.dye = dye.trimmedOrNil
        self.bleach = bleach.trimmedOrNil
        self.straightening = straightening.trimmedOrNil
        if entries.isEmpty { return nil }
    }

    /// Solo los tratamientos con texto, con su nombre visible
    var entries: [(title: String, detail: String)] {
        [("Tinte", dye), ("Decoloración", bleach), ("Alisado", straightening)]
            .compactMap { title, detail in detail.map { (title, $0) } }
    }
}

/// Fórmula de colorimetría de una cita finalizada. Todo es texto libre, para poder
/// anotar mezclas como "30 g + 15 g". Android ignora este campo y no lo borra.
struct ColorFormula: Codable, Equatable {
    var brand: String?          // Marca utilizada
    var shades: String?         // Tonos y numeraciones
    var grams: String?          // Gramos utilizados
    var peroxide: String?       // Peróxido y volumen
    var processingTime: String? // Tiempo de pose
    var result: String?         // Resultado obtenido

    /// Copia sin espacios sobrantes, o nil si no se escribió nada
    var cleaned: ColorFormula? {
        let formula = ColorFormula(
            brand: brand?.trimmedOrNil,
            shades: shades?.trimmedOrNil,
            grams: grams?.trimmedOrNil,
            peroxide: peroxide?.trimmedOrNil,
            processingTime: processingTime?.trimmedOrNil,
            result: result?.trimmedOrNil
        )
        return formula == ColorFormula() ? nil : formula
    }

    /// Marca y tonos en una línea, para las listas
    var summary: String? {
        [brand, shades].compactMap { $0 }.joined(separator: " · ").trimmedOrNil
    }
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

extension String {
    /// Texto sin espacios al inicio y al final, o nil si queda vacío
    var trimmedOrNil: String? {
        let trimmed = trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }
}

extension Optional where Wrapped == String {
    /// Android guarda "" en lugar de null para los textos vacíos
    var nilIfEmpty: String? {
        guard let self, !self.isEmpty else { return nil }
        return self
    }
}
