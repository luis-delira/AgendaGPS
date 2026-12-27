import SwiftUI

/// Mensajes por grupo. WhatsApp no permite que una app envíe sola: aquí se abre cada chat
/// con el mensaje escrito y se lleva la cuenta de a quién ya se le abrió.
struct MessagesView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var clientsViewModel: ClientsViewModel
    @EnvironmentObject private var appointmentsViewModel: AppointmentsViewModel

    @State private var group: MessageGroup
    @State private var text: String
    @State private var excluded: Set<String> = []
    @State private var query = ""
    @State private var opened: Set<String>

    init(group: MessageGroup = .all) {
        _group = State(initialValue: group)
        _text = State(initialValue: group.template)
        _opened = State(initialValue: Self.savedOpened(group))
    }

    private var members: [Client] {
        group.members(clients: clientsViewModel.clients, appointments: appointmentsViewModel.appointments)
            .filter { WhatsApp.canSend(to: $0.phoneNumber) }
    }

    var body: some View {
        let members = members
        let included = members.filter { !excluded.contains($0.id ?? "") }
        let pending = included.filter { !opened.contains($0.id ?? "") }
        let shown = members.matching(nameOrPhone: query)
        let shownIds = Set(shown.map { $0.id ?? "" })
        let allSelected = excluded.isDisjoint(with: shownIds)

        NavigationStack {
            Form {
                Section(footer: Text(group.explanation)) {
                    Picker("Grupo", selection: $group) {
                        ForEach(MessageGroup.allCases) { Text($0.title).tag($0) }
                    }
                    .pickerStyle(.segmented)
                }

                Section(header: Text("Mensaje"), footer: Text("{nombre} se cambia por el nombre de cada clienta.")) {
                    TextField("Escribe el mensaje", text: $text, axis: .vertical)
                        .lineLimit(3...8)
                }

                Section {
                    if let next = pending.first {
                        Button { open(next) } label: {
                            Label("Escribir a \(next.name.firstWord) (\(included.count - pending.count + 1) de \(included.count))", systemImage: "paperplane.fill")
                                .bold()
                        }
                        .disabled(text.trimmedOrNil == nil)
                    } else {
                        Text(members.isEmpty ? "No hay clientas con teléfono en este grupo."
                             : included.isEmpty ? "Selecciona al menos una clienta." : "Ya abriste el chat de todas. 💖")
                            .foregroundColor(Theme.softText)
                    }
                    if !opened.isEmpty {
                        Button("Empezar de nuevo") { setOpened([]) }
                            .foregroundColor(Theme.softText)
                    }
                } footer: {
                    Text("Se abre WhatsApp con el mensaje listo. Pulsa enviar y vuelve aquí para la siguiente.")
                }

                Section(header: Text("Clientas (\(included.count) de \(members.count))")) {
                    TextField("Buscar por nombre o teléfono", text: $query)
                        .autocorrectionDisabled()
                    if shown.isEmpty {
                        Text("Sin resultados").foregroundColor(Theme.softText)
                    } else {
                        Button(allSelected ? "Deseleccionar todas" : "Seleccionar todas") {
                            if allSelected { excluded.formUnion(shownIds) } else { excluded.subtract(shownIds) }
                        }
                        .bold()
                    }
                    ForEach(shown) { client in
                        row(client)
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .navigationTitle("Mensajes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Cerrar") { dismiss() }
                }
            }
            .onChange(of: group) { _, group in
                text = group.template
                excluded = []
                query = ""
                opened = Self.savedOpened(group)
            }
        }
    }

    private func row(_ client: Client) -> some View {
        let id = client.id ?? ""
        let isIncluded = !excluded.contains(id)
        return Button {
            if isIncluded { excluded.insert(id) } else { excluded.remove(id) }
        } label: {
            HStack {
                Image(systemName: isIncluded ? "checkmark.circle.fill" : "circle")
                    .foregroundColor(isIncluded ? Theme.primaryPink : Theme.lightPink)
                Text(client.name)
                    .foregroundColor(isIncluded ? Theme.deepRose : Theme.softText)
                Spacer()
                if opened.contains(id) {
                    Text("Chat abierto")
                        .font(.caption)
                        .foregroundColor(Theme.softText)
                }
            }
        }
        .accessibilityAddTraits(isIncluded ? .isSelected : [])
    }

    private func open(_ client: Client) {
        WhatsApp.send(text.replacingOccurrences(of: "{nombre}", with: client.name.firstWord), to: client.phoneNumber)
        setOpened(opened.union([client.id ?? ""]))
    }

    // Se guarda en el teléfono: si iOS cierra la app mientras estás en WhatsApp, no se repite a nadie.
    // Las cumpleañeras cuentan por mes y los demás grupos por día.
    private static func key(_ group: MessageGroup) -> String {
        let parts = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        let day = group == .birthdays ? "" : "-\(parts.day!)"
        return "mensajes-\(group.rawValue)-\(parts.year!)-\(parts.month!)\(day)"
    }

    private static func savedOpened(_ group: MessageGroup) -> Set<String> {
        Set(UserDefaults.standard.stringArray(forKey: key(group)) ?? [])
    }

    private func setOpened(_ ids: Set<String>) {
        opened = ids
        UserDefaults.standard.set(Array(ids), forKey: Self.key(group))
    }
}

/// Respuesta de la clienta en citas pendientes de hoy en adelante, o "Cancelada".
struct ConfirmationLabel: View {
    var appointment: Appointment

    var body: some View {
        if let (text, icon, color) = content {
            Label(text, systemImage: icon)
                .font(.caption)
                .foregroundColor(color)
        }
    }

    private var content: (String, String, Color)? {
        if appointment.isCancelled { return ("Cancelada", "xmark.circle.fill", .red) }
        guard appointment.needsConfirmation else { return nil }
        if appointment.isConfirmed { return ("Confirmada", "checkmark.circle.fill", .green) }
        if appointment.wantsReschedule { return ("Pide reagendar", "arrow.triangle.2.circlepath", .orange) }
        return ("No confirmada", "clock.badge.questionmark", Theme.softText)
    }
}
