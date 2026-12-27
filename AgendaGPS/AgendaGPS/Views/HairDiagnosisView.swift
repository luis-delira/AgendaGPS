import SwiftUI

/// Tarjeta "Historial y diagnóstico capilar" en la ficha de la clienta.
struct HairDiagnosisSection: View {
    @ObservedObject var viewModel: ClientsViewModel
    var client: Client

    @State private var showingEditor = false

    private var diagnosis: HairDiagnosis? { client.hairDiagnosis }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Image(systemName: "comb.fill")
                    .foregroundColor(Theme.primaryPink)
                Text("Historial y diagnóstico capilar")
                    .font(.headline)
                    .foregroundColor(Theme.deepRose)
                Spacer()
                Button(diagnosis == nil ? "Agregar" : "Editar") {
                    showingEditor = true
                }
                .font(.subheadline.bold())
                .foregroundColor(Theme.primaryPink)
            }

            if let diagnosis {
                VStack(alignment: .leading, spacing: 8) {
                    DiagnosisRow(title: "Tipo de cabello", value: diagnosis.hairType?.label)
                    DiagnosisRow(title: "Largo", value: diagnosis.length?.label)
                    DiagnosisRow(title: "Grosor", value: diagnosis.thickness?.label)
                    DiagnosisRow(title: "Condición", value: diagnosis.conditions.isEmpty ? nil : diagnosis.conditions.map(\.label).joined(separator: ", "))
                    DiagnosisTextBlock(title: "Tratamientos anteriores",
                                       text: diagnosis.previousTreatments.isEmpty ? "Ninguno" : diagnosis.previousTreatments.joined(separator: "\n"))

                    VStack(alignment: .leading, spacing: 4) {
                        Text("Procesos químicos anteriores")
                            .font(.subheadline)
                            .foregroundColor(Theme.softText)
                        if diagnosis.chemicalProcesses.isEmpty {
                            Text("Ninguno registrado")
                                .font(.subheadline)
                                .foregroundColor(Theme.deepRose)
                        } else {
                            ForEach(diagnosis.chemicalProcesses, id: \.self) { process in
                                Label(process, systemImage: "drop.fill")
                                    .font(.subheadline)
                                    .foregroundColor(Theme.deepRose)
                            }
                        }
                    }

                    DiagnosisTextBlock(title: "Recomendaciones realizadas", text: diagnosis.recommendations)
                    DiagnosisTextBlock(title: "Productos que utiliza en casa", text: diagnosis.homeProducts)

                    if let updatedAt = diagnosis.updatedAt {
                        Text("Actualizado el \(updatedAt.formatted(.dateTime.day().month(.wide).year()))")
                            .font(.caption)
                            .foregroundColor(Theme.softText)
                            .padding(.top, 4)
                    }
                }
            } else {
                Text("Aún no hay diagnóstico. Registra el tipo, largo, grosor y condición de su cabello, y sus procesos químicos anteriores.")
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
            }
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .girlyCard(cornerRadius: 14)
        .sheet(isPresented: $showingEditor) {
            HairDiagnosisEditView(viewModel: viewModel, client: client)
        }
    }
}

private struct DiagnosisRow: View {
    var title: String
    var value: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.subheadline)
                .foregroundColor(Theme.softText)
            Spacer()
            Text(value ?? "Sin registrar")
                .font(.subheadline.bold())
                .foregroundColor(value == nil ? Theme.lightPink : Theme.deepRose)
                .multilineTextAlignment(.trailing)
        }
    }
}

private struct DiagnosisTextBlock: View {
    var title: String
    var text: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.subheadline)
                .foregroundColor(Theme.softText)
            Text(text ?? "Sin registrar")
                .font(.subheadline)
                .foregroundColor(text == nil ? Theme.lightPink : Theme.deepRose)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

/// Formulario para registrar o editar el diagnóstico capilar.
struct HairDiagnosisEditView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var viewModel: ClientsViewModel
    var client: Client

    @State private var diagnosis: HairDiagnosis
    @State private var newProcess = ""
    @State private var recommendations: String
    @State private var homeProducts: String

    init(viewModel: ClientsViewModel, client: Client) {
        self.viewModel = viewModel
        self.client = client
        let current = client.hairDiagnosis ?? HairDiagnosis()
        _diagnosis = State(initialValue: current)
        _recommendations = State(initialValue: current.recommendations ?? "")
        _homeProducts = State(initialValue: current.homeProducts ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Tipo de cabello")) {
                    OptionPicker(selection: $diagnosis.hairType)
                }

                Section(header: Text("Largo")) {
                    OptionPicker(selection: $diagnosis.length)
                }

                Section(header: Text("Grosor")) {
                    OptionPicker(selection: $diagnosis.thickness)
                }

                Section(header: Text("Condición"), footer: Text("Puedes elegir varias.")) {
                    ForEach(HairCondition.allCases) { option in
                        Button { toggle(option) } label: {
                            HStack {
                                Text(option.label).foregroundColor(.primary)
                                Spacer()
                                if diagnosis.conditions.contains(option) {
                                    Image(systemName: "checkmark").foregroundColor(Theme.primaryPink)
                                }
                            }
                        }
                        .accessibilityAddTraits(diagnosis.conditions.contains(option) ? .isSelected : [])
                    }
                }

                Section(header: Text("Tratamientos anteriores")) {
                    treatment("Tinte", isOn: $diagnosis.hasDye, notes: $diagnosis.dyeNotes)
                    treatment("Decoloración", isOn: $diagnosis.hasBleach, notes: $diagnosis.bleachNotes)
                    treatment("Alisado", isOn: $diagnosis.hasStraightening, notes: $diagnosis.straighteningNotes)
                }

                Section(header: Text("Procesos químicos anteriores"),
                        footer: Text("Por ejemplo: keratina, permanente, botox capilar. Desliza a la izquierda para eliminar.")) {
                    ForEach(diagnosis.chemicalProcesses, id: \.self) { process in
                        Label(process, systemImage: "drop.fill")
                    }
                    .onDelete { offsets in
                        diagnosis.chemicalProcesses.remove(atOffsets: offsets)
                    }

                    HStack {
                        TextField("Agregar químico o proceso", text: $newProcess)
                            .submitLabel(.done)
                            .onSubmit(addProcess)
                        Button(action: addProcess) {
                            Image(systemName: "plus.circle.fill")
                                .foregroundColor(Theme.primaryPink)
                        }
                        .disabled(newProcess.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }

                Section(header: Text("Recomendaciones realizadas")) {
                    TextField("Cuidados, tratamientos o servicios recomendados", text: $recommendations, axis: .vertical)
                        .lineLimit(3...8)
                }

                Section(header: Text("Productos que utiliza en casa")) {
                    TextField("Shampoo, acondicionador, mascarillas, aceites...", text: $homeProducts, axis: .vertical)
                        .lineLimit(3...8)
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .navigationTitle("Diagnóstico capilar")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        addProcess() // Por si dejó un químico escrito sin agregar
                        diagnosis.recommendations = recommendations.trimmedOrNil
                        diagnosis.homeProducts = homeProducts.trimmedOrNil
                        viewModel.updateHairDiagnosis(for: client, diagnosis: diagnosis)
                        dismiss()
                    }
                }
            }
        }
    }

    private func toggle(_ option: HairCondition) {
        if diagnosis.conditions.contains(option) {
            diagnosis.conditions.removeAll { $0 == option }
        } else {
            diagnosis.conditions = HairCondition.allCases.filter { diagnosis.conditions.contains($0) || $0 == option }
        }
    }

    @ViewBuilder
    private func treatment(_ title: String, isOn: Binding<Bool>, notes: Binding<String?>) -> some View {
        Toggle(title, isOn: isOn)
            .tint(Theme.primaryPink)
        if isOn.wrappedValue {
            TextField("Notas de \(title.lowercased())", text: notes.orEmpty, axis: .vertical)
                .lineLimit(1...4)
        }
    }

    private func addProcess() {
        let trimmed = newProcess.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        if !diagnosis.chemicalProcesses.contains(where: { $0.caseInsensitiveCompare(trimmed) == .orderedSame }) {
            diagnosis.chemicalProcesses.append(trimmed)
        }
        newProcess = ""
    }
}

/// Selector segmentado para opciones cortas; tocar la opción elegida la deja sin registrar.
private struct OptionPicker<Option: HairOption>: View {
    @Binding var selection: Option?

    var body: some View {
        HStack(spacing: 8) {
            ForEach(Array(Option.allCases), id: \.self) { option in
                let isSelected = selection == option
                Button {
                    selection = isSelected ? nil : option
                } label: {
                    Text(option.label)
                        .font(.subheadline.bold())
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .foregroundColor(isSelected ? .white : Theme.deepRose)
                        .background(
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(isSelected ? AnyShapeStyle(Theme.pinkGradient) : AnyShapeStyle(Theme.blush))
                        )
                }
                .buttonStyle(.plain)
            }
        }
        .listRowInsets(EdgeInsets(top: 8, leading: 12, bottom: 8, trailing: 12))
    }
}
