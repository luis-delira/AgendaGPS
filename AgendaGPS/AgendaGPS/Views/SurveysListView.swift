import SwiftUI

/// Encuestas enviadas: quién respondió, quién falta, y borrarlas.
struct SurveysListView: View {
    @EnvironmentObject private var surveysViewModel: SurveysViewModel
    @EnvironmentObject private var appointmentsViewModel: AppointmentsViewModel

    @State private var surveyToDelete: Survey?

    var body: some View {
        let surveys = surveysViewModel.surveys.sorted {
            ($0.answeredAt ?? $0.createdAt ?? .distantFuture) > ($1.answeredAt ?? $1.createdAt ?? .distantFuture)
        }

        List {
            section("Respondidas", surveys.filter(\.isAnswered))
            section("Pendientes", surveys.filter { !$0.isAnswered })
        }
        .overlay {
            if surveys.isEmpty {
                ContentUnavailableView("Sin encuestas", systemImage: "star.bubble")
            }
        }
        .scrollContentBackground(.hidden)
        .background(GirlyBackground())
        .navigationTitle("Encuestas")
        .navigationBarTitleDisplayMode(.inline)
        .alert("¿Eliminar esta encuesta?", isPresented: Binding(
            get: { surveyToDelete != nil },
            set: { if !$0 { surveyToDelete = nil } }
        ), presenting: surveyToDelete) { survey in
            Button("Eliminar", role: .destructive) {
                surveysViewModel.deleteSurvey(survey, appointmentId: appointment(of: survey)?.id)
            }
            Button("Cancelar", role: .cancel) {}
        } message: { _ in
            Text("Dejará de contar en las gráficas y su enlace ya no funcionará.")
        }
    }

    private func appointment(of survey: Survey) -> Appointment? {
        appointmentsViewModel.appointments.first { $0.surveyId == survey.id }
    }

    @ViewBuilder
    private func section(_ title: String, _ surveys: [Survey]) -> some View {
        if !surveys.isEmpty {
            Section("\(title) (\(surveys.count))") {
                ForEach(surveys) { survey in
                    row(survey)
                        .swipeActions {
                            Button("Eliminar") { surveyToDelete = survey }
                                .tint(.red)
                        }
                }
            }
        }
    }

    private func row(_ survey: Survey) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                // El nombre completo sale de la cita; si se borró, queda el de pila
                Text(appointment(of: survey)?.clientName ?? survey.firstName)
                    .font(.subheadline.bold())
                    .foregroundColor(Theme.deepRose)
                Spacer()
                Label(survey.isAnswered ? "Respondida" : "Pendiente",
                      systemImage: survey.isAnswered ? "checkmark.circle.fill" : "clock")
                    .font(.caption)
                    .foregroundColor(survey.isAnswered ? .green : Theme.softText)
            }
            HStack {
                Text(survey.serviceName)
                Spacer()
                if let date = survey.answeredAt ?? survey.createdAt {
                    Text(date.formatted(.dateTime.day().month(.abbreviated).year().locale(Locale(identifier: "es_MX"))))
                }
            }
            .font(.caption)
            .foregroundColor(Theme.softText)
            if let answers = survey.answers {
                Text([SurveyAnswers.face(answers.atencion), answers.servicio?.title].compactMap { $0 }.joined(separator: " "))
                    .font(.caption)
                    .foregroundColor(Theme.softText)
            }
        }
    }
}
