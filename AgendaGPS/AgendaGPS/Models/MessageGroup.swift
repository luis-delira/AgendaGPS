import Foundation

/// Grupos de clientas a las que se puede escribir desde "Mensajes".
enum MessageGroup: String, CaseIterable, Identifiable {
    case all, birthdays, inactive

    static let inactiveDays = 60

    var id: String { rawValue }

    var title: String {
        switch self {
        case .all: "Todas"
        case .birthdays: "Cumpleañeras"
        case .inactive: "Sin venir"
        }
    }

    var explanation: String {
        switch self {
        case .all: "Todas las clientas con teléfono."
        case .birthdays: "Cumplen años este mes."
        case .inactive: "No han venido en \(Self.inactiveDays) días y no tienen cita próxima."
        }
    }

    /// "{nombre}" se cambia por el nombre de pila de cada clienta
    var template: String {
        switch self {
        case .all: "¡Hola {nombre}! ✨ Tengo novedades en Global Pink Studio. ¡Te espero!"
        case .birthdays: "¡Hola {nombre}! 🎂 Este mes celebro tu cumpleaños en Global Pink Studio. ¡Ven a consentirte, te espero! 💖"
        case .inactive: "¡Hola {nombre}! 💖 Hace tiempo que no te veo en Global Pink Studio. ¿Te agendo tu próxima cita?"
        }
    }

    func members(clients: [Client], appointments: [Appointment], now: Date = Date(), calendar: Calendar = .current) -> [Client] {
        switch self {
        case .all:
            return clients
        case .birthdays:
            return Self.birthdays(in: calendar.component(.month, from: now), clients: clients, calendar: calendar)
        case .inactive:
            let limit = calendar.date(byAdding: .day, value: -Self.inactiveDays, to: now)!
            let recent = Set(appointments.filter { !$0.isCancelled && $0.date >= limit }.map(\.clientId))
            return clients.filter { !recent.contains($0.id ?? "") }
        }
    }

    /// Cumpleañeras de un mes, por día
    static func birthdays(in month: Int, clients: [Client], calendar: Calendar = .current) -> [Client] {
        func day(_ client: Client) -> DateComponents? {
            client.birthday.map { calendar.dateComponents([.month, .day], from: $0) }
        }
        return clients.filter { day($0)?.month == month }.sorted { (day($0)?.day ?? 0) < (day($1)?.day ?? 0) }
    }

    /// "Ana (día 3), Eva (día 9) y 4 más", o nil si nadie cumple años ese mes
    static func birthdaySummary(in month: Int, clients: [Client], calendar: Calendar = .current) -> String? {
        let names = birthdays(in: month, clients: clients, calendar: calendar).map {
            "\($0.name.firstWord) (día \(calendar.component(.day, from: $0.birthday!)))"
        }
        guard !names.isEmpty else { return nil }
        let shown = names.prefix(3).joined(separator: ", ")
        return names.count > 3 ? "\(shown) y \(names.count - 3) más" : shown
    }
}

extension String {
    var firstWord: String {
        split(whereSeparator: \.isWhitespace).first.map(String.init) ?? self
    }
}
