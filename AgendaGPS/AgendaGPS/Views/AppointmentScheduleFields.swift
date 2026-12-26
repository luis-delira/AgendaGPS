import SwiftUI

/// Fecha, hora de inicio y hora de término de una cita. Al mover el inicio, el término
/// se mueve igual, para conservar la duración.
struct AppointmentScheduleFields: View {
    @Binding var start: Date
    @Binding var end: Date

    var body: some View {
        DatePicker("Fecha e inicio", selection: Binding(get: { start }, set: { newStart in
            end = end.addingTimeInterval(newStart.timeIntervalSince(start))
            start = newStart
        }))

        DatePicker("Término", selection: Binding(get: { end }, set: { picked in
            // Solo se elige la hora: el día es el de la cita
            let time = Calendar.current.dateComponents([.hour, .minute], from: picked)
            end = Calendar.current.date(bySettingHour: time.hour ?? 0, minute: time.minute ?? 0, second: 0, of: start) ?? picked
        }), displayedComponents: .hourAndMinute)

        if end <= start {
            Text("La hora de término debe ser posterior a la de inicio.")
                .font(.footnote)
                .foregroundColor(.red)
        }
    }
}

extension View {
    /// Avisa de que la cita se empalma con otra y deja guardarla de todas formas.
    func overlapAlert(_ conflict: Binding<Appointment?>, onSave: @escaping () -> Void) -> some View {
        alert("Se empalma con otra cita", isPresented: Binding(
            get: { conflict.wrappedValue != nil },
            set: { if !$0 { conflict.wrappedValue = nil } }
        ), presenting: conflict.wrappedValue) { _ in
            Button("Guardar de todas formas", action: onSave)
            Button("Cambiar horario", role: .cancel) {}
        } message: { other in
            Text("\(other.clientName) tiene \(other.serviceName): \(other.timeRange)")
        }
    }
}
