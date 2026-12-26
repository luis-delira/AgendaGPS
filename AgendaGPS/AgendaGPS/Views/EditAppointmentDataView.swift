import SwiftUI

/// Cambia los datos con los que se creó la cita: clienta, servicio, precio, fecha y notas.
/// Se abre desde la cita solo cuando hace falta corregir algo.
struct EditAppointmentDataView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var clientsViewModel: ClientsViewModel
    @ObservedObject var viewModel: AppointmentsViewModel

    var appointment: Appointment

    @State private var selectedClientId: String
    @State private var serviceName: String
    @State private var price: Double?
    @State private var date: Date
    @State private var endDate: Date
    @State private var notes: String
    @State private var conflict: Appointment? // Cita con la que se empalma

    init(viewModel: AppointmentsViewModel, appointment: Appointment) {
        self.viewModel = viewModel
        self.appointment = appointment

        _selectedClientId = State(initialValue: appointment.clientId)
        _serviceName = State(initialValue: appointment.serviceName)
        _price = State(initialValue: appointment.price)
        _date = State(initialValue: appointment.date)
        _endDate = State(initialValue: appointment.endDate ?? appointment.date.addingTimeInterval(Appointment.defaultDuration))
        _notes = State(initialValue: appointment.notes ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Clienta")) {
                    if clientsViewModel.clients.isEmpty {
                        Text("Cargando clientas...")
                            .foregroundColor(.gray)
                    } else {
                        Picker("Seleccionar clienta", selection: $selectedClientId) {
                            ForEach(clientsViewModel.clients) { client in
                                Text(client.name).tag(client.id ?? "")
                            }
                        }
                    }
                }

                Section(header: Text("Detalles del servicio")) {
                    TextField("Servicio (p. ej. corte, tinte)", text: $serviceName)

                    TextField("Precio", value: $price, format: .currency(code: "MXN"))
                        .keyboardType(.decimalPad)

                    AppointmentScheduleFields(start: $date, end: $endDate)
                }

                Section(header: Text("Notas")) {
                    TextEditor(text: $notes)
                        .frame(height: 80)
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .overlapAlert($conflict, onSave: save)
            .navigationTitle("Datos de la cita")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar", action: checkAndSave)
                        .disabled(serviceName.trimmedOrNil == nil || price == nil || endDate <= date)
                }
            }
        }
    }

    private func checkAndSave() {
        // Si no cambió el horario, no tiene sentido volver a avisar
        let changed = date != appointment.date || endDate != appointment.endDate
        conflict = changed ? viewModel.appointments.overlapping(start: date, end: endDate, excluding: appointment.id) : nil
        if conflict == nil { save() }
    }

    private func save() {
        // Partimos de la versión en vivo para conservar lo que no se edita aquí
        var updated = viewModel.appointments.first { $0.id == appointment.id } ?? appointment

        if let client = clientsViewModel.clients.first(where: { $0.id == selectedClientId }), let clientId = client.id {
            updated.clientId = clientId
            updated.clientName = client.name
            updated.clientPhone = client.phoneNumber
        }
        updated.serviceName = serviceName
        updated.price = price ?? 0
        updated.date = date
        updated.endDate = endDate
        updated.notes = notes.isEmpty ? nil : notes

        viewModel.updateAppointment(appointment: updated)
        updateReminders(for: updated)
        dismiss()
    }

    /// Mueve a la nueva fecha los recordatorios que ya estaban activados
    private func updateReminders(for updated: Appointment) {
        guard let id = updated.id, !updated.isCompleted else { return }
        Task {
            let pending = await NotificationManager.shared.recordatoriosPendientes(id: id)
            if pending.avisar24h || pending.avisar30m {
                NotificationManager.shared.programarNotificacion(para: updated, avisar24h: pending.avisar24h, avisar30m: pending.avisar30m)
            }
        }
    }
}
