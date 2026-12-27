import SwiftUI

struct AddAppointmentView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: AppointmentsViewModel
    @EnvironmentObject var clientsViewModel: ClientsViewModel
    
    @State private var selectedClientId = ""
    @State private var serviceName = ""
    @State private var price: Double? = nil
    @State private var date = Date()
    @State private var endDate = Date().addingTimeInterval(Appointment.defaultDuration)
    @State private var conflict: Appointment? // Cita con la que se empalma
    @State private var notes = ""
    
    // NUEVO: Dos Toggles para controlar las notificaciones
    @State private var avisar24h = true
    @State private var avisar30m = true
    
    var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Clienta")) {
                    if clientsViewModel.clients.isEmpty {
                        Text("Por favor, agrega clientas primero.")
                            .foregroundColor(.red)
                    } else {
                        NavigationLink {
                            ClientPickerView(clients: clientsViewModel.clients, selectedId: $selectedClientId)
                        } label: {
                            LabeledContent("Seleccionar clienta",
                                           value: clientsViewModel.clients.first { $0.id == selectedClientId }?.name ?? "Selecciona...")
                        }
                    }
                }
                
                Section(header: Text("Detalles del servicio")) {
                    TextField("Servicio (p. ej. corte, tinte)", text: $serviceName)
                    
                    TextField("Precio", value: $price, format: .currency(code: "MXN"))
                        .keyboardType(.decimalPad)
                    
                    AppointmentScheduleFields(start: $date, end: $endDate)
                }
                
                // NUEVO: Sección de Notificaciones
                Section(header: Text("Recordatorios para ti")) {
                    Toggle("Avisarme 24 horas antes", isOn: $avisar24h)
                        .tint(Theme.primaryPink)
                    Toggle("Avisarme 30 min antes", isOn: $avisar30m)
                        .tint(Theme.primaryPink)
                }

                Section(header: Text("Notas")) {
                    TextEditor(text: $notes)
                        .frame(height: 80)
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .overlapAlert($conflict, onSave: save)
            .navigationTitle("Nueva cita")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        conflict = viewModel.appointments.overlapping(start: date, end: endDate, excluding: nil)
                        if conflict == nil { save() }
                    }
                    .disabled(selectedClientId.isEmpty || serviceName.isEmpty || price == nil || endDate <= date)
                }
            }
        }
    }
    
    private func save() {
        guard let client = clientsViewModel.clients.first(where: { $0.id == selectedClientId }) else { return }
        
        let newAppointment = Appointment(
            clientId: client.id ?? "",
            clientName: client.name,
            clientPhone: client.phoneNumber,
            serviceName: serviceName,
            price: price ?? 0.0,
            date: date,
            endDate: endDate,
            notes: notes.isEmpty ? nil : notes
        )
        
        // Guarda la cita y programa sus alertas con el ID real del documento
        viewModel.addAppointment(appointment: newAppointment, avisar24h: avisar24h, avisar30m: avisar30m)

        dismiss()
    }
}
