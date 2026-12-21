import SwiftUI

struct MainTabView: View {
    // ViewModels compartidos por todas las pestañas: un solo listener de Firestore
    // por colección. Al cerrar sesión esta vista desaparece y los listeners se quitan.
    @StateObject private var appointmentsViewModel = AppointmentsViewModel()
    @StateObject private var clientsViewModel = ClientsViewModel()

    var body: some View {
        TabView {
            DashboardView()
                .tabItem {
                    Label("Resumen", systemImage: "chart.bar.fill")
                }

            AppointmentsView()
                .tabItem {
                    Label("Agenda", systemImage: "calendar")
                }

            ClientsView()
                .tabItem {
                    Label("Clientas", systemImage: "person.2.fill")
                }

            // NUEVA PESTAÑA: Centro de Notificaciones
            NotificationsView()
                .tabItem {
                    Label("Notificaciones", systemImage: "bell.badge.fill")
                }

            // NUEVA PESTAÑA: Perfil del usuario, al estilo WhatsApp
            ProfileView()
                .tabItem {
                    Label("Perfil", systemImage: "person.crop.circle.fill")
                }
        }
        .environmentObject(appointmentsViewModel)
        .environmentObject(clientsViewModel)
    }
}

#Preview {
    MainTabView()
        .environmentObject(AuthViewModel())
}
