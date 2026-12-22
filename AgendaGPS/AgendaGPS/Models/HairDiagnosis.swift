import Foundation

/// Historial y diagnóstico capilar de una clienta.
/// Se guarda en Firestore dentro del documento de la clienta (campo `hairDiagnosis`);
/// la app de Android lo ignora y no lo borra.
struct HairDiagnosis: Codable, Equatable {
    var hairType: HairType?
    var length: HairLength?
    var thickness: HairThickness?
    var condition: HairCondition?
    var chemicalProcesses: [String] = []   // Procesos químicos anteriores (texto libre)
    var hasDye = false                     // Tinte anterior
    var hasBleach = false                  // Decoloración anterior
    var hasStraightening = false           // Alisado anterior
    var recommendations: String?           // Recomendaciones realizadas
    var homeProducts: String?              // Productos que utiliza en casa
    var updatedAt: Date?

    enum CodingKeys: String, CodingKey {
        case hairType, length, thickness, condition, chemicalProcesses
        case hasDye, hasBleach, hasStraightening, recommendations, homeProducts, updatedAt
    }

    init() {}

    // Lectura tolerante: un valor desconocido o ausente no impide cargar a la clienta
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        hairType = (try? c.decodeIfPresent(String.self, forKey: .hairType)).flatMap(HairType.init(rawValue:))
        length = (try? c.decodeIfPresent(String.self, forKey: .length)).flatMap(HairLength.init(rawValue:))
        thickness = (try? c.decodeIfPresent(String.self, forKey: .thickness)).flatMap(HairThickness.init(rawValue:))
        condition = (try? c.decodeIfPresent(String.self, forKey: .condition)).flatMap(HairCondition.init(rawValue:))
        chemicalProcesses = (try? c.decodeIfPresent([String].self, forKey: .chemicalProcesses)) ?? []
        hasDye = (try? c.decodeIfPresent(Bool.self, forKey: .hasDye)) ?? false
        hasBleach = (try? c.decodeIfPresent(Bool.self, forKey: .hasBleach)) ?? false
        hasStraightening = (try? c.decodeIfPresent(Bool.self, forKey: .hasStraightening)) ?? false
        recommendations = (try? c.decodeIfPresent(String.self, forKey: .recommendations)).nilIfEmpty
        homeProducts = (try? c.decodeIfPresent(String.self, forKey: .homeProducts)).nilIfEmpty
        updatedAt = try? c.decodeIfPresent(Date.self, forKey: .updatedAt)
    }

    func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encodeIfPresent(hairType?.rawValue, forKey: .hairType)
        try c.encodeIfPresent(length?.rawValue, forKey: .length)
        try c.encodeIfPresent(thickness?.rawValue, forKey: .thickness)
        try c.encodeIfPresent(condition?.rawValue, forKey: .condition)
        try c.encode(chemicalProcesses, forKey: .chemicalProcesses)
        try c.encode(hasDye, forKey: .hasDye)
        try c.encode(hasBleach, forKey: .hasBleach)
        try c.encode(hasStraightening, forKey: .hasStraightening)
        try c.encodeIfPresent(recommendations, forKey: .recommendations)
        try c.encodeIfPresent(homeProducts, forKey: .homeProducts)
        try c.encodeIfPresent(updatedAt, forKey: .updatedAt)
    }

    /// Procesos previos marcados (tinte, decoloración, alisado)
    var previousTreatments: [String] {
        var list: [String] = []
        if hasDye { list.append("Tinte") }
        if hasBleach { list.append("Decoloración") }
        if hasStraightening { list.append("Alisado") }
        return list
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
