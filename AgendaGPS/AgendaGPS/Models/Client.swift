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
    var imageUrl: String?   // URL http (Hostinger) o nombre de archivo local de iOS
    var birthday: Date?     // Solo iOS (Android lo ignora)
    var loyaltyStamps: Int? // Sellos de la tarjeta de fidelidad (0-6)

    // Nombres de los campos en Firestore (formato de Android)
    enum CodingKeys: String, CodingKey, CaseIterable {
        case numericId = "id"
        case name
        case phone
        case email
        case notes
        case imageUri
        case iosLocalImage   // Foto guardada solo en este iPhone (Android lo ignora)
        case stamps
        case birthday
    }

    init(id: String? = nil, name: String, phoneNumber: String, email: String? = nil,
         notes: String? = nil, imageUrl: String? = nil, birthday: Date? = nil, loyaltyStamps: Int? = nil) {
        self.id = id
        self.name = name
        self.phoneNumber = phoneNumber
        self.email = email
        self.notes = notes
        self.imageUrl = imageUrl
        self.birthday = birthday
        self.loyaltyStamps = loyaltyStamps
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? ""
        phoneNumber = try c.decodeIfPresent(String.self, forKey: .phone) ?? ""
        email = (try c.decodeIfPresent(String.self, forKey: .email)).nilIfEmpty
        notes = (try c.decodeIfPresent(String.self, forKey: .notes)).nilIfEmpty
        // Preferimos la URL compartida (la ven ambas apps); si no hay, la foto local de iOS
        let sharedImage = (try c.decodeIfPresent(String.self, forKey: .imageUri)).nilIfEmpty
        let localImage = (try c.decodeIfPresent(String.self, forKey: .iosLocalImage)).nilIfEmpty
        imageUrl = sharedImage ?? localImage
        loyaltyStamps = try c.decodeIfPresent(Int.self, forKey: .stamps)
        birthday = try? c.decodeIfPresent(Date.self, forKey: .birthday)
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
        if let imageUrl {
            // Las URLs las puede ver Android; los archivos locales van en un campo aparte
            try c.encode(imageUrl, forKey: imageUrl.hasPrefix("http") ? .imageUri : .iosLocalImage)
        }
        try c.encodeIfPresent(loyaltyStamps, forKey: .stamps)
        try c.encodeIfPresent(birthday, forKey: .birthday)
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

    // Helper to check if today is their birthday
    var isBirthdayToday: Bool {
        guard let birthday = birthday else { return false }
        let today = Calendar.current.dateComponents([.month, .day], from: Date())
        let bday = Calendar.current.dateComponents([.month, .day], from: birthday)
        return today.month == bday.month && today.day == bday.day
    }
}
