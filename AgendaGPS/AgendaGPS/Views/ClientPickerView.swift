import SwiftUI

/// Lista de clientas con buscador, para elegir una al crear una cita.
struct ClientPickerView: View {
    @Environment(\.dismiss) private var dismiss
    var clients: [Client]
    @Binding var selectedId: String

    @State private var query = ""

    var body: some View {
        let shown = clients.matching(nameOrPhone: query)

        List(shown) { client in
            Button {
                selectedId = client.id ?? ""
                dismiss()
            } label: {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(client.name).foregroundColor(Theme.deepRose)
                        Text(client.phoneNumber).font(.caption).foregroundColor(Theme.softText)
                    }
                    Spacer()
                    if client.id == selectedId {
                        Image(systemName: "checkmark").foregroundColor(Theme.primaryPink)
                    }
                }
            }
        }
        .overlay {
            if shown.isEmpty {
                ContentUnavailableView("Sin resultados", systemImage: "magnifyingglass")
            }
        }
        .scrollContentBackground(.hidden)
        .background(GirlyBackground())
        .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: "Nombre o teléfono")
        .autocorrectionDisabled()
        .navigationTitle("Clienta")
        .navigationBarTitleDisplayMode(.inline)
    }
}
