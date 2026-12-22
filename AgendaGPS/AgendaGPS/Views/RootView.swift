import SwiftUI
import FirebaseAuth

struct RootView: View {
    @StateObject private var authViewModel = AuthViewModel()
    @State private var showingSplash = true // Solo al abrir la app, no al volver a ella
    
    init() {
        // APLICAMOS EL TEMA "GIRLY" AL INICIAR LA APP
        Theme.applyAppearance()
    }
    
    var body: some View {
        ZStack {
            Group {
                if let user = authViewModel.userSession {
                    // .id: si cambia la cuenta, se crean ViewModels nuevos para ese usuario
                    MainTabView(userId: user.uid)
                        .id(user.uid)
                } else {
                    LoginView()
                }
            }
            .accessibilityHidden(showingSplash)
            
            // El video se muestra encima mientras los datos cargan por detrás
            if showingSplash {
                SplashView {
                    withAnimation(.easeOut(duration: 0.4)) { showingSplash = false }
                }
                .transition(.opacity)
                .zIndex(1)
            }
        }
        // PASO CLAVE: Compartimos este ÚNICO "Cerebro" con toda la app
        .environmentObject(authViewModel)
        
        // ESTILOS GLOBALES DE SWIFTUI:
        .tint(Theme.accent) // Cambia el color por defecto a nuestro rosa en todos los botones y enlaces
        .fontDesign(.rounded) // Hace que el texto de toda la app sea redondeado y más suave visualmente
        .preferredColorScheme(.light) // Mantiene el look "girly" blanco/rosa consistente
    }
}

#Preview {
    RootView()
}
