import Foundation
import FirebaseCore
import FirebaseFirestore
internal import Combine

/// Encuestas de satisfacción: las crea, arma su enlace y escucha las respuestas.
class SurveysViewModel: ObservableObject {
    @Published private(set) var surveys: [Survey] = []
    @Published private(set) var loadError: String?

    private let userId: String
    private var listener: ListenerRegistration?

    private var db: Firestore { Firestore.firestore() }
    private var surveysCollection: CollectionReference { db.collection("surveys") }

    init(userId: String) {
        self.userId = userId
        fetchSurveys()
    }

    deinit {
        listener?.remove()
    }

    func fetchSurveys() {
        guard listener == nil else { return }
        loadError = nil

        listener = surveysCollection
            .whereField("ownerId", isEqualTo: userId)
            // Con metadatos: así también avisa cuando el servidor confirma que no hay cambios
            .addSnapshotListener(includeMetadataChanges: true) { [weak self] snapshot, error in
                DispatchQueue.main.async {
                    guard let self else { return }
                    if let error {
                        print("Error al cargar las encuestas: \(error.localizedDescription)")
                        self.loadError = Self.message(for: error)
                        // Firestore cierra el listener al fallar: lo soltamos para poder reintentar
                        self.listener?.remove()
                        self.listener = nil
                        return
                    }
                    self.surveys = (snapshot?.documents ?? []).compactMap { document in
                        do {
                            var survey = try document.data(as: Survey.self)
                            survey.id = document.documentID
                            return survey
                        } catch {
                            print("Encuesta \(document.documentID) con formato no válido: \(error)")
                            return nil
                        }
                    }
                    if let snapshot, !snapshot.metadata.isFromCache {
                        let notices = self.surveys.filter(\.isAnswered).map {
                            NotificationManager.Notice(
                                id: $0.id,
                                title: "\(SurveyAnswers.face($0.answers?.atencion ?? 5)) \($0.firstName) respondió tu encuesta",
                                body: "\($0.serviceName). Mira sus respuestas en Resumen."
                            )
                        }
                        NotificationManager.shared.announceNew(notices, kind: "encuesta", userId: self.userId)
                    }
                }
            }
    }

    func survey(id: String?) -> Survey? {
        guard let id else { return nil }
        return surveys.first { $0.id == id }
    }

    /// Borra la encuesta y la desvincula de su cita, para poder enviar otra.
    func deleteSurvey(_ survey: Survey, appointmentId: String?) {
        let batch = db.batch()
        batch.deleteDocument(surveysCollection.document(survey.id))
        if let appointmentId {
            batch.updateData(["surveyId": FieldValue.delete()],
                             forDocument: db.userDocument(userId).collection("appointments").document(appointmentId))
        }
        batch.commit { error in
            if let error {
                print("Error al borrar la encuesta: \(error.localizedDescription)")
            }
        }
    }

    /// Enlace público de la encuesta. El token va después de "#", así no queda
    /// en los registros del servidor. "v" distingue las preguntas actuales: con otra
    /// dirección, el navegador no puede mostrar una copia guardada de la encuesta anterior.
    static func link(token: String) -> String { pageLink("encuesta?v=2", token: token) }

    static func pageLink(_ page: String, token: String) -> String {
        let projectId = FirebaseApp.app()?.options.projectID ?? ""
        return "https://\(projectId).web.app/\(page)#\(token)"
    }

    /// Sin conexión, Firestore no responde hasta recuperarla: avisa a los 10 segundos.
    /// Entrega un solo resultado, siempre en el hilo principal.
    static func withTimeout<T>(_ completion: @escaping (Result<T, SurveyError>) -> Void,
                               work: (@escaping (Result<T, SurveyError>) -> Void) -> Void) {
        var finished = false
        let finish: (Result<T, SurveyError>) -> Void = { result in
            DispatchQueue.main.async {
                guard !finished else { return }
                finished = true
                completion(result)
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 10) {
            finish(.failure(SurveyError(message: "No hay conexión con el servidor. Inténtalo de nuevo cuando tengas internet.")))
        }
        work(finish)
    }

    /// Crea la encuesta de una cita y devuelve su token cuando el servidor la confirma
    /// (si se enviara antes, la clienta podría abrir un enlace que aún no existe).
    /// Si la cita ya tiene encuesta, reutiliza la misma.
    func prepareSurvey(for appointment: Appointment, completion: @escaping (Result<String, SurveyError>) -> Void) {
        Self.withTimeout(completion) { self.createSurvey(for: appointment, finish: $0) }
    }

    private func createSurvey(for appointment: Appointment, finish: @escaping (Result<String, SurveyError>) -> Void) {
        if let existing = appointment.surveyId {
            // Puede venir de un intento sin conexión: esperamos a que esté en el servidor
            db.waitForPendingWrites { error in
                if let error {
                    finish(.failure(SurveyError(message: Self.message(for: error))))
                } else {
                    finish(.success(existing))
                }
            }
            return
        }
        guard let appointmentId = appointment.id else {
            finish(.failure(SurveyError(message: "La cita todavía no se ha guardado.")))
            return
        }

        let token = Self.newToken()
        let firstName = appointment.clientName.split(separator: " ").first.map(String.init) ?? ""
        let batch = db.batch()
        batch.setData([
            "ownerId": userId,
            "firstName": String(firstName.prefix(60)),
            "serviceName": String(appointment.serviceName.prefix(120)),
            "status": Survey.pendingStatus,
            "createdAt": FieldValue.serverTimestamp()
        ], forDocument: surveysCollection.document(token))
        batch.updateData(["surveyId": token],
                         forDocument: db.userDocument(userId).collection("appointments").document(appointmentId))

        batch.commit { error in
            if let error {
                print("Error al crear la encuesta: \(error.localizedDescription)")
                finish(.failure(SurveyError(message: Self.message(for: error))))
            } else {
                finish(.success(token))
            }
        }
    }

    static func newToken() -> String {
        let alphabet = Array("ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789")
        return String((0..<32).map { _ in alphabet.randomElement()! })
    }

    static func message(for error: Error) -> String {
        let nsError = error as NSError
        if nsError.domain == FirestoreErrorDomain, nsError.code == FirestoreErrorCode.permissionDenied.rawValue {
            return "Firestore no lo permite todavía. Falta publicar sus reglas de seguridad."
        }
        return error.localizedDescription
    }
}

struct SurveyError: Error {
    let message: String
}
