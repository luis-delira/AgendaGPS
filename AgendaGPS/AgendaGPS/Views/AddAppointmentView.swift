import SwiftUI

struct AddAppointmentView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: AppointmentsViewModel
    @EnvironmentObject var clientsViewModel: ClientsViewModel
    
    @State private var selectedClientId = ""
    @State private var serviceName = ""
    @State private var price: Double? = nil
    @State private var date = Date()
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
                        Picker("Seleccionar clienta", selection: $selectedClientId) {
                            Text("Selecciona...").tag("")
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
                    
                    DatePicker("Fecha y hora", selection: $date)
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
            .navigationTitle("Nueva cita")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        guard let client = clientsViewModel.clients.first(where: { $0.id == selectedClientId }) else { return }
                        
                        let newAppointment = Appointment(
                            clientId: client.id ?? "",
                            clientName: client.name,
                            clientPhone: client.phoneNumber,
                            serviceName: serviceName,
                            price: price ?? 0.0,
                            date: date,
                            notes: notes.isEmpty ? nil : notes
                        )
                        
                        // Guarda la cita y programa sus alertas con el ID real del documento
                        viewModel.addAppointment(appointment: newAppointment, avisar24h: avisar24h, avisar30m: avisar30m)

                        dismiss()
                    }
                    .disabled(selectedClientId.isEmpty || serviceName.isEmpty || price == nil)
                }
            }
        }
    }
}
