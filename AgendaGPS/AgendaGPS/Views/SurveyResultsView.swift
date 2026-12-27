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
            HStack {
                SectionHeader(title: "Encuestas", count: stats.answeredCount, icon: "star.bubble.fill")
                Spacer()
                if stats.sentCount > 0 {
                    NavigationLink("Ver todas") { SurveysListView() }
                        .font(.subheadline.bold())
                        .padding(.trailing)
                }
            }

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
                metric(value: decimal(stats.average), label: "Atención (de 5)")
                metric(value: "\(stats.answeredCount) de \(stats.sentCount)", label: "Respondidas")
                metric(value: stats.satisfiedRate?.formatted(.percent.precision(.fractionLength(0))) ?? "–", label: "Satisfechas")
            }

            card("Atención recibida") {
                BarRows(options: stats.attention, color: mark)
            }

            card("Resultado del servicio") {
                BarRows(options: stats.results, color: mark, labelsAbove: true)
            }

            card("Durante la cita") {
                BarRows(options: stats.comfort, color: mark, labelsAbove: true)
            }

            if stats.monthly.count > 1 {
                card("Atención por mes") {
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

            comments("Lo que más les gustó", stats.liked)
            comments("Lo que puedo mejorar", stats.toImprove)
        }
    }

    @ViewBuilder
    private func comments(_ title: String, _ items: [SurveyStats.Comment]) -> some View {
        if !items.isEmpty {
            card(title) {
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(items) { comment in
                        VStack(alignment: .leading, spacing: 2) {
                            Text(comment.text)
                                .font(.subheadline)
                                .foregroundColor(Theme.deepRose)
                            Text("\(comment.firstName) · \(comment.serviceName)")
                                .font(.caption)
                                .foregroundColor(Theme.softText)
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

/// Barras horizontales con cuántas clientas eligieron cada opción.
private struct BarRows: View {
    var options: [SurveyStats.OptionCount]
    var color: Color
    var labelsAbove = false // Para textos largos, que no caben junto a la barra

    private var maximum: Int {
        max(options.map(\.count).max() ?? 0, 1)
    }

    var body: some View {
        Grid(alignment: .leading, horizontalSpacing: 10, verticalSpacing: labelsAbove ? 4 : 10) {
            ForEach(options) { option in
                if labelsAbove {
                    label(option)
                        .padding(.top, option.id == options.first?.id ? 0 : 8)
                }
                GridRow {
                    if !labelsAbove {
                        label(option)
                            .fixedSize()
                    }
                    GeometryReader { proxy in
                        UnevenRoundedRectangle(bottomTrailingRadius: 4, topTrailingRadius: 4)
                            .fill(color)
                            .frame(width: proxy.size.width * Double(option.count) / Double(maximum))
                    }
                    .frame(height: 16)
                    .accessibilityHidden(true)
                    Text("\(option.count)")
                        .font(.caption.bold())
                        .foregroundColor(Theme.softText)
                        .fixedSize()
                        .gridColumnAlignment(.trailing)
                }
            }
        }
    }

    private func label(_ option: SurveyStats.OptionCount) -> some View {
        Text(option.title)
            .font(.subheadline)
            .foregroundColor(Theme.softText)
    }
}
