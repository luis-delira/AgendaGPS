import SwiftUI
import UIKit
import ImageIO

/// Guarda, carga y elimina fotos en el almacenamiento local del dispositivo
/// (carpeta Documents/ClientImages). Las fotos no se suben a ningún servidor:
/// en Firestore solo se guarda el nombre del archivo.
struct ImageStorageManager {
    static let shared = ImageStorageManager()

    private let folderName = "ClientImages"

    // Lado más largo con el que se guardan las fotos, para no llenar el teléfono
    private let maxPixelSize: CGFloat = 2048

    // Carpeta Documents/ClientImages (se crea si no existe)
    private var folderURL: URL? {
        guard let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first else { return nil }
        let folder = documents.appendingPathComponent(folderName, isDirectory: true)
        if !FileManager.default.fileExists(atPath: folder.path) {
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        }
        return folder
    }

    /// Guarda la imagen como JPEG (reducida si es muy grande) y devuelve el nombre de archivo generado.
    func saveImage(_ image: UIImage) -> String? {
        guard let data = resized(image).jpegData(compressionQuality: 0.8),
              let folder = folderURL else { return nil }

        let filename = "\(UUID().uuidString).jpg"
        do {
            try data.write(to: folder.appendingPathComponent(filename), options: .completeFileProtection)
            return filename
        } catch {
            print("Error guardando imagen local: \(error.localizedDescription)")
            return nil
        }
    }

    /// Carga una imagen guardada previamente a partir de su nombre de archivo.
    func loadImage(named filename: String) -> UIImage? {
        guard let folder = folderURL else { return nil }
        return UIImage(contentsOfFile: folder.appendingPathComponent(filename).path)
    }

    /// Carga una versión reducida de la imagen (para miniaturas y listas).
    func loadThumbnail(named filename: String, maxPixelSize: CGFloat) -> UIImage? {
        guard let folder = folderURL,
              let source = CGImageSourceCreateWithURL(folder.appendingPathComponent(filename) as CFURL, nil) else { return nil }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize
        ]
        guard let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { return nil }
        return UIImage(cgImage: cgImage)
    }

    /// Elimina el archivo de imagen del dispositivo.
    func deleteImage(named filename: String) {
        guard let folder = folderURL else { return }
        try? FileManager.default.removeItem(at: folder.appendingPathComponent(filename))
    }

    /// Fecha en que se tomó la foto, leída de sus metadatos (EXIF), si existe.
    static func captureDate(from data: Data) -> Date? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any],
              let exif = properties[kCGImagePropertyExifDictionary] as? [CFString: Any],
              let dateString = exif[kCGImagePropertyExifDateTimeOriginal] as? String else { return nil }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy:MM:dd HH:mm:ss"
        return formatter.date(from: dateString)
    }

    private func resized(_ image: UIImage) -> UIImage {
        let longestSide = max(image.size.width, image.size.height) * image.scale
        guard longestSide > maxPixelSize else { return image }
        let factor = maxPixelSize / longestSide
        let newSize = CGSize(width: image.size.width * image.scale * factor,
                             height: image.size.height * image.scale * factor)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: newSize, format: format).image { _ in
            image.draw(in: CGRect(origin: .zero, size: newSize))
        }
    }
}

/// Muestra la foto de perfil de una clienta, guardada en el teléfono.
/// Si no hay foto (o no está en este teléfono), muestra un placeholder rosa.
struct ClientImageView: View {
    var filename: String?
    var size: CGFloat

    var body: some View {
        Group {
            if let filename, !filename.isEmpty,
               let uiImage = ImageStorageManager.shared.loadThumbnail(named: filename, maxPixelSize: size * 3) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFill()
            } else {
                placeholder
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
    }

    private var placeholder: some View {
        Image(systemName: "person.circle.fill")
            .resizable()
            .foregroundColor(Theme.lightPink)
    }
}

/// Miniatura cuadrada de una foto local; se carga en segundo plano.
struct LocalPhotoThumbnail: View {
    var filename: String
    var size: CGFloat

    @State private var image: UIImage?

    var body: some View {
        ZStack {
            Rectangle().fill(Theme.blush)
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            } else {
                Image(systemName: "photo")
                    .foregroundColor(Theme.lightPink)
            }
        }
        .frame(width: size, height: size)
        .clipped()
        .task(id: filename) {
            let name = filename
            let pixels = size * 3
            image = await Task.detached(priority: .userInitiated) {
                ImageStorageManager.shared.loadThumbnail(named: name, maxPixelSize: pixels)
            }.value
        }
    }
}
