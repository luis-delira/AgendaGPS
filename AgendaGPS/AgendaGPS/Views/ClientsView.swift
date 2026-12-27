import SwiftUI

struct ClientsView: View {
    @EnvironmentObject var viewModel: ClientsViewModel
    @State private var showingAddClient = false
    @State private var loyaltyClient: Client? // Clienta cuya tarjeta de fidelidad se muestra
    @State private var searchText = ""
    @State private var showingMessages = false

    private var filteredClients: [Client] {
        viewModel.clients.matching(nameOrPhone: searchText)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                GirlyBackground()

                Group {
                    if viewModel.isLoading && viewModel.clients.isEmpty {
                        ProgressView("Cargando clientas...")
                            .tint(Theme.primaryPink)
                    } else if viewModel.clients.isEmpty {
                        ContentUnavailableView(
                            "Sin Clientas",
                            systemImage: "person.crop.circle.badge.plus",
                            description: Text("Aún no has agregado ninguna clienta.")
                        )
                        .foregroundColor(Theme.softText)
                    } else if filteredClients.isEmpty {
                        ContentUnavailableView(
                            "Sin resultados",
                            systemImage: "magnifyingglass",
                            description: Text("Ninguna clienta coincide con “\(searchText)”.")
                        )
                        .foregroundColor(Theme.softText)
                    } else {
                        List {
                            ForEach(filteredClients) { client in
                                ZStack {
                                    // NavigationLink invisible para quitar la flecha por defecto
                                    NavigationLink(destination: ClientDetailsView(viewModel: viewModel, client: client)) {
                                        EmptyView()
                                    }
                                    .opacity(0)

                                    HStack(spacing: 15) {
                                        ClientImageView(filename: client.photoFilename, size: 55)
                                            .overlay(Circle().stroke(Theme.goldGradient, lineWidth: 2))

                                        VStack(alignment: .leading, spacing: 4) {
                                            Text(client.name)
                                                .font(.headline)
                                                .foregroundColor(Theme.deepRose)

                                            HStack {
                                                Text(client.phoneNumber)
                                                    .font(.subheadline)
                                                    .foregroundColor(Theme.softText)

                                                if let birthday = client.birthday {
                                                    Text("•")
                                                        .foregroundColor(Theme.softText)

                                                    if client.isBirthdayToday {
                                                        Text(["🎂 ¡Hoy!", client.ageText].compactMap { $0 }.joined(separator: " · "))
                                                            .font(.caption)
                                                            .bold()
                                                            .foregroundColor(Theme.primaryPink)
                                                    } else {
                                                        Text(["🎁 \(birthday.formatted(.dateTime.day().month().year()))", client.ageText].compactMap { $0 }.joined(separator: " · "))
                                                            .font(.caption)
                                                            .foregroundColor(Theme.softText)
                                                    }
                                                }
                                            }
                                        }

                                        Spacer()

                                        // Badge de la tarjeta de fidelidad: muestra los sellos
                                        // y abre la vista de fidelidad al tocarlo
                                        Button(action: { loyaltyClient = client }) {
                                            HStack(spacing: 4) {
                                                Image(systemName: "seal.fill")
                                                Text("\(client.stampCount)/\(Client.maxLoyaltyStamps)")
                                            }
                                            .font(.caption)
                                            .bold()
                                            .foregroundColor(Theme.gold)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(
                                                Capsule().fill(Theme.blush)
                                            )
                                            .overlay(
                                                Capsule().stroke(Theme.goldGradient, lineWidth: 1)
                                            )
                                        }
                                        .buttonStyle(.borderless)

                                        Image(systemName: "chevron.right")
                                            .font(.caption)
                                            .foregroundColor(Theme.lightPink)
                                    }
                                    .padding()
                                    .girlyCard()
                                }
                                .listRowBackground(Color.clear)
                                .listRowSeparator(.hidden)
                                .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                            }
                            .onDelete { offsets in
                                let shown = filteredClients
                                viewModel.deleteClients(offsets.map { shown[$0] })
                            }
                        }
                        .listStyle(.plain)
                        .scrollContentBackground(.hidden)
                    }
                }
            }
            .navigationTitle("Clientas")
            .searchable(text: $searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: "Buscar por nombre o teléfono")
            .autocorrectionDisabled()
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button(action: { showingMessages = true }) {
                        Image(systemName: "envelope.fill")
                            .foregroundColor(Theme.primaryPink)
                    }
                    .accessibilityLabel("Mensajes por grupo")
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(action: { showingAddClient = true }) {
                        Image(systemName: "plus.circle.fill")
                            .foregroundColor(Theme.primaryPink)
                    }
                }
            }
            .sheet(isPresented: $showingMessages) { MessagesView() }
            .sheet(isPresented: $showingAddClient) {
                AddClientView(viewModel: viewModel)
            }
            .sheet(item: $loyaltyClient) { client in
                LoyaltyCardView(viewModel: viewModel, client: client)
            }
        }
    }
}

#Preview {
    ClientsView()
        .environmentObject(ClientsViewModel(userId: "preview"))
}
