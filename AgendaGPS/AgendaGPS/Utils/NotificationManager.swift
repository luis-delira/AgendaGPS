import Foundation
internal import Combine
import UserNotifications
import SwiftUI

class NotificationManager: NSObject, ObservableObject, UNUserNotificationCenterDelegate {
    
    static let shared = NotificationManager()
    @Published var pendingNotifications: [UNNotificationRequest] = []
    @Published var openBirthdays = false // Se tocó el aviso mensual de cumpleaños
    private var monthlyBirthdays: [Int: String]?
    
    override init() {
        super.init()
        UNUserNotificationCenter.current().delegate = self
    }
    
    func requestAuthorization() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { success, _ in
            if success { print("Notificaciones permitidas") }
        }
    }
    
    func programarNotificacion(para appointment: Appointment, avisar24h: Bool = true, avisar30m: Bool = true) {
        // Sin el ID del documento no podríamos cancelar las alertas después
        guard let id = appointment.id else {
            print("No se programaron recordatorios: la cita no tiene ID")
            return
        }
        cancelarNotificacion(id: id)
        
        let formatter = DateFormatter()
        formatter.timeStyle = .short
        let horaStr = formatter.string(from: appointment.date)
        
        if avisar24h {
            let tiempo24h = appointment.date.addingTimeInterval(-24 * 60 * 60)
            if tiempo24h > Date() {
                let content24h = UNMutableNotificationContent()
                content24h.title = "¡Cita de mañana con: \(appointment.clientName)!"
                content24h.body = "Recuerda: Mañana a las \(horaStr) tienes un servicio de \(appointment.serviceName)."
                content24h.sound = .default
                let dateComponents = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: tiempo24h)
                let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: false)
                let request = UNNotificationRequest(identifier: "\(id)-24h", content: content24h, trigger: trigger)
                UNUserNotificationCenter.current().add(request)
            }
        }
        
        if avisar30m {
            let tiempo30m = appointment.date.addingTimeInterval(-30 * 60)
            if tiempo30m > Date() {
                let content30m = UNMutableNotificationContent()
                content30m.title = "Cita en seguida: \(appointment.clientName)"
                content30m.body = "Tienes un servicio de \(appointment.serviceName) a las \(horaStr)."
                content30m.sound = .default
                let dateComponents = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: tiempo30m)
                let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: false)
                let request = UNNotificationRequest(identifier: "\(id)-30m", content: content30m, trigger: trigger)
                UNUserNotificationCenter.current().add(request)
            }
        }
        
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { self.fetchPendingNotifications() }
    }
    
    // Indica qué recordatorios (24 h / 30 min) siguen pendientes para una cita
    func recordatoriosPendientes(id: String) async -> (avisar24h: Bool, avisar30m: Bool) {
        let ids = Set(await UNUserNotificationCenter.current().pendingNotificationRequests().map(\.identifier))
        return (ids.contains("\(id)-24h"), ids.contains("\(id)-30m"))
    }
    
    func cancelarNotificacion(id: String) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["\(id)-24h", "\(id)-30m"])
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { self.fetchPendingNotifications() }
    }
    
    // --- NOTIFICACIONES DE CUMPLEAÑOS ---
    func scheduleBirthdayNotification(for client: Client) {
        guard let id = client.id, let birthday = client.birthday else { return }
        
        cancelBirthdayNotification(id: id)
        
        let content = UNMutableNotificationContent()
        content.title = "Cumple de clienta! 🎂"
        
        // FIX: Cambiamos el texto para que tenga sentido leerlo hoy o dentro de 5 meses
        content.body = "Es el cumple de \(client.name). Enviale un bonito mensaje."
        content.sound = .default
        
        var dateComponents = Calendar.current.dateComponents([.month, .day], from: birthday)
        dateComponents.hour = 9 // Sonará a las 9:00 AM
        dateComponents.minute = 0
        
        let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: true)
        let request = UNNotificationRequest(identifier: "\(id)-birthday", content: content, trigger: trigger)
        
        UNUserNotificationCenter.current().add(request)
        
        // Actualizamos la lista de alertas al instante
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { self.fetchPendingNotifications() }
    }
    
    func cancelBirthdayNotification(id: String) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["\(id)-birthday"])
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { self.fetchPendingNotifications() }
    }
    
    /// Aviso el día 1 de cada mes, a las 9:00, con las cumpleañeras de ese mes. Se vuelve a
    /// programar solo si cambian los datos. Los meses sin cumpleaños no avisan.
    func scheduleMonthlyBirthdays(clients: [Client]) {
        var summaries: [Int: String] = [:]
        for month in 1...12 {
            summaries[month] = MessageGroup.birthdaySummary(in: month, clients: clients)
        }
        guard summaries != monthlyBirthdays else { return }
        monthlyBirthdays = summaries
        
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: (1...12).map { "cumpleaneras-\($0)" })
        let months = Calendar(identifier: .gregorian).monthNames
        for (month, summary) in summaries {
            let content = UNMutableNotificationContent()
            content.title = "🎂 Cumpleañeras de \(months[month - 1])"
            content.body = "\(summary). Toca para felicitarlas."
            content.sound = .default
            let trigger = UNCalendarNotificationTrigger(dateMatching: DateComponents(month: month, day: 1, hour: 9), repeats: true)
            center.add(UNNotificationRequest(identifier: "cumpleaneras-\(month)", content: content, trigger: trigger))
        }
    }
    
    struct Notice {
        let id: String
        let title: String
        let body: String
    }
    
    /// Avisa una sola vez de cada respuesta nueva de una clienta. `notices` son todas las que hay
    /// en el servidor: la primera vez solo se anotan, para no avisar de las antiguas.
    func announceNew(_ notices: [Notice], kind: String, userId: String) {
        let key = "avisos-\(kind)-\(userId)"
        let seen = UserDefaults.standard.stringArray(forKey: key).map(Set.init)
        let ids = Set(notices.map(\.id))
        guard seen != ids else { return }
        UserDefaults.standard.set(Array(ids), forKey: key)
        guard let seen else { return }
        
        for notice in notices where !seen.contains(notice.id) {
            let content = UNMutableNotificationContent()
            content.title = notice.title
            content.body = notice.body
            content.sound = .default
            UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "\(kind)-\(notice.id)", content: content, trigger: nil))
        }
    }
    
    func cancelMonthlyBirthdays() {
        monthlyBirthdays = nil
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: (1...12).map { "cumpleaneras-\($0)" })
    }
    
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completionHandler: @escaping () -> Void) {
        if response.notification.request.identifier.hasPrefix("cumpleaneras-") {
            DispatchQueue.main.async { self.openBirthdays = true }
        }
        completionHandler()
    }
    
    func fetchPendingNotifications() {
        UNUserNotificationCenter.current().getPendingNotificationRequests { requests in
            DispatchQueue.main.async {
                self.pendingNotifications = requests.sorted { req1, req2 in
                    guard let t1 = req1.trigger as? UNCalendarNotificationTrigger, let d1 = t1.nextTriggerDate(),
                          let t2 = req2.trigger as? UNCalendarNotificationTrigger, let d2 = t2.nextTriggerDate() else { return false }
                    return d1 < d2
                }
            }
        }
    }
    
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }
}

private extension Calendar {
    var monthNames: [String] {
        var calendar = self
        calendar.locale = Locale(identifier: "es_MX")
        return calendar.monthSymbols
    }
}
