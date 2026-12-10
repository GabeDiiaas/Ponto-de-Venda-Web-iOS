import AVFoundation
import SwiftUI
import Vision
import Security
import UserNotifications
import PontoVendaShared

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let host = AppHost()
        let controller = MainViewControllerKt.MainViewController(host: host)
        host.presenter = controller
        UNUserNotificationCenter.current().delegate = host
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private final class AppHost: NSObject, IosHost, UNUserNotificationCenterDelegate {
    weak var presenter: UIViewController?
    private var orderBackHandler: NativeBackHandler?
    private var backHandler: NativeBackHandler?
    private lazy var backGesture = UIScreenEdgePanGestureRecognizer(target: self, action: #selector(onBackSwipe(_:)))

    func updateBackHandler(handler: NativeBackHandler?) {
        backHandler = handler
        syncBackGesture()
    }

    func updateOrderBackHandler(handler: NativeBackHandler?) {
        orderBackHandler = handler
        syncBackGesture()
    }

    private func syncBackGesture() {
        if backGesture.view == nil {
            backGesture.edges = .left
            backGesture.cancelsTouchesInView = false
            presenter?.view.addGestureRecognizer(backGesture)
        }
        backGesture.isEnabled = backHandler != nil || orderBackHandler != nil
    }

    @objc private func onBackSwipe(_ recognizer: UIScreenEdgePanGestureRecognizer) {
        if recognizer.state == .ended { (backHandler ?? orderBackHandler)?.back() }
    }

    func presentPdf(data: Data, filename: String, print: Bool, result: PdfDelivery) {
        guard let presenter else { result.finish(error: "Visualização indisponível."); return }
        if print {
            let manager = UIPrintInteractionController.shared
            guard UIPrintInteractionController.canPrint(data) else {
                result.finish(error: "O PDF não pode ser enviado à impressora.")
                return
            }
            let info = UIPrintInfo(dictionary: nil)
            info.jobName = filename
            info.outputType = .grayscale
            manager.printInfo = info
            manager.printingItem = data
            let completed: UIPrintInteractionController.CompletionHandler = { _, didPrint, error in
                result.finish(error: error?.localizedDescription ?? (didPrint ? nil : "Impressão cancelada."))
            }
            let displayed: Bool
            if UIDevice.current.userInterfaceIdiom == .pad {
                displayed = manager.present(from: presenter.view.bounds.insetBy(dx: 10, dy: 10),
                                            in: presenter.view, animated: true, completionHandler: completed)
            } else {
                displayed = manager.present(animated: true, completionHandler: completed)
            }
            if !displayed { result.finish(error: "Não foi possível abrir a impressão.") }
        } else {
            do {
                let file = FileManager.default.temporaryDirectory.appendingPathComponent(filename)
                try data.write(to: file, options: .atomic)
                let share = UIActivityViewController(activityItems: [file], applicationActivities: nil)
                share.popoverPresentationController?.sourceView = presenter.view
                share.popoverPresentationController?.sourceRect = presenter.view.bounds.insetBy(dx: 10, dy: 10)
                share.completionWithItemsHandler = { _, completed, _, error in
                    try? FileManager.default.removeItem(at: file)
                    if completed { Self.notifyReport(filename) }
                    result.finish(error: error?.localizedDescription)
                }
                presenter.present(share, animated: true)
            } catch {
                result.finish(error: error.localizedDescription)
            }
        }
    }

    private static func notifyReport(_ filename: String) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = "Relatório de pedido"
            content.body = filename
            content.sound = .default
            center.add(UNNotificationRequest(identifier: UUID().uuidString, content: content, trigger: nil),
                       withCompletionHandler: nil)
        }
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    func loadCredential() -> String? { CredentialVault.read() }
    func saveCredential(value: String) -> Bool { CredentialVault.save(value) }
    func clearCredential() { CredentialVault.clear() }

    func scan(result: ScanResult) {
        let showCamera = { [weak self] (allowed: Bool) in
            DispatchQueue.main.async {
                guard let presenter = self?.presenter else {
                    result.finish(code: nil)
                    return
                }
                guard allowed else {
                    let alert = UIAlertController(
                        title: "Permissão de câmera",
                        message: "Permita o acesso à câmera nos Ajustes para ler códigos de barras.",
                        preferredStyle: .alert
                    )
                    alert.addAction(UIAlertAction(title: "OK", style: .default) { _ in
                        result.finish(code: nil)
                    })
                    presenter.present(alert, animated: true)
                    return
                }
                let scanner = BarcodeScannerController(result: result)
                scanner.modalPresentationStyle = .fullScreen
                presenter.present(scanner, animated: true)
            }
        }
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized: showCamera(true)
        case .notDetermined: AVCaptureDevice.requestAccess(for: .video, completionHandler: showCamera)
        default: showCamera(false)
        }
    }
}

private final class BarcodeScannerController: UIViewController,
    AVCaptureMetadataOutputObjectsDelegate, AVCaptureVideoDataOutputSampleBufferDelegate {
    private let session = AVCaptureSession()
    private let metadata = AVCaptureMetadataOutput()
    private let frames = AVCaptureVideoDataOutput()
    private let cameraQueue = DispatchQueue(label: "com.example.pondovenda.camera")
    private let ocrQueue = DispatchQueue(label: "com.example.pondovenda.camera.ocr")
    private let guide = UIView()
    private var preview: AVCaptureVideoPreviewLayer?
    private var result: ScanResult?
    private var lastOCRTime: TimeInterval = 0
    private var previousText: String?
    private let cameraReadyTime = ProcessInfo.processInfo.systemUptime + 3
    private static let printedNumber = try! NSRegularExpression(pattern: "[0-9OQILSB|]{8,15}")

    init(result: ScanResult) {
        self.result = result
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { return nil }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        guide.isUserInteractionEnabled = false
        guide.layer.borderWidth = 2
        guide.layer.cornerRadius = 12
        guide.layer.borderColor = UIColor.white.cgColor
        view.addSubview(guide)

        let close = UIButton(type: .system)
        close.setImage(UIImage(systemName: "xmark"), for: .normal)
        close.tintColor = .white
        close.accessibilityLabel = "Fechar leitor"
        close.addTarget(self, action: #selector(cancel), for: .touchUpInside)
        close.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(close)
        NSLayoutConstraint.activate([
            close.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 8),
            close.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -16),
            close.widthAnchor.constraint(equalToConstant: 48),
            close.heightAnchor.constraint(equalToConstant: 48)
        ])
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard preview == nil else { return }
        guard let camera = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back),
              let input = try? AVCaptureDeviceInput(device: camera),
              session.canAddInput(input) else { failToStart(); return }
        session.beginConfiguration()
        session.addInput(input)
        guard session.canAddOutput(metadata) else {
            session.commitConfiguration()
            failToStart()
            return
        }
        session.addOutput(metadata)
        metadata.setMetadataObjectsDelegate(self, queue: .main)
        let formats: [AVMetadataObject.ObjectType] = [
            .ean8, .ean13, .upce, .code39, .code93, .code128, .interleaved2of5, .itf14, .qr, .pdf417, .dataMatrix, .aztec
        ]
        metadata.metadataObjectTypes = formats.filter { metadata.availableMetadataObjectTypes.contains($0) }
        if session.canAddOutput(frames) {
            frames.alwaysDiscardsLateVideoFrames = true
            frames.setSampleBufferDelegate(self, queue: ocrQueue)
            session.addOutput(frames)
        }
        session.commitConfiguration()
        let layer = AVCaptureVideoPreviewLayer(session: session)
        layer.videoGravity = .resizeAspectFill
        view.layer.insertSublayer(layer, at: 0)
        preview = layer
        view.setNeedsLayout()
        cameraQueue.async { [session] in session.startRunning() }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        let bounds = view.bounds
        guide.frame = CGRect(x: bounds.width * 0.1, y: bounds.midY - 70, width: bounds.width * 0.8, height: 140)
        preview?.frame = bounds
        if let preview {
            metadata.rectOfInterest = preview.metadataOutputRectConverted(fromLayerRect: guide.frame)
        }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        cameraQueue.async { [session] in
            if session.isRunning { session.stopRunning() }
        }
    }

    func metadataOutput(_ output: AVCaptureMetadataOutput, didOutput objects: [AVMetadataObject], from connection: AVCaptureConnection) {
        guard ProcessInfo.processInfo.systemUptime >= cameraReadyTime else { return }
        let codes = objects.compactMap { ($0 as? AVMetadataMachineReadableCodeObject)?.stringValue }
        if let code = codes.map({ $0.trimmingCharacters(in: .whitespacesAndNewlines) })
            .first(where: { (8...15).contains($0.count) }) {
            finish(code)
        }
    }

    func captureOutput(_ output: AVCaptureOutput, didOutput sampleBuffer: CMSampleBuffer, from connection: AVCaptureConnection) {
        let now = ProcessInfo.processInfo.systemUptime
        guard now >= cameraReadyTime, now - lastOCRTime > 0.4 else { return }
        lastOCRTime = now
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .fast
        request.usesLanguageCorrection = false
        request.regionOfInterest = CGRect(x: 0.06, y: 0.28, width: 0.88, height: 0.22)
        let handler = VNImageRequestHandler(cmSampleBuffer: sampleBuffer, orientation: .right)
        do {
            try handler.perform([request])
        } catch {
            previousText = nil
            return
        }
        let text = request.results?
            .sorted { abs($0.boundingBox.midY - 0.4) < abs($1.boundingBox.midY - 0.4) }
            .compactMap { observation in
                observation.topCandidates(1).first.flatMap { Self.validPrintedNumber(in: $0.string) }
            }.first
        if let text, text == previousText {
            DispatchQueue.main.async { [weak self] in self?.finish(text) }
        }
        previousText = text
    }

    private static func validPrintedNumber(in text: String) -> String? {
        let uppercased = text.uppercased()
        let corrections: [Character: Character] = ["O": "0", "Q": "0", "I": "1", "L": "1",
                                                    "|": "1", "S": "5", "B": "8"]
        let fullRange = NSRange(uppercased.startIndex..<uppercased.endIndex, in: uppercased)
        for match in printedNumber.matches(in: uppercased, range: fullRange) {
            guard let range = Range(match.range, in: uppercased) else { continue }
            let code = String(uppercased[range].map { corrections[$0] ?? $0 })
            guard [8, 12, 13, 14].contains(code.count) else { continue }
            let digits = code.compactMap(\.wholeNumberValue)
            let total = digits.dropLast().reversed().enumerated()
                .reduce(0) { $0 + $1.element * ($1.offset.isMultiple(of: 2) ? 3 : 1) }
            if digits.last == (10 - total % 10) % 10 { return code }
        }
        return nil
    }

    @objc private func cancel() { finish(nil) }

    private func failToStart() {
        let alert = UIAlertController(title: "Câmera indisponível", message: nil, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "Fechar", style: .default) { [weak self] _ in self?.finish(nil) })
        present(alert, animated: true)
    }

    private func finish(_ code: String?) {
        guard let result else { return }
        self.result = nil
        dismiss(animated: true) { result.finish(code: code) }
    }
}

private enum CredentialVault {
    private static var query: [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "com.example.pondovenda.ios",
            kSecAttrAccount as String: "pdv_dados_de_acesso"
        ]
    }

    static func read() -> String? {
        var lookup = query
        lookup[kSecReturnData as String] = true
        lookup[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        guard SecItemCopyMatching(lookup as CFDictionary, &result) == errSecSuccess,
              let bytes = result as? Data else { return nil }
        return String(data: bytes, encoding: .utf8)
    }

    static func save(_ value: String) -> Bool {
        let data = Data(value.utf8)
        let attributes = [kSecValueData as String: data]
        let status = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
        if status == errSecSuccess { return true }
        guard status == errSecItemNotFound else { return false }
        var item = query
        item[kSecValueData as String] = data
        item[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        return SecItemAdd(item as CFDictionary, nil) == errSecSuccess
    }

    static func clear() {
        SecItemDelete(query as CFDictionary)
    }
}
