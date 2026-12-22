import SwiftUI

struct EditAppointmentView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: AppointmentsViewModel
    @EnvironmentObject var clientsViewModel: ClientsViewModel
    @EnvironmentObject var surveysViewModel: SurveysViewModel
    
    var appointment: Appointment
    
    @State private var selectedClientId: String
    @State private var serviceName: String
    @State private var price: Double?
    @State private var date: Date
    @State private var notes: String
    
    // MODIFICADO: Dos variables para controlar los recordatorios
    @State private var avisar24h: Bool
    @State private var avisar30m: Bool
    
    @State private var confirmingFinish = false
    @State private var isSendingSurvey = false
    @State private var surveyError: String?
    
    // Versión en vivo de la cita, para reflejar al instante si ya se finalizó
    private var currentAppointment: Appointment {
        viewModel.appointments.first { $0.id == appointment.id } ?? appointment
    }
    
    init(viewModel: AppointmentsViewModel, appointment: Appointment) {
        self.viewModel = viewModel
        self.appointment = appointment
        
        _selectedClientId = State(initialValue: appointment.clientId)
        _serviceName = State(initialValue: appointment.serviceName)
        _price = State(initialValue: appointment.price)
        _date = State(initialValue: appointment.date)
        _notes = State(initialValue: appointment.notes ?? "")
        // Se ajustan en .task según los recordatorios que realmente están programados
        _avisar24h = State(initialValue: false)
        _avisar30m = State(initialValue: false)
    }
    
    var body: some View {
        NavigationStack {
            Form {
                // --- BOTÓN DE WHATSAPP ---
                Section {
                    Button(action: {
                        viewModel.enviarWhatsApp(appointment: appointment)
                    }) {
                        HStack {
                            Spacer()
                            Image(systemName: "message.fill")
                            Text("Recordar por WhatsApp")
                                .bold()
                            Spacer()
                        }
                        .foregroundColor(.white)
                    }
                    .listRowBackground(Color.green)
                    .disabled(!WhatsApp.canSend(to: appointment.clientPhone))
                }
                
                finishSection
                
                // --- MODIFICADO: CONFIGURACIÓN DE DOS NOTIFICACIONES ---
                Section(header: Text("Notificaciones de la App")) {
                    Toggle("Avisarme 24 horas antes", isOn: $avisar24h)
                        .tint(Theme.primaryPink)
                    Toggle("Avisarme 30 min antes", isOn: $avisar30m)
                        .tint(Theme.primaryPink)
                }
                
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
                    
                    DatePicker("Fecha y hora", selection: $date)
                }
                
                Section(header: Text("Notas")) {
                    TextEditor(text: $notes)
                        .frame(height: 80)
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .navigationTitle("Detalles Cita")
            .task {
                // Mostramos el estado real de los recordatorios de esta cita
                guard let id = appointment.id else { return }
                let pendientes = await NotificationManager.shared.recordatoriosPendientes(id: id)
                avisar24h = pendientes.avisar24h
                avisar30m = pendientes.avisar30m
            }
            .navigationBarTitleDisplayMode(.inline)
            .alert("No se pudo enviar la encuesta", isPresented: Binding(
                get: { surveyError != nil },
                set: { if !$0 { surveyError = nil } }
            )) {
                Button("Entendido", role: .cancel) {}
            } message: {
                Text(surveyError ?? "")
            }
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        guard let client = clientsViewModel.clients.first(where: { $0.id == selectedClientId }) else { return }
                        
                        var updatedAppointment = appointment
                        updatedAppointment.clientId = client.id ?? ""
                        updatedAppointment.clientName = client.name
                        updatedAppointment.clientPhone = client.phoneNumber
                        updatedAppointment.serviceName = serviceName
                        updatedAppointment.price = price ?? 0.0
                        updatedAppointment.date = date
                        // Si la cita tiene hora de fin (Android), conservamos su duración
                        if let end = appointment.endDate {
                            updatedAppointment.endDate = date.addingTimeInterval(end.timeIntervalSince(appointment.date))
                        }
                        updatedAppointment.notes = notes.isEmpty ? nil : notes
                        
                        viewModel.updateAppointment(appointment: updatedAppointment)
                        
                        // MODIFICADO: Actualizamos las notificaciones con las nuevas preferencias
                        if avisar24h || avisar30m {
                            NotificationManager.shared.programarNotificacion(para: updatedAppointment, avisar24h: avisar24h, avisar30m: avisar30m)
                        } else if let id = updatedAppointment.id {
                            NotificationManager.shared.cancelarNotificacion(id: id)
                        }
                        
                        dismiss()
                    }
                    .disabled(selectedClientId.isEmpty || serviceName.isEmpty || price == nil)
                }
            }
        }
    }
    
    // --- FINALIZAR SERVICIO Y ENCUESTA ---
    @ViewBuilder
    private var finishSection: some View {
        let canSend = WhatsApp.canSend(to: currentAppointment.clientPhone)
        let survey = surveysViewModel.survey(id: currentAppointment.surveyId)
        
        Section {
            if currentAppointment.isCompleted {
                Label("Servicio finalizado", systemImage: "checkmark.seal.fill")
                    .foregroundColor(Theme.deepRose)
                
                if let answers = survey?.answers {
                    HStack {
                        Text("Calificación de la clienta")
                        Spacer()
                        Label("\(answers.general) de 5", systemImage: "star.fill")
                            .foregroundColor(Theme.deepRose)
                    }
                    if let comentario = answers.comentario, !comentario.isEmpty {
                        Text("“\(comentario)”")
                            .font(.subheadline)
                            .foregroundColor(Theme.softText)
                    }
                } else {
                    Button(action: sendSurvey) {
                        HStack {
                            Label(currentAppointment.surveyId == nil ? "Enviar encuesta por WhatsApp" : "Reenviar encuesta",
                                  systemImage: "paperplane.fill")
                            Spacer()
                            if isSendingSurvey { ProgressView() }
                        }
                    }
                    .disabled(!canSend || isSendingSurvey)
                }
                
                Button("Volver a marcar como pendiente") {
                    guard let id = appointment.id else { return }
                    viewModel.setCompleted(false, appointmentId: id)
                }
                .font(.subheadline)
                .foregroundColor(Theme.softText)
            } else {
                Button {
                    confirmingFinish = true
                } label: {
                    Label("Finalizar servicio", systemImage: "checkmark.seal")
                        .bold()
                }
                .confirmationDialog("¿Finalizar este servicio?", isPresented: $confirmingFinish, titleVisibility: .visible) {
                    if canSend {
                        Button("Finalizar y enviar encuesta") {
                            finishService()
                            sendSurvey()
                        }
                    }
                    Button("Solo finalizar") { finishService() }
                    Button("Cancelar", role: .cancel) {}
                }
            }
        } header: {
            Text("Servicio")
        } footer: {
            if !canSend {
                Text("Agrega el teléfono de la clienta para poder enviarle la encuesta.")
            }
        }
    }
    
    private func finishService() {
        guard let id = appointment.id else { return }
        viewModel.setCompleted(true, appointmentId: id)
        // Sus recordatorios se cancelan: que "Guardar" no los vuelva a programar
        avisar24h = false
        avisar30m = false
    }
    
    private func sendSurvey() {
        let target = currentAppointment
        isSendingSurvey = true
        surveysViewModel.prepareSurvey(for: target) { result in
            isSendingSurvey = false
            switch result {
            case .success(let token):
                WhatsApp.send(WhatsApp.surveyMessage(for: target, link: SurveysViewModel.link(token: token)),
                              to: target.clientPhone)
            case .failure(let error):
                surveyError = error.message
            }
        }
    }
}
