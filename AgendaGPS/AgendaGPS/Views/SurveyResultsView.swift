import SwiftUI
import Charts

/// Sección de Resumen con los resultados de las encuestas de satisfacción.
struct SurveyResultsSection: View {
    var surveys: [Survey]
    var errorMessage: String?
    var onRetry: () -> Void

    var body: some View {
        let stats = SurveyStats(surveys: surveys)

        VStack(alignment: .leading, spacing: 16) {
            SectionHeader(title: "Encuestas", count: stats.answeredCount, icon: "star.bubble.fill")

            if let errorMessage {
                VStack(spacing: 8) {
                    Text(errorMessage)
                        .font(.subheadline)
                        .foregroundColor(Theme.softText)
                        .multilineTextAlignment(.center)
                    Button("Reintentar", action: onRetry)
                        .font(.subheadline.bold())
                        .foregroundColor(Theme.deepRose)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal)
            } else if stats.answeredCount == 0 {
                Text(stats.sentCount == 0
                     ? "Finaliza un servicio desde la agenda y envía la encuesta. Aquí verás los resultados."
                     : "Encuestas creadas: \(stats.sentCount). Aún no hay respuestas.")
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal)
            } else {
                SurveyCharts(stats: stats)
                    .padding(.horizontal)
            }
        }
        .padding(.bottom, 20)
    }
}

/// Cifras, gráficas y comentarios.
struct SurveyCharts: View {
    var stats: SurveyStats

    // Un solo tono para todas las barras y líneas: son magnitudes, no categorías
    private let mark = Theme.deepRose

    var body: some View {
        VStack(spacing: 16) {
            HStack(alignment: .top, spacing: 12) {
                metric(value: decimal(stats.average), label: "Promedio de 5")
                metric(value: "\(stats.answeredCount) de \(stats.sentCount)", label: "Respondidas")
                metric(value: stats.recommendRate.formatted(.percent.precision(.fractionLength(0))), label: "Recomiendan")
            }

            card("Calificación del servicio") {
                BarRows(rows: stats.distribution.map { item in
                    BarRows.Row(label: "\(item.stars) ★", value: Double(item.count), text: "\(item.count)")
                }, maximum: Double(stats.distribution.map(\.count).max() ?? 1), color: mark)
            }

            card("Promedio por pregunta") {
                BarRows(rows: stats.questionAverages.map { item in
                    BarRows.Row(label: item.question, value: item.average, text: decimal(item.average))
                }, maximum: 5, color: mark)
            }

            if stats.monthly.count > 1 {
                card("Promedio por mes") {
                    Chart(stats.monthly) { item in
                        LineMark(x: .value("Mes", monthName(item.month)), y: .value("Promedio", item.average))
                            .foregroundStyle(mark)
                            .lineStyle(StrokeStyle(lineWidth: 2))
                        PointMark(x: .value("Mes", monthName(item.month)), y: .value("Promedio", item.average))
                            .foregroundStyle(mark)
                            .symbolSize(64)
                            .annotation(position: .top) { valueLabel(decimal(item.average)) }
                    }
                    .chartYScale(domain: 1...5.6)
                    .chartYAxis {
                        AxisMarks(position: .leading, values: [1, 2, 3, 4, 5]) { _ in
                            AxisGridLine().foregroundStyle(Theme.lightPink.opacity(0.4))
                            AxisValueLabel().foregroundStyle(Theme.softText)
                        }
                    }
                    .chartXAxis {
                        AxisMarks { _ in AxisValueLabel().foregroundStyle(Theme.softText) }
                    }
                    .frame(height: 170)
                }
            }

            if !stats.recentComments.isEmpty {
                card("Últimos comentarios") {
                    VStack(alignment: .leading, spacing: 12) {
                        ForEach(stats.recentComments) { survey in
                            VStack(alignment: .leading, spacing: 2) {
                                Text(survey.answers?.comentario ?? "")
                                    .font(.subheadline)
                                    .foregroundColor(Theme.deepRose)
                                Text("\(survey.firstName) · \(survey.serviceName) · \(survey.answers?.general ?? 0) ★")
                                    .font(.caption)
                                    .foregroundColor(Theme.softText)
                            }
                        }
                    }
                }
            }
        }
    }

    private func metric(value: String, label: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.title2.bold())
                .foregroundColor(Theme.deepRose)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text(label)
                .font(.caption)
                .foregroundColor(Theme.softText)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 14)
        .padding(.horizontal, 6)
        .girlyCard(cornerRadius: 14)
        .accessibilityElement(children: .combine)
    }

    private func card<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(.headline)
                .foregroundColor(Theme.deepRose)
            content()
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .girlyCard(cornerRadius: 14)
    }

    private func valueLabel(_ text: String) -> some View {
        Text(text)
            .font(.caption.bold())
            .foregroundColor(Theme.softText)
    }

    private func decimal(_ value: Double) -> String {
        value.formatted(.number.precision(.fractionLength(1)))
    }

    private func monthName(_ date: Date) -> String {
        date.formatted(.dateTime.month(.abbreviated).year(.twoDigits).locale(Locale(identifier: "es_MX")))
    }
}

/// Barras horizontales con su etiqueta y su valor en la misma fila.
private struct BarRows: View {
    struct Row: Identifiable {
        let label: String
        let value: Double
        let text: String
        var id: String { label }
    }

    var rows: [Row]
    var maximum: Double
    var color: Color

    var body: some View {
        Grid(alignment: .leading, horizontalSpacing: 10, verticalSpacing: 10) {
            ForEach(rows) { row in
                GridRow {
                    Text(row.label)
                        .font(.subheadline)
                        .foregroundColor(Theme.softText)
                        .fixedSize()
                    GeometryReader { proxy in
                        UnevenRoundedRectangle(bottomTrailingRadius: 4, topTrailingRadius: 4)
                            .fill(color)
                            .frame(width: maximum > 0 ? proxy.size.width * row.value / maximum : 0)
                    }
                    .frame(height: 16)
                    Text(row.text)
                        .font(.caption.bold())
                        .foregroundColor(Theme.softText)
                        .fixedSize()
                        .gridColumnAlignment(.trailing)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }
}
