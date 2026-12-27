import SwiftUI

struct ClientDetailsView: View {
    @ObservedObject var viewModel: ClientsViewModel
    var client: Client

    @State private var showingEditSheet = false

    // Obtenemos la versión más reciente de la clienta desde el ViewModel
    // para que la vista se actualice automáticamente si la editas
    var currentClient: Client {
        viewModel.clients.first(where: { $0.id == client.id }) ?? client
    }

    var body: some View {
        ZStack {
            GirlyBackground()

            ScrollView {
                VStack(spacing: 24) {

                    // --- FOTO DE PERFIL con aro dorado ---
                    ClientImageView(filename: currentClient.photoFilename, size: 130)
                        .overlay(Circle().stroke(Theme.goldGradient, lineWidth: 3))
                        .shadow(color: Theme.primaryPink.opacity(0.3), radius: 10, x: 0, y: 5)

                    // --- NOMBRE ---
                    Text(currentClient.name)
                        .font(.largeTitle)
                        .bold()
                        .foregroundColor(Theme.deepRose)

                    VStack(alignment: .leading, spacing: 16) {

                        // --- TELÉFONO ---
                        InfoRow(icon: "phone.fill", text: currentClient.phoneNumber)

                        // --- CORREO ---
                        if let email = currentClient.email, !email.isEmpty {
                            InfoRow(icon: "envelope.fill", text: email)
                        }

                        // --- TARJETA DE FIDELIDAD ---
                        HStack {
                            Image(systemName: "seal.fill")
                                .foregroundColor(Theme.gold)
                                .frame(width: 24)
                            Text("Sellos de fidelidad")
                                .font(.body)
                                .foregroundColor(Theme.deepRose)
                            Spacer()

                            // Mini indicadores de los 6 sellos
                            HStack(spacing: 4) {
                                ForEach(1...Client.maxLoyaltyStamps, id: \.self) { index in
                                    Image(systemName: index <= currentClient.stampCount ? "heart.fill" : "heart")
                                        .font(.caption)
                                        .foregroundColor(index <= currentClient.stampCount ? Theme.primaryPink : Theme.lightPink)
                                }
                            }

                            Text("\(currentClient.stampCount)/\(Client.maxLoyaltyStamps)")
                                .font(.subheadline)
                                .bold()
                                .foregroundColor(Theme.gold)
                        }
                        .padding()
                        .girlyCard(cornerRadius: 14)

                        // --- CUMPLEAÑOS ---
                        if let birthday = currentClient.birthday {
                            HStack {
                                Image(systemName: "gift.fill")
                                    .foregroundColor(Theme.primaryPink)
                                    .frame(width: 24)
                                Text(birthday, format: .dateTime.day().month().year())
                                    .font(.body)
                                    .foregroundColor(Theme.deepRose)
                                if let age = currentClient.ageText {
                                    Text("· \(age)")
                                        .foregroundColor(Theme.softText)
                                }
                                Spacer()
                                if currentClient.isBirthdayToday {
                                    Text("🎂 ¡Hoy!")
                                        .font(.caption)
                                        .bold()
                                        .foregroundColor(Theme.primaryPink)
                                }
                            }
                            .padding()
                            .girlyCard(cornerRadius: 14)
                        }

                        // --- NOTAS ---
                        if let notes = currentClient.notes, !notes.isEmpty {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Notas adicionales")
                                    .font(.headline)
                                    .foregroundColor(Theme.gold)
                                Text(notes)
                                    .font(.body)
                                    .foregroundColor(Theme.softText)
                            }
                            .padding()
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .girlyCard(cornerRadius: 14)
                        }

                        // --- CITAS DE LA CLIENTA ---
                        if let clientId = currentClient.id {
                            ClientAppointmentsSection(clientId: clientId, clientName: currentClient.name)
                        }

                        // --- HISTORIAL Y DIAGNÓSTICO CAPILAR ---
                        HairDiagnosisSection(viewModel: viewModel, client: currentClient)

                        // --- HISTORIAL DE TRABAJOS (fotos guardadas en el teléfono) ---
                        if let clientId = currentClient.id {
                            ClientPhotoHistorySection(clientId: clientId)
                                .id(clientId)
                        }
                    }
                    .padding(.horizontal)

                    Spacer()
                }
                .padding(.top, 20)
            }
        }
        .navigationTitle("Detalles")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                // ESTE ES EL BOTÓN QUE AHORA ABRE LA EDICIÓN
                Button("Editar") {
                    showingEditSheet = true
                }
                .foregroundColor(Theme.primaryPink)
            }
        }
        .sheet(isPresented: $showingEditSheet) {
            EditClientView(viewModel: viewModel, client: currentClient)
        }
    }
}

// Fila de información con ícono rosa y tarjeta blanca
struct InfoRow: View {
    var icon: String
    var text: String

    var body: some View {
        HStack {
            Image(systemName: icon)
                .foregroundColor(Theme.primaryPink)
                .frame(width: 24)
            Text(text)
                .font(.body)
                .foregroundColor(Theme.deepRose)
            Spacer()
        }
        .padding()
        .girlyCard(cornerRadius: 14)
    }
}
