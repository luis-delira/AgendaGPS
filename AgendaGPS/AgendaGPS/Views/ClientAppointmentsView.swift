import SwiftUI

/// Tarjeta "Citas" en la ficha de la clienta: las más recientes y acceso a todas.
struct ClientAppointmentsSection: View {
    @EnvironmentObject private var viewModel: AppointmentsViewModel
    var clientId: String
    var clientName: String

    @State private var selectedAppointment: Appointment?

    private let previewCount = 3

    var body: some View {
        let appointments = viewModel.appointments(forClient: clientId)

        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Image(systemName: "calendar")
                    .foregroundColor(Theme.primaryPink)
                Text("Citas")
                    .font(.headline)
                    .foregroundColor(Theme.deepRose)
                Spacer()
                if !appointments.isEmpty {
                    NavigationLink {
                        ClientAppointmentsView(clientId: clientId, clientName: clientName)
                    } label: {
                        Text("Ver todas (\(appointments.count))")
                            .font(.subheadline.bold())
                            .foregroundColor(Theme.primaryPink)
                    }
                }
            }

            if appointments.isEmpty {
                Text("Esta clienta aún no tiene citas.")
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
            } else {
                ForEach(appointments.prefix(previewCount)) { appointment in
                    if appointment.id != appointments.first?.id {
                        Divider()
                    }
                    Button {
                        selectedAppointment = appointment
                    } label: {
                        ClientAppointmentRow(appointment: appointment)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .girlyCard(cornerRadius: 14)
        .sheet(item: $selectedAppointment) { appointment in
            EditAppointmentView(viewModel: viewModel, appointment: appointment)
        }
    }
}

/// Todas las citas de una clienta, separadas en próximas y anteriores.
struct ClientAppointmentsView: View {
    @EnvironmentObject private var viewModel: AppointmentsViewModel
    var clientId: String
    var clientName: String

    @State private var selectedAppointment: Appointment?

    var body: some View {
        let appointments = viewModel.appointments(forClient: clientId)
        let today = Calendar.current.startOfDay(for: Date())
        // Una cita finalizada o cancelada ya no es "próxima", aunque su fecha no haya pasado
        let isUpcoming: (Appointment) -> Bool = { $0.date >= today && !$0.isCompleted && !$0.isCancelled }

        List {
            section("Próximas", Array(appointments.filter(isUpcoming).reversed()))
            section("Anteriores", appointments.filter { !isUpcoming($0) })
        }
        .scrollContentBackground(.hidden)
        .background(GirlyBackground())
        .overlay {
            if appointments.isEmpty {
                ContentUnavailableView("Sin citas", systemImage: "calendar.badge.minus",
                                       description: Text("Esta clienta aún no tiene citas."))
            }
        }
        .navigationTitle("Citas de \(clientName)")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $selectedAppointment) { appointment in
            EditAppointmentView(viewModel: viewModel, appointment: appointment)
        }
    }

    @ViewBuilder
    private func section(_ title: String, _ items: [Appointment]) -> some View {
        if !items.isEmpty {
            Section("\(title) (\(items.count))") {
                ForEach(items) { appointment in
                    Button {
                        selectedAppointment = appointment
                    } label: {
                        ClientAppointmentRow(appointment: appointment)
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

/// Fila con la fecha, el servicio, el estado y los tratamientos de una cita.
struct ClientAppointmentRow: View {
    var appointment: Appointment

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .firstTextBaseline) {
                Text(appointment.serviceName)
                    .font(.subheadline.bold())
                    .foregroundColor(Theme.deepRose)
                Spacer()
                Text("$\(appointment.price, specifier: "%.2f")")
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
            }

            HStack(alignment: .firstTextBaseline) {
                Text(appointment.date.formatted(.dateTime.day().month(.abbreviated).year().hour().minute()
                    .locale(Locale(identifier: "es_MX"))))
                Spacer()
                if appointment.isCompleted {
                    Label("Finalizada", systemImage: "checkmark.seal.fill")
                        .foregroundColor(Theme.deepRose)
                } else if appointment.isCancelled {
                    Label("Cancelada", systemImage: "xmark.circle")
                }
            }
            .font(.caption)
            .foregroundColor(Theme.softText)

            ForEach(appointment.treatments?.entries ?? [], id: \.title) { entry in
                Text("\(Text(entry.title).bold()): \(entry.detail)")
                    .font(.caption)
                    .foregroundColor(Theme.softText)
            }

            if let formula = appointment.colorFormula?.summary {
                Text("\(Text("Fórmula").bold()): \(formula)")
                    .font(.caption)
                    .foregroundColor(Theme.softText)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
    }
}
