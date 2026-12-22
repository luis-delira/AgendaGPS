import Foundation
import UIKit
import UniformTypeIdentifiers

/// Abre WhatsApp con un mensaje ya escrito para un número concreto.
enum WhatsApp {
    /// Código de país que se agrega a los números de 10 dígitos (México)
    static let defaultCountryCode = "52"

    /// Deja solo los dígitos y agrega el código de país si falta.
    /// wa.me necesita el número completo en formato internacional, sin "+".
    static func normalizedPhone(_ phone: String) -> String? {
        let digits = phone.filter(\.isNumber)
        guard !digits.isEmpty else { return nil }
        if digits.count == 10 {
            return defaultCountryCode + digits
        }
        return digits
    }

    /// Indica si el teléfono sirve para enviar un WhatsApp
    static func canSend(to phone: String?) -> Bool {
        guard let phone else { return false }
        return normalizedPhone(phone) != nil
    }

    /// Abre la conversación con el mensaje listo para enviar
    static func send(_ message: String, to phone: String?) {
        guard let phone, let number = normalizedPhone(phone) else { return }

        // Codificamos todo lo que no sea letra, número o -._~ (incluidos &, + y =)
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "-._~"))
        let text = message.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""

        if let url = URL(string: "https://wa.me/\(number)?text=\(text)") {
            UIApplication.shared.open(url)
        }
    }
}

extension WhatsApp {
    /// Deja una imagen copiada para pegarla en el chat. Solo en este teléfono
    /// y durante 10 minutos, para no dejar datos de la clienta en el portapapeles.
    static func copyImage(_ pngData: Data) {
        UIPasteboard.general.setItems(
            [[UTType.png.identifier: pngData]],
            options: [.localOnly: true, .expirationDate: Date().addingTimeInterval(600)]
        )
    }
}

// MARK: - Mensajes

extension WhatsApp {
    /// Mensaje con el estado de la tarjeta de fidelidad y una invitación a completarla
    static func loyaltyCardMessage(for client: Client) -> String {
        let max = Client.maxLoyaltyStamps
        let stamps = min(client.stampCount, max)
        let remaining = max - stamps
        let card = String(repeating: "💖", count: stamps) + String(repeating: "🤍", count: remaining)
        let firstName = client.name.split(separator: " ").first.map(String.init) ?? client.name

        let encouragement: String
        switch remaining {
        case 0:
            encouragement = "🎁 ¡Completaste tu tarjeta! Tu premio te está esperando en tu próxima visita."
        case 1:
            encouragement = "¡Solo te falta 1 sello para ganar tu premio! 🎁 Te esperamos muy pronto."
        case max:
            encouragement = "Con cada visita sumas un sello. ¡Completa los \(max) y gana tu premio! 🎁"
        default:
            encouragement = "¡Vas muy bien! Te faltan \(remaining) sellos para ganar tu premio. 🎁 Agenda tu próxima cita y sigue sumando."
        }

        return """
        ¡Hola \(firstName)! ✨

        Así va tu tarjeta de fidelidad:
        \(card)
        Llevas \(stamps) de \(max) sellos.

        \(encouragement)
        """
    }

    /// Invitación a responder la encuesta de satisfacción
    static func surveyMessage(for appointment: Appointment, link: String) -> String {
        let firstName = appointment.clientName.split(separator: " ").first.map(String.init) ?? appointment.clientName
        return """
        ¡Hola \(firstName)! 💖

        Gracias por tu visita. ¿Nos cuentas cómo te fue con tu servicio de \(appointment.serviceName)? Es una encuesta muy corta:

        \(link)

        ¡Tu opinión nos ayuda a mejorar! ✨
        """
    }

    /// Recordatorio de una cita
    static func appointmentReminderMessage(for appointment: Appointment) -> String {
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        formatter.locale = Locale(identifier: "es_MX")
        let fecha = formatter.string(from: appointment.date)
        return "Hola \(appointment.clientName), te recordamos tu cita de \(appointment.serviceName) para el día \(fecha). ¡Te esperamos!"
    }
}
