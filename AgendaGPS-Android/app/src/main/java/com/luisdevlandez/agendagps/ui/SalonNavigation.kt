package com.luisdevlandez.agendagps.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.luisdevlandez.agendagps.data.MessageGroup
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.ui.screens.*
import com.luisdevlandez.agendagps.ui.theme.Girly

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    SUMMARY("resumen", "Resumen", Icons.Filled.BarChart),
    AGENDA("agenda", "Agenda", Icons.Filled.CalendarMonth),
    CLIENTS("clientas", "Clientas", Icons.Filled.People),
    NOTIFICATIONS("notificaciones", "Notificaciones", Icons.Filled.NotificationsActive),
    PROFILE("perfil", "Perfil", Icons.Filled.AccountCircle),
}

/** Rutas de las pantallas que se abren desde las pestañas. */
class SalonRoutes(private val nav: NavController) {
    // Ignora toques repetidos mientras la pantalla nueva se abre
    private fun open(route: String) = nav.navigate(route) { launchSingleTop = true }

    fun back() { nav.popBackStack() }
    fun client(id: String) = open("clienta/$id")
    fun newClient() = open("clienta-nueva")
    fun surveys() = open("encuestas")
    fun messages(group: MessageGroup) = open("mensajes/${group.name}")
    fun editClient(id: String) = open("clienta/$id/editar")
    fun clientAppointments(id: String) = open("clienta/$id/citas")
    fun diagnosis(id: String) = open("clienta/$id/diagnostico")
    fun photo(clientId: String, filename: String) = open("clienta/$clientId/foto/$filename")
    fun loyalty(id: String) = open("clienta/$id/fidelidad")
    fun appointment(id: String) = open("cita/$id")
    fun newAppointment(date: Long) = open("cita-nueva/$date")
    fun editAppointment(id: String) = open("cita/$id/datos")
}

private fun NavBackStackEntry.text(key: String) = arguments?.getString(key).orEmpty()

@Composable
fun SalonNavigation(salon: SalonViewModel, openBirthdays: Boolean, onBirthdaysOpened: () -> Unit) {
    val nav = rememberNavController()
    val go = SalonRoutes(nav)
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    LaunchedEffect(openBirthdays) {
        if (openBirthdays) {
            go.messages(MessageGroup.BIRTHDAYS)
            onBirthdaysOpened()
        }
    }

    Column {
        Box(Modifier.weight(1f)) {
            NavHost(nav, startDestination = Tab.SUMMARY.route, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
                composable(Tab.SUMMARY.route) { SummaryScreen(salon, go) }
                composable(Tab.AGENDA.route) { AgendaScreen(salon, go) }
                composable(Tab.CLIENTS.route) { ClientsScreen(salon, go) }
                composable(Tab.NOTIFICATIONS.route) { NotificationsScreen() }
                composable(Tab.PROFILE.route) { ProfileScreen(salon) }

                composable("mensajes/{grupo}") { MessagesScreen(salon, go, MessageGroup.valueOf(it.text("grupo"))) }
                composable("encuestas") { SurveysScreen(salon, go) }
                composable("clienta-nueva") { ClientFormScreen(salon, go, clientId = null) }
                composable("clienta/{id}") { ClientScreen(salon, go, it.text("id")) }
                composable("clienta/{id}/editar") { ClientFormScreen(salon, go, it.text("id")) }
                composable("clienta/{id}/citas") { ClientAppointmentsScreen(salon, go, it.text("id")) }
                composable("clienta/{id}/diagnostico") { DiagnosisScreen(salon, go, it.text("id")) }
                composable("clienta/{id}/foto/{archivo}") { PhotoScreen(salon, go, it.text("id"), it.text("archivo")) }
                composable("clienta/{id}/fidelidad") { LoyaltyScreen(salon, go, it.text("id")) }
                composable("cita-nueva/{fecha}") { NewAppointmentScreen(salon, go, it.text("fecha").toLongOrNull()) }
                composable("cita/{id}") { AppointmentScreen(salon, go, it.text("id")) }
                composable("cita/{id}/datos") { AppointmentDataScreen(salon, go, it.text("id")) }
            }
        }
        // Los formularios ocupan toda la pantalla, como las hojas de iOS
        if (Tab.entries.any { it.route == route } || route == "clienta/{id}" || route == "clienta/{id}/citas") {
            BottomBar(nav, route)
        }
    }
}

@Composable
private fun BottomBar(nav: NavController, route: String?) {
    val selected = Tab.entries.firstOrNull { it.route == route }
        ?: Tab.entries.lastOrNull { tab -> runCatching { nav.getBackStackEntry(tab.route) }.isSuccess }
    NavigationBar(containerColor = Color.White) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = {
                    if (tab == selected && tab.route != route) {
                        nav.popBackStack(tab.route, inclusive = false) // Tocar la pestaña actual vuelve a su inicio
                    } else {
                        nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(tab.icon, null) },
                label = { Text(tab.label, fontSize = 10.sp, letterSpacing = 0.sp, softWrap = false, overflow = TextOverflow.Visible) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Girly.Pink, selectedTextColor = Girly.Pink, indicatorColor = Girly.Blush,
                    unselectedIconColor = Girly.LightPink, unselectedTextColor = Girly.SoftText,
                ),
            )
        }
    }
}
