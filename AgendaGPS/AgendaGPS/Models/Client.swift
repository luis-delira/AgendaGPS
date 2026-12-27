import Foundation
import FirebaseFirestore

/// Clienta. Se guarda en `users/{uid}/clients/{id}` con el mismo formato que usa
/// la app de Android, para que ambas apps compartan los datos.
struct Client: Identifiable, Codable {
    var id: String? = nil   // ID del documento (numérico, p. ej. "12"); no es un campo
    var name: String
    var phoneNumber: String
    var email: String?
    var notes: String?
    var photoFilename: String? // Foto de perfil guardada en este teléfono (nombre del archivo)
    var birthday: Date?     // Solo iOS (Android lo ignora)
    var loyaltyStamps: Int? // Sellos de la tarjeta de fidelidad (0-6)
    var hairDiagnosis: HairDiagnosis? // Historial y diagnóstico capilar (solo iOS)

    // Nombres de los campos en Firestore (formato de Android)
    enum CodingKeys: String, CodingKey, CaseIterable {
        case numericId = "id"
        case name
        case phone
        case email
        case notes
        // La foto de Android (imageUri, en Hostinger) no se lee ni se modifica desde iOS
        case iosLocalImage   // Foto guardada solo en este iPhone (Android lo ignora)
        case stamps
        case birthday
        case hairDiagnosis
    }

    init(id: String? = nil, name: String, phoneNumber: String, email: String? = nil,
         notes: String? = nil, photoFilename: String? = nil, birthday: Date? = nil, loyaltyStamps: Int? = nil,
         hairDiagnosis: HairDiagnosis? = nil) {
        self.id = id
        self.name = name
        self.phoneNumber = phoneNumber
        self.email = email
        self.notes = notes
        self.photoFilename = photoFilename
        self.birthday = birthday
        self.loyaltyStamps = loyaltyStamps
        self.hairDiagnosis = hairDiagnosis
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? ""
        phoneNumber = try c.decodeIfPresent(String.self, forKey: .phone) ?? ""
        email = (try c.decodeIfPresent(String.self, forKey: .email)).nilIfEmpty
        notes = (try c.decodeIfPresent(String.self, forKey: .notes)).nilIfEmpty
        photoFilename = (try c.decodeIfPresent(String.self, forKey: .iosLocalImage)).nilIfEmpty
        loyaltyStamps = try c.decodeIfPresent(Int.self, forKey: .stamps)
        birthday = try? c.decodeIfPresent(Date.self, forKey: .birthday)
        hairDiagnosis = try? c.decodeIfPresent(HairDiagnosis.self, forKey: .hairDiagnosis)
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        // Android necesita el ID numérico también como campo
        if let id, let numericId = Int(id) {
            try c.encode(numericId, forKey: .numericId)
        }
        try c.encode(name, forKey: .name)
        try c.encode(phoneNumber, forKey: .phone)
        try c.encodeIfPresent(email, forKey: .email)
        try c.encodeIfPresent(notes, forKey: .notes)
        try c.encodeIfPresent(photoFilename, forKey: .iosLocalImage)
        try c.encodeIfPresent(loyaltyStamps, forKey: .stamps)
        try c.encodeIfPresent(birthday, forKey: .birthday)
        try c.encodeIfPresent(hairDiagnosis, forKey: .hairDiagnosis)
    }
}

extension Client {
    // Campos que maneja la app de iOS (se usan para actualizar sin borrar los demás)
    static let firestoreFields = CodingKeys.allCases.map(\.rawValue)

    // Número máximo de sellos para ganar el premio (igual que en Android)
    static let maxLoyaltyStamps = 6

    // Sellos actuales (0 si la clienta aún no tiene tarjeta)
    var stampCount: Int {
        loyaltyStamps ?? 0
    }

    /// "34 años", o nil si no hay fecha de nacimiento o el año no se indicó (es el actual)
    var ageText: String? {
        guard let birthday,
              let age = Calendar.current.dateComponents([.year], from: Calendar.current.startOfDay(for: birthday), to: Date()).year,
              age > 0 else { return nil }
        return age == 1 ? "1 año" : "\(age) años"
    }

    // Indica si hoy es su cumpleaños
    var isBirthdayToday: Bool {
        guard let birthday = birthday else { return false }
        let today = Calendar.current.dateComponents([.month, .day], from: Date())
        let bday = Calendar.current.dateComponents([.month, .day], from: birthday)
        return today.month == bday.month && today.day == bday.day
    }
}

// MARK: - Orden y búsqueda

extension Array where Element == Client {
    /// Orden alfabético en español, sin distinguir mayúsculas (la Ñ va después de la N)
    func sortedByName() -> [Client] {
        sorted {
            $0.name.trimmingCharacters(in: .whitespaces).compare(
                $1.name.trimmingCharacters(in: .whitespaces),
                options: .caseInsensitive,
                range: nil,
                locale: Locale(identifier: "es_MX")
            ) == .orderedAscending
        }
    }

    /// Clientas cuyo nombre contiene todas las palabras buscadas, sin importar
    /// mayúsculas, acentos ni el orden
    func matching(name query: String) -> [Client] {
        let words = query.split(whereSeparator: \.isWhitespace)
        guard !words.isEmpty else { return self }
        return filter { client in
            words.allSatisfy { client.name.localizedStandardContains($0) }
        }
    }

    /// Igual, pero también busca en los dígitos del teléfono, sin importar espacios, guiones,
    /// paréntesis ni el código de país. Si la búsqueda tiene letras, solo cuenta el nombre.
    func matching(nameOrPhone query: String) -> [Client] {
        let digits = query.contains(where: \.isLetter) ? "" : String(query.filter(\.isNumber).suffix(10))
        let byName = Set(matching(name: query).map(\.id))
        return filter { client in
            byName.contains(client.id) || (!digits.isEmpty && client.phoneNumber.filter(\.isNumber).contains(digits))
        }
    }
}
