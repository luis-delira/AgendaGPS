import Foundation

/// Encuesta de satisfacción de una cita. Se guarda en `surveys/{token}`; el token
/// aleatorio va en el enlace que recibe la clienta. Como la página de la encuesta es
/// pública, aquí solo va el nombre de pila y el servicio: nunca teléfono ni diagnóstico.
struct Survey: Identifiable, Codable, Equatable {
    static let answeredStatus = "answered"
    static let pendingStatus = "pending"

    var id: String = ""        // Token (ID del documento); no es un campo
    var firstName: String
    var serviceName: String
    var status: String
    var createdAt: Date?
    var answeredAt: Date?
    var answers: SurveyAnswers?

    enum CodingKeys: String, CodingKey {
        case firstName, serviceName, status, createdAt, answeredAt, answers
    }

    var isAnswered: Bool { status == Self.answeredStatus && answers != nil }
}

/// Respuestas de la clienta. Los campos y valores coinciden con los de la página web
/// (firebase/public/encuesta.html) y con las reglas de Firestore.
struct SurveyAnswers: Codable, Equatable {
    /// ¿Qué te pareció el resultado del servicio?
    enum Result: String, Codable, CaseIterable, Identifiable {
        case loved = "encanto"
        case satisfied = "satisfecha"
        case couldImprove = "puedeMejorar"
        case notExpected = "noEsperaba"

        var id: String { rawValue }

        var title: String {
            switch self {
            case .loved: "¡Me encantó!"
            case .satisfied: "Muy satisfecha"
            case .couldImprove: "Puede mejorar"
            case .notExpected: "No fue lo que esperaba"
            }
        }

        var isPositive: Bool { self == .loved || self == .satisfied }
    }

    /// ¿Cómo te sentiste durante tu cita?
    enum Comfort: String, Codable, CaseIterable, Identifiable {
        case pampered = "consentida"
        case comfortable = "comoda"
        case couldImprove = "podriaMejorar"

        var id: String { rawValue }

        var title: String {
            switch self {
            case .pampered: "Muy cómoda y consentida"
            case .comfortable: "Cómoda"
            case .couldImprove: "Hay algo que podríamos mejorar"
            }
        }
    }

    /// Caritas de la pregunta de atención, de 1 a 5
    private static let faces = ["😢", "🙁", "😐", "😊", "🥰"]

    static func face(_ rating: Int) -> String {
        faces[min(max(rating, 1), faces.count) - 1]
    }

    var atencion: Int          // 1 a 5
    var servicio: Result?      // nil en las encuestas con las preguntas anteriores
    var cita: Comfort?         // nil en las encuestas con las preguntas anteriores
    var gusto: String?
    var mejorar: String?
}

/// Resumen de todas las encuestas, listo para las gráficas.
struct SurveyStats {
    struct OptionCount: Identifiable {
        let title: String
        let count: Int
        var id: String { title }
    }

    struct MonthAverage: Identifiable {
        let month: Date
        let average: Double
        let count: Int
        var id: Date { month }
    }

    struct Comment: Identifiable {
        let id: String         // Token de la encuesta
        let text: String
        let firstName: String
        let serviceName: String
    }

    let sentCount: Int
    let answeredCount: Int
    let average: Double                    // Atención, de 1 a 5
    let satisfiedRate: Double?             // 0 a 1; nil si nadie ha respondido esa pregunta
    let attention: [OptionCount]           // De 🥰 a 😢
    let results: [OptionCount]
    let comfort: [OptionCount]
    let monthly: [MonthAverage]            // Últimos 6 meses con respuestas
    let liked: [Comment]                   // Los 3 más recientes
    let toImprove: [Comment]               // Los 3 más recientes

    init(surveys: [Survey], calendar: Calendar = .current) {
        let answered = surveys.filter(\.isAnswered)
        let answers = answered.compactMap(\.answers)
        let serviceResults = answers.compactMap(\.servicio)
        let comforts = answers.compactMap(\.cita)

        func mean(_ values: [Int]) -> Double {
            values.isEmpty ? 0 : Double(values.reduce(0, +)) / Double(values.count)
        }

        sentCount = surveys.count
        answeredCount = answers.count
        average = mean(answers.map(\.atencion))
        satisfiedRate = serviceResults.isEmpty
            ? nil
            : Double(serviceResults.filter(\.isPositive).count) / Double(serviceResults.count)

        attention = (1...5).reversed().map { rating in
            OptionCount(title: SurveyAnswers.face(rating), count: answers.filter { $0.atencion == rating }.count)
        }
        results = SurveyAnswers.Result.allCases.map { option in
            OptionCount(title: option.title, count: serviceResults.filter { $0 == option }.count)
        }
        comfort = SurveyAnswers.Comfort.allCases.map { option in
            OptionCount(title: option.title, count: comforts.filter { $0 == option }.count)
        }

        let byMonth = Dictionary(grouping: answered.filter { $0.answeredAt != nil }) { survey in
            calendar.dateInterval(of: .month, for: survey.answeredAt!)!.start
        }
        monthly = Array(byMonth.map { month, items in
            MonthAverage(month: month, average: mean(items.compactMap { $0.answers?.atencion }), count: items.count)
        }
        .sorted { $0.month < $1.month }
        .suffix(6))

        let newestFirst = answered.sorted { ($0.answeredAt ?? .distantPast) > ($1.answeredAt ?? .distantPast) }
        func latest(_ field: KeyPath<SurveyAnswers, String?>) -> [Comment] {
            Array(newestFirst.compactMap { survey in
                guard let text = survey.answers?[keyPath: field], !text.isEmpty else { return nil }
                return Comment(id: survey.id, text: text, firstName: survey.firstName, serviceName: survey.serviceName)
            }
            .prefix(3))
        }
        liked = latest(\.gusto)
        toImprove = latest(\.mejorar)
    }
}
