import SwiftUI

struct EditAppointmentView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: AppointmentsViewModel
    @EnvironmentObject var surveysViewModel: SurveysViewModel
    
    var appointment: Appointment
    
    // MODIFICADO: Dos variables para controlar los recordatorios
    @State private var avisar24h: Bool
    @State private var avisar30m: Bool
    
    // Tratamientos utilizados (solo en citas finalizadas)
    @State private var dye: String
    @State private var bleach: String
    @State private var straightening: String
    @State private var formula: ColorFormula
    
    @State private var editingData = false
    @State private var confirmingFinish = false
    @State private var confirmingCancel = false
    @State private var isSendingSurvey = false
    @State private var surveyError: String?
    @State private var isSendingConfirmation = false
    
    // Versión en vivo de la cita, para reflejar al instante si ya se finalizó
    private var currentAppointment: Appointment {
        viewModel.appointments.first { $0.id == appointment.id } ?? appointment
    }
    
    init(viewModel: AppointmentsViewModel, appointment: Appointment) {
        self.viewModel = viewModel
        self.appointment = appointment
        
        _dye = State(initialValue: appointment.treatments?.dye ?? "")
        _bleach = State(initialValue: appointment.treatments?.bleach ?? "")
        _straightening = State(initialValue: appointment.treatments?.straightening ?? "")
        _formula = State(initialValue: appointment.colorFormula ?? ColorFormula())
        // Se ajustan en .task según los recordatorios que realmente están programados
        _avisar24h = State(initialValue: false)
        _avisar30m = State(initialValue: false)
    }
    
    var body: some View {
        NavigationStack {
            Form {
                // --- CONFIRMACIÓN POR WHATSAPP ---
                if currentAppointment.needsConfirmation {
                    Section {
                        Button(action: sendConfirmation) {
                            HStack {
                                Spacer()
                                if isSendingConfirmation {
                                    ProgressView().tint(.white)
                                } else {
                                    Image(systemName: "message.fill")
                                }
                                Text("Pedir confirmación por WhatsApp")
                                    .bold()
                                Spacer()
                            }
                            .foregroundColor(.white)
                        }
                        .listRowBackground(Color.green)
                        .disabled(!WhatsApp.canSend(to: currentAppointment.clientPhone) || isSendingConfirmation || currentAppointment.date <= Date())
                        
                        LabeledContent("Asistencia") { ConfirmationLabel(appointment: currentAppointment) }
                    }
                }
                
                finishSection
                
                // --- MODIFICADO: CONFIGURACIÓN DE DOS NOTIFICACIONES ---
                // Una cita finalizada ya no necesita recordatorios
                if !currentAppointment.isCompleted && !currentAppointment.isCancelled {
                    Section(header: Text("Notificaciones de la App")) {
                        Toggle("Avisarme 24 horas antes", isOn: $avisar24h)
                            .tint(Theme.primaryPink)
                        Toggle("Avisarme 30 min antes", isOn: $avisar30m)
                            .tint(Theme.primaryPink)
                    }
                }
                
                Section {
                    Button {
                        editingData = true
                    } label: {
                        Label("Editar datos de la cita", systemImage: "pencil")
                    }
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
                } footer: {
                    Text("Clienta, servicio, precio, fecha y notas.")
                }
                
                if currentAppointment.isCompleted {
                    treatmentsSection
                    colorFormulaSection
                    surveySection
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .sheet(isPresented: $editingData) {
                EditAppointmentDataView(viewModel: viewModel, appointment: currentAppointment)
            }
            // Los datos de la cita se eligen al crearla; aquí solo se identifican
            .navigationTitle(currentAppointment.clientName)
            .task {
                // Mostramos el estado real de los recordatorios de esta cita
                guard let id = appointment.id else { return }
                let pendientes = await NotificationManager.shared.recordatoriosPendientes(id: id)
                avisar24h = pendientes.avisar24h
                avisar30m = pendientes.avisar30m
            }
            .navigationBarTitleDisplayMode(.inline)
            .alert("¿Cancelar esta cita?", isPresented: $confirmingCancel) {
                Button("Cancelar cita", role: .destructive) {
                    guard let id = appointment.id else { return }
                    viewModel.setCancelled(true, appointmentId: id)
                    avisar24h = false
                    avisar30m = false
                }
                Button("Volver", role: .cancel) {}
            } message: {
                Text("Quedará como cancelada y se quitarán sus recordatorios. La clienta no recibe ningún aviso.")
            }
            .alert("No se pudo preparar el enlace", isPresented: Binding(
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
                
                ToolbarItem(placement: .principal) {
                    VStack(spacing: 0) {
                        Text(currentAppointment.clientName)
                            .font(.headline)
                            .foregroundColor(Theme.deepRose)
                        Text("\(currentAppointment.serviceName) · \(appointmentDate)")
                            .font(.caption)
                            .foregroundColor(Theme.softText)
                    }
                    .lineLimit(1)
                    .accessibilityElement(children: .combine)
                }
                
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        // Partimos de la versión en vivo para no pisar cambios hechos desde Android
                        var updatedAppointment = currentAppointment
                        updatedAppointment.treatments = AppointmentTreatments(dye: dye, bleach: bleach, straightening: straightening)
                        updatedAppointment.colorFormula = formula.cleaned
                        
                        viewModel.updateAppointment(appointment: updatedAppointment)
                        
                        // MODIFICADO: Actualizamos las notificaciones con las nuevas preferencias
                        if !currentAppointment.isCompleted && !currentAppointment.isCancelled && (avisar24h || avisar30m) {
                            NotificationManager.shared.programarNotificacion(para: updatedAppointment, avisar24h: avisar24h, avisar30m: avisar30m)
                        } else if let id = updatedAppointment.id {
                            NotificationManager.shared.cancelarNotificacion(id: id)
                        }
                        
                        dismiss()
                    }
                }
            }
        }
    }
    
    // --- TRATAMIENTOS UTILIZADOS ---
    private var treatmentsSection: some View {
        Section {
            detailField("Tinte", prompt: "Qué se aplicó", text: $dye)
            detailField("Decoloración", prompt: "Qué se aplicó", text: $bleach)
            detailField("Alisado", prompt: "Qué se aplicó", text: $straightening)
        } header: {
            Text("Tratamientos utilizados")
        } footer: {
            Text("Escribe lo que se aplicó y toca Guardar. Deja vacío lo que no se haya hecho.")
        }
    }
    
    // --- FÓRMULAS DE COLORIMETRÍA ---
    private var colorFormulaSection: some View {
        Section {
            detailField("Marca utilizada", prompt: "Marca del tinte", text: $formula.brand.orEmpty)
            detailField("Tonos y numeraciones", prompt: "P. ej. 7.1 + 8.0", text: $formula.shades.orEmpty)
            detailField("Gramos utilizados", prompt: "P. ej. 30 g + 15 g", text: $formula.grams.orEmpty)
            detailField("Peróxido y volumen", prompt: "P. ej. 60 ml de 20 vol", text: $formula.peroxide.orEmpty)
            detailField("Tiempo de pose", prompt: "P. ej. 35 min", text: $formula.processingTime.orEmpty)
            detailField("Resultado obtenido", prompt: "Cómo quedó el color", text: $formula.result.orEmpty)
        } header: {
            Text("Fórmulas de colorimetría")
        } footer: {
            Text("Toca Guardar para conservar la fórmula en esta cita.")
        }
    }
    
    private var appointmentDate: String {
        currentAppointment.date.formatted(.dateTime.day().month(.abbreviated).hour().minute()
            .locale(Locale(identifier: "es_MX")))
    }
    
    private func detailField(_ title: String, prompt: String, text: Binding<String>) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.subheadline.bold())
                .foregroundColor(Theme.deepRose)
            TextField(prompt, text: text, axis: .vertical)
                .lineLimit(1...6)
                .accessibilityLabel(title)
        }
    }
    
    // --- FINALIZAR SERVICIO ---
    private var finishSection: some View {
        let canSend = WhatsApp.canSend(to: currentAppointment.clientPhone)
        let stamps = viewModel.loyaltyStamps(forClient: currentAppointment.clientId)
        let isCardFull = (stamps ?? 0) >= Client.maxLoyaltyStamps
        
        return Section {
            if currentAppointment.isCompleted {
                Label("Servicio finalizado", systemImage: "checkmark.seal.fill")
                    .foregroundColor(Theme.deepRose)
                
                if let stamps {
                    LabeledContent("Tarjeta de fidelidad",
                                   value: isCardFull ? "Completa 🎁" : "\(stamps) de \(Client.maxLoyaltyStamps) sellos")
                }
                
                Button("Volver a marcar como pendiente") {
                    guard let id = appointment.id else { return }
                    viewModel.setCompleted(false, appointmentId: id)
                }
                .font(.subheadline)
                .foregroundColor(Theme.softText)
            } else if currentAppointment.isCancelled {
                ConfirmationLabel(appointment: currentAppointment)
                
                Button("Volver a marcar como pendiente") {
                    guard let id = appointment.id else { return }
                    viewModel.setCancelled(false, appointmentId: id)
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
                    Button("Cancelar cita", role: .destructive) { confirmingCancel = true }
                    Button("Volver", role: .cancel) {}
                } message: {
                    Text(isCardFull
                         ? "Su tarjeta de fidelidad ya está completa. Canjea el premio antes de finalizar para que esta cita sume un sello."
                         : "Se sumará un sello a su tarjeta de fidelidad.")
                }
            }
        } header: {
            Text("Servicio")
        }
    }
    
    // --- ENCUESTA ---
    private var surveySection: some View {
        let canSend = WhatsApp.canSend(to: currentAppointment.clientPhone)
        let survey = surveysViewModel.survey(id: currentAppointment.surveyId)
        
        return Section {
            if let answers = survey?.answers {
                LabeledContent("Atención") {
                    Text("\(SurveyAnswers.face(answers.atencion)) \(answers.atencion) de 5")
                }
                if let result = answers.servicio {
                    LabeledContent("Resultado", value: result.title)
                }
                if let comfort = answers.cita {
                    LabeledContent("Durante la cita", value: comfort.title)
                }
                surveyComment("Lo que más le gustó", answers.gusto)
                surveyComment("Le gustaría que mejorara", answers.mejorar)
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
        } header: {
            Text("Encuesta")
        } footer: {
            if !canSend && survey?.answers == nil {
                Text("Agrega el teléfono de la clienta para poder enviarle la encuesta.")
            }
        }
    }
    
    @ViewBuilder
    private func surveyComment(_ title: String, _ text: String?) -> some View {
        if let text, !text.isEmpty {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                Text(text)
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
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
    
    private func sendConfirmation() {
        let target = currentAppointment
        isSendingConfirmation = true
        viewModel.prepareConfirmation(for: target) { result in
            isSendingConfirmation = false
            switch result {
            case .success(let link):
                WhatsApp.send(WhatsApp.confirmationMessage(for: target, link: link), to: target.clientPhone)
            case .failure(let error):
                surveyError = error.message
            }
        }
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

extension Binding where Value == String? {
    /// Permite editar un texto opcional en un campo de texto
    var orEmpty: Binding<String> {
        Binding<String>(get: { wrappedValue ?? "" }, set: { wrappedValue = $0 })
    }
}
