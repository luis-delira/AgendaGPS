import SwiftUI
import AVFoundation

/// Pantalla de inicio: reproduce una vez el video del logo al abrir la app.
/// Se cierra al terminar el video o al tocar la pantalla.
struct SplashView: View {
    var onFinish: () -> Void

    // El video dura 3.5 s. Si no pudiera reproducirse, la app se abre igualmente.
    private let maximumDuration: Duration = .seconds(5)

    var body: some View {
        ZStack {
            // Blanco sólido: el degradado de la app es translúcido y dejaría ver lo de detrás
            Color.white
                .ignoresSafeArea()

            SplashVideo(onEnd: onFinish)
                .aspectRatio(1200 / 720, contentMode: .fit) // Tamaño de splash.mov
                .frame(maxWidth: 480)
                .padding(.horizontal, 32)
        }
        .overlay(alignment: .bottom) {
            Text("By: Elizabeth Alférez")
                .font(.headline)
                .foregroundColor(Theme.primaryPink)
                .multilineTextAlignment(.center)
                .padding(.horizontal)
                .padding(.bottom, 24)
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: onFinish)
        .accessibilityElement()
        .accessibilityLabel("Global Pink Studio. By: Elizabeth Alférez")
        .accessibilityAddTraits(.isButton)
        .accessibilityHint("Toca para continuar")
        .task {
            try? await Task.sleep(for: maximumDuration)
            if !Task.isCancelled { onFinish() }
        }
    }
}

/// Reproductor sin controles. El video (HEVC) tiene fondo transparente.
private struct SplashVideo: UIViewRepresentable {
    var onEnd: () -> Void

    func makeUIView(context: Context) -> PlayerView {
        let view = PlayerView()
        view.play(onEnd: onEnd)
        return view
    }

    func updateUIView(_ uiView: PlayerView, context: Context) {}

    final class PlayerView: UIView {
        override class var layerClass: AnyClass { AVPlayerLayer.self }

        private var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
        private var endObserver: NSObjectProtocol?

        func play(onEnd: @escaping () -> Void) {
            backgroundColor = .clear
            isUserInteractionEnabled = false // Los toques los recibe SplashView

            guard let url = Bundle.main.url(forResource: "splash", withExtension: "mov") else {
                DispatchQueue.main.async(execute: onEnd)
                return
            }

            let item = AVPlayerItem(url: url)
            let player = AVPlayer(playerItem: item)
            player.isMuted = true
            player.actionAtItemEnd = .pause // Deja el logo a la vista mientras se desvanece

            playerLayer.player = player
            playerLayer.videoGravity = .resizeAspect
            // Formato con canal alfa: sin esto el fondo transparente saldría negro
            playerLayer.pixelBufferAttributes = [
                kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA
            ]

            endObserver = NotificationCenter.default.addObserver(
                forName: AVPlayerItem.didPlayToEndTimeNotification, object: item, queue: .main
            ) { _ in onEnd() }

            player.play()
        }

        deinit {
            if let endObserver {
                NotificationCenter.default.removeObserver(endObserver)
            }
        }
    }
}

#Preview {
    SplashView(onFinish: {})
}
