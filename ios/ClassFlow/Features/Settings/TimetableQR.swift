import SwiftUI
#if canImport(AVFoundation) && os(iOS)
import AVFoundation
#endif
import CoreImage.CIFilterBuiltins
import ImageIO
#if canImport(PhotosUI) && os(iOS)
import PhotosUI
#endif
#if canImport(VisionKit) && os(iOS)
import VisionKit
#endif
#if canImport(UIKit)
import UIKit
#endif
import zlib

enum TimetableQR {
    private static let sharedCIContext = CIContext()
    private static let maxPhotoBytes = 20 * 1024 * 1024
    private static let maxDecodePixelSize = 1600

    enum Failure: LocalizedError {
        case noSemester, tooLarge, noCode, imageTooLarge, compressionFailed
        var errorDescription: String? {
            switch self {
            case .noSemester: return "Add a semester before sharing your timetable."
            case .tooLarge: return "This timetable won’t fit in one QR code. Use Share JSON Backup instead."
            case .noCode: return "No QR code found. Choose a clear image showing the entire code."
            case .imageTooLarge: return "That image is too large to scan. Choose a smaller screenshot under 20 MB."
            case .compressionFailed: return "Could not compress the backup data into .cf1 format."
            }
        }
    }

    #if canImport(UIKit)
    @MainActor static func image(for store: TimetableStore) throws -> UIImage {
        guard let semester = store.activeSemester() else { throw Failure.noSemester }
        let courses = store.courses
        let indices = Dictionary(uniqueKeysWithValues: courses.enumerated().map { ($1.id, $0) })
        let rows: [[Any]] = courses.map { [$0.name, $0.shortName, $0.professor, $0.credits, $0.room, $0.colorHex] }
        let slots: [[Any]] = store.classes.compactMap { slot in
            guard let index = indices[slot.courseId], slot.isExtra != true, slot.repeatMode == "weekly" else { return nil }
            return [index, slot.dayOfWeek, slot.startTime, slot.endTime, slot.room ?? ""]
        }
        let object: [String: Any] = ["v": 2, "s": [semester.name, semester.startDate, semester.endDate], "c": rows, "cl": slots]
        let json = try JSONSerialization.data(withJSONObject: object)
        let message = try compressCF1Data(json)
        guard let img = qrImage(from: message) else { throw Failure.tooLarge }
        return img
    }
    #endif

    static func compressCF1(_ rawJson: String) throws -> String {
        try compressCF1Data(Data(rawJson.utf8))
    }

    private static func compressCF1Data(_ json: Data) throws -> String {
        let compressed = try gzip(json)
        let encoded = compressed.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
        return "CF1:" + encoded
    }

    #if canImport(UIKit)
    static func qrImage(from message: String) -> UIImage? {
        let generator = CIFilter.qrCodeGenerator()
        generator.message = Data(message.utf8)
        generator.correctionLevel = "M"
        guard generator.message.count <= 2331, let qr = generator.outputImage else { return nil }
        let bounds = qr.extent.insetBy(dx: -4, dy: -4)
        let padded = qr.composited(over: CIImage(color: .white)).cropped(to: bounds)
        let scaled = padded.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        guard let image = sharedCIContext.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: image)
    }
    #endif

    private static func gzip(_ input: Data) throws -> Data {
        var stream = z_stream()
        guard deflateInit2_(&stream, Z_DEFAULT_COMPRESSION, Z_DEFLATED, 31, 8, Z_DEFAULT_STRATEGY,
                            ZLIB_VERSION, Int32(MemoryLayout<z_stream>.size)) == Z_OK else { throw Failure.compressionFailed }
        defer { deflateEnd(&stream) }
        var output = Data(count: Int(deflateBound(&stream, UInt(input.count))))
        let status = input.withUnsafeBytes { (source: UnsafeRawBufferPointer) in
            output.withUnsafeMutableBytes { (buffer: UnsafeMutableRawBufferPointer) in
                stream.next_in = UnsafeMutablePointer(mutating: source.bindMemory(to: UInt8.self).baseAddress)
                stream.avail_in = UInt32(source.count)
                stream.next_out = buffer.bindMemory(to: UInt8.self).baseAddress
                stream.avail_out = UInt32(buffer.count)
                return deflate(&stream, Z_FINISH)
            }
        }
        guard status == Z_STREAM_END else { throw Failure.compressionFailed }
        return output.prefix(Int(stream.total_out))
    }

    static func readImage(_ data: Data) throws -> String {
        guard data.count <= maxPhotoBytes else { throw Failure.imageTooLarge }
        let ciImage: CIImage
        if let source = CGImageSourceCreateWithData(data as CFData, [kCGImageSourceShouldCache: false] as CFDictionary),
           let cgThumb = CGImageSourceCreateThumbnailAtIndex(
               source,
               0,
               [
                   kCGImageSourceCreateThumbnailFromImageAlways: true,
                   kCGImageSourceCreateThumbnailWithTransform: true,
                   kCGImageSourceThumbnailMaxPixelSize: maxDecodePixelSize
               ] as CFDictionary
           ) {
            ciImage = CIImage(cgImage: cgThumb)
        } else if let fallback = CIImage(data: data, options: [.applyOrientationProperty: true]) {
            ciImage = fallback
        } else {
            throw Failure.noCode
        }

        guard let detector = CIDetector(
                ofType: CIDetectorTypeQRCode,
                context: sharedCIContext,
                options: [CIDetectorAccuracy: CIDetectorAccuracyHigh]
              ),
              let qr = detector.features(in: ciImage).first as? CIQRCodeFeature,
              let payload = qr.messageString else {
            throw Failure.noCode
        }
        return payload
    }
}

struct TimetableQRShareView: View {
    let store: TimetableStore
    @Environment(\.dismiss) private var dismiss
    #if canImport(UIKit)
    @State private var image: UIImage?
    @State private var error: String?

    var body: some View {
        NavigationStack {
            VStack(spacing: 18) {
                if let image {
                    Image(uiImage: image).interpolation(.none).resizable().scaledToFit()
                        .frame(maxWidth: 420).accessibilityLabel("Shared timetable QR code")
                    Text(store.activeSemester()?.name ?? "Timetable").font(.headline)
                    Text("Scan to add this semester’s courses and weekly classes. Personal records aren’t included.")
                        .foregroundStyle(.secondary)
                } else if let error {
                    ContentUnavailableView("Can’t show QR code", systemImage: "qrcode", description: Text(error))
                } else { ProgressView() }
            }
            .padding().multilineTextAlignment(.center)
            .navigationTitle("Share QR Code")
            .toolbar { Button("Done") { dismiss() } }
            .task {
                do { image = try TimetableQR.image(for: store) }
                catch { self.error = error.localizedDescription }
            }
        }
    }
    #else
    var body: some View {
        NavigationStack {
            ContentUnavailableView("QR Sharing Unavailable", systemImage: "qrcode", description: Text("Use Share JSON Backup on macOS."))
                .navigationTitle("Share QR Code")
                .toolbar { Button("Done") { dismiss() } }
        }
    }
    #endif
}

struct TimetableQRImportView: View {
    let store: TimetableStore
    @Environment(\.dismiss) private var dismiss
    #if os(iOS)
    @State private var cameraReady = false
    @State private var cameraPermissionDenied = false
    @State private var cameraMessage = "Checking camera…"
    @State private var photo: PhotosPickerItem?
    @State private var payload: String?
    @State private var result: String?
    @State private var imported = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 18) {
                if let result {
                    ContentUnavailableView(imported ? "Semester imported" : "Couldn’t import code",
                                           systemImage: imported ? "checkmark.circle" : "qrcode",
                                           description: Text(result))
                    if !imported { Button("Try Again") { self.result = nil } }
                } else if let payload {
                    ContentUnavailableView("QR code scanned", systemImage: "qrcode",
                                           description: Text("Import this shared timetable as a new semester? Your existing semesters will be kept."))
                    Button("Import Semester") {
                        imported = store.importJSON(payload, sharedSemesterOnly: true)
                        result = imported ? "The shared timetable is now in ClassFlow." : (store.lastErrorMessage ?? "Not a ClassFlow timetable.")
                        self.payload = nil
                    }.buttonStyle(.borderedProminent)
                    Button("Scan Again") { self.payload = nil }
                } else {
                    if cameraReady {
                        TimetableScanner(onCode: { payload = $0 }, onUnavailable: {
                            cameraReady = false
                            cameraMessage = "Camera unavailable. Choose a QR screenshot instead."
                        })
                        .clipShape(RoundedRectangle(cornerRadius: 20))
                    } else {
                        ContentUnavailableView("Scan a timetable", systemImage: "qrcode.viewfinder", description: Text(cameraMessage))
                        if cameraPermissionDenied {
                            Button("Open Settings") {
                                if let url = URL(string: UIApplication.openSettingsURLString) {
                                    UIApplication.shared.open(url)
                                }
                            }
                            .buttonStyle(.borderedProminent)
                        }
                    }
                    PhotosPicker(selection: $photo, matching: .images) {
                        Label("Scan QR from Photo", systemImage: "photo")
                    }.buttonStyle(.bordered)
                }
            }
            .padding().navigationTitle("Scan QR Code")
            .toolbar { Button("Done") { dismiss() } }
            .task {
                await checkCameraAccess()
            }
            .task(id: photo) {
                guard let photo else { return }
                defer { self.photo = nil }
                do {
                    guard let data = try await photo.loadTransferable(type: Data.self) else { throw TimetableQR.Failure.noCode }
                    let text = try await Task.detached(priority: .userInitiated) {
                        try TimetableQR.readImage(data)
                    }.value
                    if payload == nil { payload = text }
                } catch { result = error.localizedDescription }
            }
        }
    }

    private func checkCameraAccess() async {
        guard DataScannerViewController.isSupported else {
            cameraPermissionDenied = false
            cameraReady = false
            cameraMessage = "Live scanning isn’t available on this device. Choose a QR screenshot instead."
            return
        }

        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            cameraPermissionDenied = false
            cameraReady = DataScannerViewController.isAvailable
            cameraMessage = cameraReady ? "" : "Camera unavailable. Choose a QR screenshot instead."
        case .notDetermined:
            let allowed = await AVCaptureDevice.requestAccess(for: .video)
            cameraPermissionDenied = !allowed
            cameraReady = allowed && DataScannerViewController.isAvailable
            cameraMessage = allowed
                ? "Camera unavailable. Choose a QR screenshot instead."
                : "Allow camera access in Settings, or choose a QR screenshot."
        case .denied:
            cameraPermissionDenied = true
            cameraReady = false
            cameraMessage = "Camera access is denied. Open Settings to allow access, or choose a QR screenshot."
        case .restricted:
            cameraPermissionDenied = false
            cameraReady = false
            cameraMessage = "Camera access is restricted on this device. Choose a QR screenshot instead."
        @unknown default:
            cameraPermissionDenied = false
            cameraReady = false
            cameraMessage = "Camera unavailable. Choose a QR screenshot instead."
        }
    }
    #else
    var body: some View {
        NavigationStack {
            ContentUnavailableView("Camera Scanning Unavailable", systemImage: "qrcode.viewfinder", description: Text("Use Import File on macOS."))
                .navigationTitle("Scan QR Code")
                .toolbar { Button("Done") { dismiss() } }
        }
    }
    #endif
}

#if os(iOS)
private struct TimetableScanner: UIViewControllerRepresentable {
    let onCode: (String) -> Void
    let onUnavailable: () -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }
    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(recognizedDataTypes: [.barcode(symbologies: [.qr])],
                                                isHighlightingEnabled: true)
        scanner.delegate = context.coordinator
        return scanner
    }
    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {
        guard !context.coordinator.attemptedStart, !context.coordinator.didFail, !scanner.isScanning else { return }
        context.coordinator.attemptedStart = true
        do {
            try scanner.startScanning()
        } catch {
            context.coordinator.didFail = true
            DispatchQueue.main.async { onUnavailable() }
        }
    }
    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.delegate = nil
        scanner.stopScanning()
    }

    @MainActor final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        let parent: TimetableScanner
        var delivered = false
        var attemptedStart = false
        var didFail = false
        init(parent: TimetableScanner) { self.parent = parent }
        func dataScanner(_ scanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            guard !delivered else { return }
            for case .barcode(let code) in addedItems {
                if let text = code.payloadStringValue {
                    delivered = true
                    parent.onCode(text)
                    return
                }
            }
        }
        func dataScanner(_ scanner: DataScannerViewController, becameUnavailableWithError error: DataScannerViewController.ScanningUnavailable) {
            guard !didFail else { return }
            didFail = true
            parent.onUnavailable()
        }
    }
}
#endif
