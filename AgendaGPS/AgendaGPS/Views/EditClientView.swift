import SwiftUI
import PhotosUI

struct EditClientView: View {
    @Environment(\.dismiss) var dismiss
    @ObservedObject var viewModel: ClientsViewModel
    var client: Client
    
    @State private var name: String
    @State private var phoneNumber: String
    @State private var email: String
    @State private var notes: String
    
    // Cumpleaños
    @State private var includeBirthday: Bool
    @State private var birthday: Date
    
    @State private var existingFilename: String?
    @State private var selectedItem: PhotosPickerItem? = nil
    @State private var selectedImage: UIImage? = nil
    @State private var isUploading = false
    
    init(viewModel: ClientsViewModel, client: Client) {
        self.viewModel = viewModel
        self.client = client
        _name = State(initialValue: client.name)
        _phoneNumber = State(initialValue: client.phoneNumber)
        _email = State(initialValue: client.email ?? "")
        _notes = State(initialValue: client.notes ?? "")
        _existingFilename = State(initialValue: client.photoFilename)
        
        // Cargamos el cumpleaños guardado
        _includeBirthday = State(initialValue: client.birthday != nil)
        _birthday = State(initialValue: client.birthday ?? Date())
    }
    
    var body: some View {
        NavigationStack {
            Form {
                Section {
                    HStack {
                        Spacer()
                        PhotosPicker(selection: $selectedItem, matching: .images, photoLibrary: .shared()) {
                            if let selectedImage {
                                Image(uiImage: selectedImage).resizable().scaledToFill().frame(width: 100, height: 100).clipShape(Circle())
                            } else if let filename = existingFilename, !filename.isEmpty {
                                ClientImageView(filename: filename, size: 100)
                            } else {
                                VStack {
                                    Image(systemName: "camera.circle.fill").resizable().frame(width: 80, height: 80).foregroundColor(Theme.primaryPink)
                                    Text("Cambiar foto").font(.caption).foregroundColor(Theme.softText)
                                }
                            }
                        }
                        .task(id: selectedItem) {
                            if let data = try? await selectedItem?.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                                selectedImage = image
                            }
                        }
                        Spacer()
                    }
                    .padding(.vertical, 8)
                }
                
                Section(header: Text("Información personal")) {
                    TextField("Nombre completo", text: $name)
                    TextField("Teléfono", text: $phoneNumber).keyboardType(.phonePad)
                    TextField("Correo (opcional)", text: $email).keyboardType(.emailAddress).autocapitalization(.none)
                }
                
                // --- SECCIÓN DE CUMPLEAÑOS ---
                Section(header: Text("Cumpleaños")) {
                    Toggle("Agregar cumpleaños", isOn: $includeBirthday)
                    if includeBirthday {
                        DatePicker("Fecha", selection: $birthday, displayedComponents: .date)
                    }
                }
                
                Section(header: Text("Notas adicionales")) {
                    TextEditor(text: $notes).frame(height: 100)
                }
            }
            .scrollContentBackground(.hidden)
            .background(GirlyBackground())
            .navigationTitle("Editar clienta")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Cancelar") { dismiss() }.disabled(isUploading)
                }
                
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(isUploading ? "Guardando..." : "Guardar") {
                        isUploading = true
                        var updatedClient = client
                        updatedClient.name = name
                        updatedClient.phoneNumber = phoneNumber
                        updatedClient.email = email.isEmpty ? nil : email
                        updatedClient.notes = notes.isEmpty ? nil : notes
                        updatedClient.birthday = includeBirthday ? birthday : nil // Actualizamos el cumpleaños
                        
                        if let image = selectedImage {
                            viewModel.saveImageLocally(image: image, replacing: existingFilename) { savedFilename in
                                updatedClient.photoFilename = savedFilename
                                viewModel.updateClient(client: updatedClient)
                                isUploading = false
                                dismiss()
                            }
                        } else {
                            updatedClient.photoFilename = existingFilename
                            viewModel.updateClient(client: updatedClient)
                            isUploading = false
                            dismiss()
                        }
                    }
                    .disabled(name.isEmpty || phoneNumber.isEmpty || isUploading)
                }
            }
        }
    }
}
