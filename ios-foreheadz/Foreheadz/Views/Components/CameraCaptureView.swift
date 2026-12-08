@preconcurrency import AVFoundation
import SwiftUI
import UIKit

/// The part of a captured photo that sat inside the guide frame, as fractions of the photo's
/// upright, unmirrored dimensions (`fFrac` is the frame's side over the photo's smaller side).
struct CameraFrame {
    let xFrac: Double
    let yFrac: Double
    let fFrac: Double
}

/// Full-screen camera for snapping a new forehead. Uses AVFoundation directly (front camera
/// first, then back, then an external one) and hands back the captured photo plus the region
/// the guide frame covered.
struct CameraCaptureView: View {
    let onCapture: (UIImage, CameraFrame) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var camera = CameraController()
    @State private var flash: Bool = false
    @State private var screenSize: CGSize?
    @State private var guideFrame: CGRect?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            switch camera.state {
            case .running:
                CameraPreviewLayer(session: camera.session)
                    .ignoresSafeArea()
                    .background {
                        GeometryReader { g in
                            Color.clear
                                .onAppear { screenSize = g.size }
                                .onChange(of: g.size) { _, _ in screenSize = g.size }
                        }
                    }
                    .overlay(guide)
            case .starting:
                ProgressView().tint(.white).controlSize(.large)
            case .denied:
                message(
                    icon: "camera.fill",
                    title: "Camera access is off",
                    body: "Allow camera access in Settings to snap a forehead, or choose a photo from your library instead.",
                    action: ("Open Settings", {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    })
                )
            case .unavailable:
                message(
                    icon: "camera.badge.ellipsis",
                    title: "No camera found",
                    body: "This device has no camera available. Choose a photo from your library instead.",
                    action: nil
                )
            }

            Color.white.opacity(flash ? 0.8 : 0).ignoresSafeArea().allowsHitTesting(false)

            VStack {
                HStack {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 17, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 44, height: 44)
                            .background(.ultraThinMaterial, in: .circle)
                    }
                    .accessibilityLabel("Close camera")
                    Spacer()
                    if camera.state == .running && camera.canSwitch {
                        Button {
                            Haptics.tap()
                            camera.switchCamera()
                        } label: {
                            Image(systemName: "arrow.triangle.2.circlepath.camera")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundStyle(.white)
                                .frame(width: 44, height: 44)
                                .background(.ultraThinMaterial, in: .circle)
                        }
                        .accessibilityLabel("Switch camera")
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)

                Spacer()

                if camera.state == .running {
                    Button {
                        Haptics.tap()
                        withAnimation(.easeOut(duration: 0.08)) { flash = true }
                        withAnimation(.easeIn(duration: 0.3).delay(0.08)) { flash = false }
                        camera.capture()
                    } label: {
                        ZStack {
                            Circle().strokeBorder(.white, lineWidth: 5).frame(width: 78, height: 78)
                            Circle().fill(Theme.pink).frame(width: 62, height: 62)
                        }
                    }
                    .disabled(camera.isCapturing)
                    .accessibilityLabel("Take photo")
                    .padding(.bottom, 30)
                }
            }
        }
        .preferredColorScheme(.dark)
        .task { await camera.start() }
        .onDisappear { camera.stop() }
        .onChange(of: camera.capturedImage) { _, image in
            guard let image else { return }
            onCapture(image, visibleFrame(of: image))
            dismiss()
        }
    }

    /// The part of the captured photo that sat inside the guide frame, in the photo's upright,
    /// unmirrored coordinates. The preview fills the screen and crops the sensor's frame, and
    /// the front camera's preview is mirrored while the saved photo is not — both undone here.
    private func visibleFrame(of image: UIImage) -> CameraFrame {
        let rotated = image.imageOrientation == .left || image.imageOrientation == .right
        let upW = rotated ? image.size.height : image.size.width
        let upH = rotated ? image.size.width : image.size.height
        guard let screen = screenSize else {
            return CameraFrame(xFrac: 0.1, yFrac: 0.1, fFrac: 0.8)
        }
        let scale = max(screen.width / upW, screen.height / upH)
        let visibleW = screen.width / scale
        let visibleH = screen.height / scale
        let originX = (upW - visibleW) / 2
        let originY = (upH - visibleH) / 2
        guard let guide = guideFrame else {
            // No frame recorded: everything the preview showed.
            return CameraFrame(xFrac: originX / upW, yFrac: originY / upH,
                               fFrac: min(visibleW, visibleH) / min(upW, upH))
        }
        let side = guide.width / scale
        var x = originX + guide.minX / scale
        let y = originY + guide.minY / scale
        if camera.isMirrored { x = upW - x - side }
        return CameraFrame(xFrac: x / upW, yFrac: y / upH, fFrac: side / min(upW, upH))
    }

    /// A rounded square showing where the card's crop will sit; its position on the preview is
    /// recorded so the editor can open showing exactly this region.
    private var guide: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height) * 0.82
            let rect = CGRect(x: (geo.size.width - side) / 2, y: (geo.size.height - side) / 2,
                              width: side, height: side)
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .strokeBorder(.white.opacity(0.7), style: StrokeStyle(lineWidth: 2, dash: [10, 8]))
                .frame(width: side, height: side)
                .overlay(alignment: .top) {
                    Text("Fit the forehead near the top")
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(.black.opacity(0.45), in: .capsule)
                        .offset(y: -40)
                }
                .position(x: geo.size.width / 2, y: geo.size.height / 2)
                .onAppear { guideFrame = rect }
                .onChange(of: geo.size) { _, _ in guideFrame = rect }
        }
        .allowsHitTesting(false)
    }

    private func message(icon: String, title: String, body: String, action: (String, () -> Void)?) -> some View {
        VStack(spacing: 14) {
            Image(systemName: icon)
                .font(.system(size: 46))
                .foregroundStyle(Theme.pink)
            Text(title)
                .font(.system(size: 20, weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
            Text(body)
                .font(.system(size: 15, weight: .medium, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
                .multilineTextAlignment(.center)
            if let action {
                Button(action.0, action: action.1)
                    .buttonStyle(ArcadeButtonStyle.arcadePink.height(50))
                    .frame(maxWidth: 260)
                    .padding(.top, 6)
            }
        }
        .padding(32)
    }
}

/// Owns the capture session. Session work happens on a private queue.
@Observable
final class CameraController: NSObject {
    enum State: Equatable { case starting, running, denied, unavailable }

    var state: State = .starting
    var isCapturing: Bool = false
    var capturedImage: UIImage?
    private(set) var canSwitch: Bool = false

    @ObservationIgnored let session = AVCaptureSession()
    @ObservationIgnored private let output = AVCapturePhotoOutput()
    @ObservationIgnored private let queue = DispatchQueue(label: "foreheadz.camera")
    @ObservationIgnored private var input: AVCaptureDeviceInput?
    /// The front camera's preview is mirrored on screen; the saved photo is not.
    @ObservationIgnored var isMirrored: Bool { input?.device.position == .front }
    @ObservationIgnored private var devices: [AVCaptureDevice] = []

    func start() async {
        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            break
        case .notDetermined:
            guard await AVCaptureDevice.requestAccess(for: .video) else { state = .denied; return }
        default:
            state = .denied
            return
        }

        var types: [AVCaptureDevice.DeviceType] = [.builtInWideAngleCamera]
        types.append(.external)
        let discovery = AVCaptureDevice.DiscoverySession(deviceTypes: types, mediaType: .video, position: .unspecified)
        let found = discovery.devices
        // Front camera first (snapping a friend's forehead works either way), then back, then external.
        devices = found.filter { $0.position == .front } + found.filter { $0.position == .back }
            + found.filter { $0.position == .unspecified }
        guard let first = devices.first else { state = .unavailable; return }
        canSwitch = devices.count > 1

        let ok = await configure(device: first)
        state = ok ? .running : .unavailable
    }

    func stop() {
        let session = self.session
        queue.async { if session.isRunning { session.stopRunning() } }
    }

    func switchCamera() {
        guard let current = input?.device, let index = devices.firstIndex(of: current) else { return }
        let next = devices[(index + 1) % devices.count]
        Task { _ = await configure(device: next) }
    }

    func capture() {
        guard !isCapturing, session.isRunning else { return }
        isCapturing = true
        output.capturePhoto(with: AVCapturePhotoSettings(), delegate: self)
    }

    private func configure(device: AVCaptureDevice) async -> Bool {
        let session = self.session
        let output = self.output
        let previous = input
        let newInput: AVCaptureDeviceInput?
        do {
            newInput = try AVCaptureDeviceInput(device: device)
        } catch {
            print("Camera input failed: \(error)")
            return false
        }
        guard let newInput else { return false }
        let ok: Bool = await withCheckedContinuation { continuation in
            queue.async {
                session.beginConfiguration()
                session.sessionPreset = .photo
                if let previous { session.removeInput(previous) }
                var success = false
                if session.canAddInput(newInput) {
                    session.addInput(newInput)
                    success = true
                }
                if success && !session.outputs.contains(output) {
                    if session.canAddOutput(output) { session.addOutput(output) } else { success = false }
                }
                session.commitConfiguration()
                if success && !session.isRunning { session.startRunning() }
                continuation.resume(returning: success)
            }
        }
        if ok { input = newInput }
        return ok
    }
}

extension CameraController: AVCapturePhotoCaptureDelegate {
    nonisolated func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let data = photo.fileDataRepresentation()
        Task { @MainActor in
            self.isCapturing = false
            guard error == nil, let data, let image = UIImage(data: data) else { return }
            self.capturedImage = image
        }
    }
}

/// Live camera feed backed by AVCaptureVideoPreviewLayer.
private struct CameraPreviewLayer: UIViewRepresentable {
    let session: AVCaptureSession

    func makeUIView(context: Context) -> PreviewView {
        let view = PreviewView()
        view.previewLayer.session = session
        view.previewLayer.videoGravity = .resizeAspectFill
        return view
    }

    func updateUIView(_ uiView: PreviewView, context: Context) {}

    final class PreviewView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }
}
