import SwiftUI

struct LoyaltyCardView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: ClientsViewModel
    var client: Client

    // Obtenemos la versión más reciente de la clienta desde el ViewModel
    // para que los sellos se actualicen en vivo al agregar/quitar
    var currentClient: Client {
        viewModel.clients.first(where: { $0.id == client.id }) ?? client
    }

    var stamps: Int {
        currentClient.stampCount
    }

    var isCardComplete: Bool {
        stamps >= Client.maxLoyaltyStamps
    }

    var canSendWhatsApp: Bool {
        WhatsApp.canSend(to: currentClient.phoneNumber)
    }

    @State private var confirmingSend = false
    @State private var imageError = false

    /// Copia la imagen de la tarjeta y abre el chat de la clienta con el mensaje.
    /// El enlace de WhatsApp solo admite texto, por eso la imagen se pega a mano.
    private func sendCard() {
        guard let image = LoyaltyCardImage.pngData(name: currentClient.name, stamps: stamps) else {
            imageError = true
            return
        }
        WhatsApp.copyImage(image)
        WhatsApp.send(WhatsApp.loyaltyCardMessage(for: currentClient), to: currentClient.phoneNumber)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                GirlyBackground()

                ScrollView {
                    VStack(spacing: 24) {

                        // --- CLIENTA ---
                        ClientImageView(filename: currentClient.photoFilename, size: 90)
                            .overlay(Circle().stroke(Theme.goldGradient, lineWidth: 3))
                            .shadow(color: Theme.primaryPink.opacity(0.3), radius: 8, x: 0, y: 4)

                        Text(currentClient.name)
                            .font(.title2)
                            .bold()
                            .foregroundColor(Theme.deepRose)

                        // --- TARJETA CON LOS 6 SELLOS ---
                        LoyaltyStampsCard(stamps: stamps)
                            .padding(.horizontal)

                        // --- PREMIO GANADO ---
                        if isCardComplete {
                            VStack(spacing: 12) {
                                Text("🎁 ¡Premio ganado!")
                                    .font(.title2)
                                    .bold()
                                    .foregroundColor(Theme.deepRose)

                                Text("La clienta completó su tarjeta y merece su premio.")
                                    .font(.subheadline)
                                    .foregroundColor(Theme.softText)
                                    .multilineTextAlignment(.center)

                                Button(action: {
                                    // Al canjear el premio la tarjeta se reinicia
                                    viewModel.setLoyaltyStamps(for: currentClient, stamps: 0)
                                }) {
                                    Text("Canjear premio y reiniciar tarjeta")
                                }
                                .buttonStyle(GirlyButtonStyle())
                            }
                            .padding()
                            .girlyCard()
                            .padding(.horizontal)
                        }

                        // --- BOTONES PARA AGREGAR / QUITAR SELLOS ---
                        VStack(spacing: 12) {
                            Button(action: {
                                viewModel.setLoyaltyStamps(for: currentClient, stamps: stamps + 1)
                            }) {
                                Label("Agregar sello", systemImage: "seal.fill")
                            }
                            .buttonStyle(GirlyButtonStyle())
                            .opacity(isCardComplete ? 0.5 : 1)
                            .disabled(isCardComplete)

                            Button(action: {
                                viewModel.setLoyaltyStamps(for: currentClient, stamps: stamps - 1)
                            }) {
                                Text("Quitar un sello")
                                    .font(.subheadline)
                                    .foregroundColor(Theme.softText)
                            }
                            .disabled(stamps == 0)
                        }
                        .padding(.horizontal)

                        // --- ENVIAR LA TARJETA POR WHATSAPP ---
                        VStack(spacing: 8) {
                            Button(action: {
                                confirmingSend = true
                            }) {
                                HStack {
                                    Spacer()
                                    Image(systemName: "message.fill")
                                    Text("Enviar tarjeta por WhatsApp")
                                        .bold()
                                    Spacer()
                                }
                                .foregroundColor(.white)
                                .padding(.vertical, 14)
                                .background(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .fill(Color.green)
                                )
                            }
                            .opacity(canSendWhatsApp ? 1 : 0.5)
                            .disabled(!canSendWhatsApp)

                            Text(canSendWhatsApp
                                 ? "Se abrirá su chat con el mensaje escrito y la imagen de su tarjeta lista para pegar."
                                 : "Agrega el teléfono de la clienta para poder enviarle su tarjeta.")
                                .font(.caption)
                                .foregroundColor(Theme.softText)
                                .multilineTextAlignment(.center)
                        }
                        .padding(.horizontal)

                        Spacer()
                    }
                    .padding(.vertical, 24)
                }
            }
            .alert("Enviar tarjeta", isPresented: $confirmingSend) {
                Button("Abrir WhatsApp") { sendCard() }
                Button("Cancelar", role: .cancel) {}
            } message: {
                Text("La imagen de la tarjeta quedará copiada. En el chat, mantén pulsado el cuadro de mensaje, toca Pegar y envíala.")
            }
            .alert("No se pudo crear la imagen de la tarjeta", isPresented: $imageError) {
                Button("Entendido", role: .cancel) {}
            }
            .navigationTitle("Fidelidad")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Cerrar") { dismiss() }
                        .foregroundColor(Theme.primaryPink)
                }
            }
        }
    }
}

/// La tarjeta con los sellos. Es la misma en la pantalla y en la imagen que se envía.
struct LoyaltyStampsCard: View {
    var stamps: Int

    private let stampsPerRow = 3

    var body: some View {
        VStack(spacing: 20) {
            HStack(spacing: 6) {
                Image(systemName: "sparkles")
                Text("Tarjeta de Fidelidad")
                    .textCase(.uppercase)
                Image(systemName: "sparkles")
            }
            .font(.subheadline)
            .bold()
            .foregroundColor(.white.opacity(0.95))

            Grid(horizontalSpacing: 16, verticalSpacing: 16) {
                ForEach(Array(stride(from: 1, through: Client.maxLoyaltyStamps, by: stampsPerRow)), id: \.self) { first in
                    GridRow {
                        ForEach(first..<min(first + stampsPerRow, Client.maxLoyaltyStamps + 1), id: \.self) { number in
                            StampCircle(number: number, isStamped: number <= stamps)
                                .frame(maxWidth: .infinity)
                        }
                    }
                }
            }

            Text("\(stamps) de \(Client.maxLoyaltyStamps) sellos")
                .font(.headline)
                .foregroundColor(.white)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(
            RoundedRectangle(cornerRadius: 24, style: .continuous)
                .fill(Theme.glamGradient)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 24, style: .continuous)
                .stroke(Theme.goldGradient, lineWidth: 1.5)
        )
        .shadow(color: Theme.primaryPink.opacity(0.35), radius: 12, x: 0, y: 6)
    }
}

/// Imagen de la tarjeta para enviar a la clienta: su nombre y sus sellos, sin botones.
struct LoyaltyCardImage: View {
    var name: String
    var stamps: Int

    var body: some View {
        VStack(spacing: 20) {
            Text(name)
                .font(.title2)
                .bold()
                .foregroundColor(Theme.deepRose)
                .multilineTextAlignment(.center)

            LoyaltyStampsCard(stamps: stamps)

            if stamps >= Client.maxLoyaltyStamps {
                Text("🎁 ¡Premio ganado!")
                    .font(.title3)
                    .bold()
                    .foregroundColor(Theme.deepRose)
            }
        }
        .padding(28)
        .frame(width: 390)
        .background(Theme.backgroundGradient)
        .background(Color.white)
        // Mismo aspecto sin importar el tamaño de letra o el modo oscuro del teléfono
        .environment(\.dynamicTypeSize, .large)
        .environment(\.colorScheme, .light)
    }

    @MainActor
    static func pngData(name: String, stamps: Int) -> Data? {
        let renderer = ImageRenderer(content: LoyaltyCardImage(name: name, stamps: stamps))
        renderer.scale = 3
        renderer.isOpaque = true
        return renderer.uiImage?.pngData()
    }
}

// Un sello individual de la tarjeta: corazón rosa si está sellado,
// número en gris rosado si aún está pendiente
struct StampCircle: View {
    var number: Int
    var isStamped: Bool

    var body: some View {
        ZStack {
            Circle()
                .fill(Color.white)
                .overlay(
                    Circle().stroke(
                        isStamped ? AnyShapeStyle(Theme.goldGradient) : AnyShapeStyle(Color.white.opacity(0.6)),
                        style: StrokeStyle(lineWidth: 2, dash: isStamped ? [] : [5])
                    )
                )

            if isStamped {
                Image(systemName: "heart.fill")
                    .font(.title2)
                    .foregroundColor(Theme.primaryPink)
            } else {
                Text("\(number)")
                    .font(.headline)
                    .foregroundColor(Theme.lightPink)
            }
        }
        .frame(width: 64, height: 64)
        .shadow(color: Theme.deepRose.opacity(isStamped ? 0.3 : 0), radius: 4, x: 0, y: 2)
        .animation(.spring(duration: 0.3), value: isStamped)
    }
}
