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

/// Respuestas de la clienta. Los nombres coinciden con los de la página web
/// (firebase/public/encuesta.html) y con las reglas de Firestore.
struct SurveyAnswers: Codable, Equatable {
    var general: Int           // 1 a 5
    var atencion: Int          // 1 a 5
    var resultado: Int         // 1 a 5
    var recomienda: Bool
    var comentario: String?
}

/// Resumen de todas las encuestas, listo para las gráficas.
struct SurveyStats {
    struct StarCount: Identifiable {
        let stars: Int
        let count: Int
        var id: Int { stars }
    }

    struct QuestionAverage: Identifiable {
        let question: String
        let average: Double
        var id: String { question }
    }

    struct MonthAverage: Identifiable {
        let month: Date
        let average: Double
        let count: Int
        var id: Date { month }
    }

    let sentCount: Int
    let answeredCount: Int
    let average: Double
    let recommendRate: Double              // 0 a 1
    let distribution: [StarCount]          // De 5 a 1 estrellas
    let questionAverages: [QuestionAverage]
    let monthly: [MonthAverage]            // Últimos 6 meses con respuestas
    let recentComments: [Survey]

    init(surveys: [Survey], calendar: Calendar = .current) {
        let answered = surveys.filter(\.isAnswered)
        let answers = answered.compactMap(\.answers)

        func mean(_ values: [Int]) -> Double {
            values.isEmpty ? 0 : Double(values.reduce(0, +)) / Double(values.count)
        }

        sentCount = surveys.count
        answeredCount = answers.count
        average = mean(answers.map(\.general))
        recommendRate = answers.isEmpty ? 0 : Double(answers.filter(\.recomienda).count) / Double(answers.count)
        distribution = (1...5).reversed().map { stars in
            StarCount(stars: stars, count: answers.filter { $0.general == stars }.count)
        }
        questionAverages = [
            QuestionAverage(question: "Servicio", average: mean(answers.map(\.general))),
            QuestionAverage(question: "Atención", average: mean(answers.map(\.atencion))),
            QuestionAverage(question: "Resultado", average: mean(answers.map(\.resultado)))
        ]

        let byMonth = Dictionary(grouping: answered.filter { $0.answeredAt != nil }) { survey in
            calendar.dateInterval(of: .month, for: survey.answeredAt!)!.start
        }
        monthly = Array(byMonth.map { month, items in
            MonthAverage(month: month, average: mean(items.compactMap { $0.answers?.general }), count: items.count)
        }
        .sorted { $0.month < $1.month }
        .suffix(6))

        recentComments = Array(answered
            .filter { !($0.answers?.comentario ?? "").isEmpty }
            .sorted { ($0.answeredAt ?? .distantPast) > ($1.answeredAt ?? .distantPast) }
            .prefix(3))
    }
}
