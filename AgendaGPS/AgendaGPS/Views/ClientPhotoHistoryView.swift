import SwiftUI
import PhotosUI
import UIKit

/// Sección "Historial de trabajos" de la ficha de la clienta: galería de fotos
/// guardadas en el teléfono, con fecha y nota de lo que se hizo.
struct ClientPhotoHistorySection: View {
    @StateObject private var history: ClientPhotoHistory

    @State private var showingLibrary = false
    @State private var showingCamera = false
    @State private var selectedItems: [PhotosPickerItem] = []
    @State private var selectedPhoto: ClientPhoto?
    @State private var isImporting = false

    private let columns = [GridItem(.adaptive(minimum: 100), spacing: 8)]

    init(clientId: String) {
        _history = StateObject(wrappedValue: ClientPhotoHistory(clientId: clientId))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Image(systemName: "photo.on.rectangle.angled")
                    .foregroundColor(Theme.primaryPink)
                Text("Historial de trabajos")
                    .font(.headline)
                    .foregroundColor(Theme.deepRose)
                Spacer()

                Menu {
                    if UIImagePickerController.isSourceTypeAvailable(.camera) {
                        Button {
                            showingCamera = true
                        } label: {
                            Label("Tomar foto", systemImage: "camera")
                        }
                    }
                    Button {
                        showingLibrary = true
                    } label: {
                        Label("Elegir de la galería", systemImage: "photo.on.rectangle")
                    }
                } label: {
                    Label("Agregar", systemImage: "plus.circle.fill")
                        .font(.subheadline.bold())
                        .foregroundColor(Theme.primaryPink)
                }
                .disabled(isImporting)
            }

            if isImporting {
                ProgressView("Guardando fotos...")
                    .tint(Theme.primaryPink)
                    .frame(maxWidth: .infinity)
            }

            if history.photos.isEmpty && !isImporting {
                Text("Aún no hay fotos. Agrega fotos de los trabajos para llevar un historial.")
                    .font(.subheadline)
                    .foregroundColor(Theme.softText)
                    .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                LazyVGrid(columns: columns, spacing: 8) {
                    ForEach(history.sortedPhotos) { photo in
                        Button {
                            selectedPhoto = photo
                        } label: {
                            VStack(spacing: 4) {
                                LocalPhotoThumbnail(filename: photo.filename, size: 100)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                Text(photo.date, format: .dateTime.day().month(.abbreviated).year())
                                    .font(.caption2)
                                    .foregroundColor(Theme.softText)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding()
        .girlyCard(cornerRadius: 14)
        .photosPicker(isPresented: $showingLibrary, selection: $selectedItems, maxSelectionCount: 10, matching: .images)
        .onChange(of: selectedItems) { _, items in
            guard !items.isEmpty else { return }
            importPhotos(items)
        }
        .fullScreenCover(isPresented: $showingCamera) {
            CameraPicker { image in
                history.add([(image: image, date: Date())])
            }
            .ignoresSafeArea()
        }
        .sheet(item: $selectedPhoto) { photo in
            ClientPhotoDetailView(photo: photo, history: history)
        }
    }

    /// Carga las fotos elegidas de la galería y las guarda en el teléfono,
    /// conservando la fecha en que se tomaron.
    private func importPhotos(_ items: [PhotosPickerItem]) {
        isImporting = true
        Task {
            var loaded: [(image: UIImage, date: Date?)] = []
            for item in items {
                if let data = try? await item.loadTransferable(type: Data.self),
                   let image = UIImage(data: data) {
                    loaded.append((image: image, date: ImageStorageManager.captureDate(from: data)))
                }
            }
            history.add(loaded)
            selectedItems = []
            isImporting = false
        }
    }
}

/// Vista de una foto del historial: imagen completa, fecha y nota editables, y borrar.
struct ClientPhotoDetailView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var history: ClientPhotoHistory

    @State private var photo: ClientPhoto
    @State private var note: String
    @State private var image: UIImage?
    @State private var confirmingDelete = false

    init(photo: ClientPhoto, history: ClientPhotoHistory) {
        self.history = history
        _photo = State(initialValue: photo)
        _note = State(initialValue: photo.note ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Group {
                        if let image {
                            Image(uiImage: image)
                                .resizable()
                                .scaledToFit()
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        } else {
                            ProgressView()
                                .frame(maxWidth: .infinity, minHeight: 200)
                        }
                    }
                    .listRowInsets(EdgeInsets(top: 8, leading: 8, bottom: 8, trailing: 8))
                }

                Section(header: Text("Detalles")) {
                    DatePicker("Fecha", selection: $photo.date, displayedComponents: .date)
                    TextField("¿Qué se hizo? (opcional)", text: $note, axis: .vertical)
                        .lineLimit(2...5)
                }

                Section {
                    Button(role: .destructive) {
                        confirmingDelete = true
                    } label: {
                        Label("Eliminar foto", systemImage: "trash")
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .navigationTitle("Foto del historial")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Guardar") {
                        let trimmed = note.trimmingCharacters(in: .whitespacesAndNewlines)
                        photo.note = trimmed.isEmpty ? nil : trimmed
                        history.update(photo)
                        dismiss()
                    }
                }
            }
            .confirmationDialog("¿Eliminar esta foto del historial?", isPresented: $confirmingDelete, titleVisibility: .visible) {
                Button("Eliminar", role: .destructive) {
                    history.delete(photo)
                    dismiss()
                }
                Button("Cancelar", role: .cancel) {}
            } message: {
                Text("La foto se borrará de este teléfono y no se podrá recuperar.")
            }
            .task {
                let filename = photo.filename
                image = await Task.detached(priority: .userInitiated) {
                    ImageStorageManager.shared.loadImage(named: filename)
                }.value
            }
        }
    }
}

/// Cámara del sistema para tomar una foto y devolverla.
struct CameraPicker: UIViewControllerRepresentable {
    var onCapture: (UIImage) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: CameraPicker

        init(_ parent: CameraPicker) {
            self.parent = parent
        }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let image = info[.originalImage] as? UIImage {
                parent.onCapture(image)
            }
            parent.dismiss()
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
        }
    }
}
