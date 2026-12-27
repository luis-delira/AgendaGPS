import SwiftUI

struct MainTabView: View {
    // ViewModels compartidos por todas las pestañas: un solo listener de Firestore
    // por colección. Al cerrar sesión esta vista desaparece y los listeners se quitan.
    @StateObject private var appointmentsViewModel: AppointmentsViewModel
    @StateObject private var clientsViewModel: ClientsViewModel
    @StateObject private var surveysViewModel: SurveysViewModel
    @ObservedObject private var notifications = NotificationManager.shared

    // userId: uid de Firebase Auth. Los datos se leen de users/{uid}, igual que en Android.
    init(userId: String) {
        _appointmentsViewModel = StateObject(wrappedValue: AppointmentsViewModel(userId: userId))
        _clientsViewModel = StateObject(wrappedValue: ClientsViewModel(userId: userId))
        _surveysViewModel = StateObject(wrappedValue: SurveysViewModel(userId: userId))
    }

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
        .environmentObject(surveysViewModel)
        // Android no guarda el nombre de la clienta en la cita: lo completamos aquí
        .onReceive(clientsViewModel.$clients) { clients in
            appointmentsViewModel.updateClients(clients)
            if !clientsViewModel.isLoading {
                NotificationManager.shared.scheduleMonthlyBirthdays(clients: clients)
            }
        }
        // Al tocar el aviso del día 1 se abren las cumpleañeras del mes
        .sheet(isPresented: $notifications.openBirthdays) {
            MessagesView(group: .birthdays)
                .environmentObject(clientsViewModel)
                .environmentObject(appointmentsViewModel)
        }
    }
}

#Preview {
    MainTabView(userId: "preview")
        .environmentObject(AuthViewModel())
}
