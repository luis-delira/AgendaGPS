import Foundation

/// Historial y diagnóstico capilar de una clienta.
/// Se guarda en Firestore dentro del documento de la clienta (campo `hairDiagnosis`);
/// la app de Android lo ignora y no lo borra.
struct HairDiagnosis: Codable, Equatable {
    var hairType: HairType?
    var length: HairLength?
    var thickness: HairThickness?
    var conditions: [HairCondition] = []   // Puede tener varias
    var chemicalProcesses: [String] = []   // Procesos químicos anteriores (texto libre)
    var hasDye = false                     // Tinte anterior
    var hasBleach = false                  // Decoloración anterior
    var hasStraightening = false           // Alisado anterior
    var dyeNotes: String?
    var bleachNotes: String?
    var straighteningNotes: String?
    var recommendations: String?           // Recomendaciones realizadas
    var homeProducts: String?              // Productos que utiliza en casa
    var updatedAt: Date?

    enum CodingKeys: String, CodingKey {
        case hairType, length, thickness, conditions, chemicalProcesses
        case condition // Formato anterior: una sola. Se sigue escribiendo para versiones sin actualizar
        case hasDye, hasBleach, hasStraightening, dyeNotes, bleachNotes, straighteningNotes
        case recommendations, homeProducts, updatedAt
    }

    init() {}

    // Lectura tolerante: un valor desconocido o ausente no impide cargar a la clienta
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        hairType = (try? c.decodeIfPresent(String.self, forKey: .hairType)).flatMap(HairType.init(rawValue:))
        length = (try? c.decodeIfPresent(String.self, forKey: .length)).flatMap(HairLength.init(rawValue:))
        thickness = (try? c.decodeIfPresent(String.self, forKey: .thickness)).flatMap(HairThickness.init(rawValue:))
        let saved = (try? c.decodeIfPresent([String].self, forKey: .conditions))
            ?? (try? c.decodeIfPresent(String.self, forKey: .condition)).map { [$0] } ?? []
        conditions = HairCondition.allCases.filter { saved.contains($0.rawValue) }
        chemicalProcesses = (try? c.decodeIfPresent([String].self, forKey: .chemicalProcesses)) ?? []
        hasDye = (try? c.decodeIfPresent(Bool.self, forKey: .hasDye)) ?? false
        hasBleach = (try? c.decodeIfPresent(Bool.self, forKey: .hasBleach)) ?? false
        hasStraightening = (try? c.decodeIfPresent(Bool.self, forKey: .hasStraightening)) ?? false
        dyeNotes = (try? c.decodeIfPresent(String.self, forKey: .dyeNotes)).nilIfEmpty
        bleachNotes = (try? c.decodeIfPresent(String.self, forKey: .bleachNotes)).nilIfEmpty
        straighteningNotes = (try? c.decodeIfPresent(String.self, forKey: .straighteningNotes)).nilIfEmpty
        recommendations = (try? c.decodeIfPresent(String.self, forKey: .recommendations)).nilIfEmpty
        homeProducts = (try? c.decodeIfPresent(String.self, forKey: .homeProducts)).nilIfEmpty
        updatedAt = try? c.decodeIfPresent(Date.self, forKey: .updatedAt)
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encodeIfPresent(hairType?.rawValue, forKey: .hairType)
        try c.encodeIfPresent(length?.rawValue, forKey: .length)
        try c.encodeIfPresent(thickness?.rawValue, forKey: .thickness)
        try c.encode(conditions.map(\.rawValue), forKey: .conditions)
        try c.encodeIfPresent(conditions.first?.rawValue, forKey: .condition)
        try c.encode(chemicalProcesses, forKey: .chemicalProcesses)
        try c.encode(hasDye, forKey: .hasDye)
        try c.encode(hasBleach, forKey: .hasBleach)
        try c.encode(hasStraightening, forKey: .hasStraightening)
        try c.encodeIfPresent(hasDye ? dyeNotes?.trimmedOrNil : nil, forKey: .dyeNotes)
        try c.encodeIfPresent(hasBleach ? bleachNotes?.trimmedOrNil : nil, forKey: .bleachNotes)
        try c.encodeIfPresent(hasStraightening ? straighteningNotes?.trimmedOrNil : nil, forKey: .straighteningNotes)
        try c.encodeIfPresent(recommendations, forKey: .recommendations)
        try c.encodeIfPresent(homeProducts, forKey: .homeProducts)
        try c.encodeIfPresent(updatedAt, forKey: .updatedAt)
    }

    /// Tratamientos marcados, con sus notas: "Tinte: 7.1 hace dos meses"
    var previousTreatments: [String] {
        [("Tinte", hasDye, dyeNotes), ("Decoloración", hasBleach, bleachNotes), ("Alisado", hasStraightening, straighteningNotes)]
            .filter(\.1)
            .map { title, _, notes in notes.map { "\(title): \($0)" } ?? title }
    }
}

/// Opciones con nombre visible, para mostrarlas en selectores
protocol HairOption: CaseIterable, Identifiable, RawRepresentable, Hashable where RawValue == String {
    var label: String { get }
}

extension HairOption {
    var id: String { rawValue }
}

enum HairType: String, HairOption {
    case lacio, ondulado, rizado

    var label: String { rawValue.capitalized }
}

enum HairLength: String, HairOption {
    case hombros, bra, espalda, cintura

    var label: String {
        switch self {
        case .hombros: return "Hombros"
        case .bra: return "Bra"
        case .espalda: return "Espalda"
        case .cintura: return "Cintura"
        }
    }
}

enum HairThickness: String, HairOption {
    case fino, medio, grueso

    var label: String { rawValue.capitalized }
}

enum HairCondition: String, HairOption {
    case saludable, reseco, poroso, sensibilizado, danado

    var label: String {
        switch self {
        case .saludable: return "Saludable"
        case .reseco: return "Reseco"
        case .poroso: return "Poroso"
        case .sensibilizado: return "Sensibilizado"
        case .danado: return "Dañado"
        }
    }
}
