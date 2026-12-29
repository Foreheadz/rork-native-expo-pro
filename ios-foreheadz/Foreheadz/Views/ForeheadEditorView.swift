import PhotosUI
import SwiftUI

/// Add or edit one of the player's own Foreheadz: photo, forehead crop, name and four clues.
struct ForeheadEditorView: View {
    let existing: CustomForehead?

    @Environment(\.dismiss) private var dismiss
    @State private var photo: UIImage?
    @State private var photoChanged: Bool = false
    @State private var name: String = ""
    @State private var clues: [String] = ["", "", "", ""]
    @State private var visible: Double = 0.42
    @State private var cropOffset: Double = 0.1
    @State private var cropX: Double = 0.5
    @State private var zoom: Double = 1
    @State private var gender: String?
    @State private var pickerItem: PhotosPickerItem?
    @State private var showCamera: Bool = false
    /// Photo handed back by the camera; applied while the camera cover is still up, with one
    /// forced re-render when it closes (updates there can otherwise be swallowed until a tap).
    @State private var pendingCapture: UIImage?
    /// The region the camera's guide frame covered, applied with the photo.
    @State private var pendingFrame: CameraFrame?
    /// Bumped when the camera cover closes; resets the card's identity to force a fresh render.
    @State private var cardNudge = 0
    @State private var confirmDelete: Bool = false
    @State private var saveFailed: Bool = false
    @State private var loadingPhoto: Bool = false
    /// The photo as picked; `studioPhoto` is the same photo on the built-in Foreheadz backdrop.
    @State private var originalPhoto: UIImage?
    @State private var studioPhoto: UIImage?
    @State private var useStudio: Bool = true
    @State private var studioState: StudioState = .idle
    @State private var studioTask: Task<Void, Never>?
    @FocusState private var focused: Field?

    private enum Field: Hashable { case name, clue(Int) }
    private enum StudioState { case idle, working, failed }

    private static let clueHints = [
        "Hardest: a deep-cut fact",
        "A bit easier",
        "Easier still",
        "Easiest: a dead giveaway",
    ]

    private var trimmedName: String { name.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var trimmedClues: [String] { clues.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) } }
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    private var canSave: Bool {
        photo != nil && studioState != .working && !trimmedName.isEmpty && trimmedClues.allSatisfy { !$0.isEmpty }
    }

    private var saveButton: some View {
        Button {
            save()
        } label: {
            Text(canSave ? "Save Forehead" : missingHint)
        }
        .buttonStyle(canSave ? ArcadeButtonStyle.arcadePink : ArcadeButtonStyle.arcadeDisabled)
        .disabled(!canSave)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                LinearGradient(colors: [Theme.indigoNight, Theme.night], startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        GameCardEditor(photo: photo, visible: $visible, offsetY: $cropOffset, offsetX: $cropX,
                                       zoom: $zoom, isLoading: loadingPhoto)
                            .id(cardNudge)
                            .padding(.top, 8)
                            .frame(maxWidth: verticalSizeClass == .compact ? 260 : .infinity)
                            .frame(maxWidth: .infinity)
                        zoomControls
                        photoButtons
                        if photo != nil { studioToggle }
                        nameField
                        genderField
                        cluesCard
                        if existing != nil {
                            Button(role: .destructive) {
                                confirmDelete = true
                            } label: {
                                Label("Delete this Forehead", systemImage: "trash")
                                    .font(.system(size: 15, weight: .bold, design: .rounded))
                                    .foregroundStyle(Theme.red)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 44)
                            }
                        }
                        // Sideways the button scrolls with the form so it never covers the fields.
                        if verticalSizeClass == .compact { saveButton }
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 24)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            .safeAreaInset(edge: .bottom) {
                if verticalSizeClass != .compact {
                    saveButton
                        .padding(.horizontal, 20)
                        .padding(.vertical, 8)
                        .frame(maxWidth: 560)
                        .frame(maxWidth: .infinity)
                        .background(Theme.night.opacity(0.96))
                }
            }
            .navigationTitle(existing == nil ? "Add a Forehead" : "Edit Forehead")
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(.hidden, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .keyboard) {
                    HStack {
                        Spacer()
                        Button("Done") { focused = nil }
                    }
                }
            }
        }
        .preferredColorScheme(.dark)
        .presentationBackground(Theme.night)
        .interactiveDismissDisabled(existing == nil && (photo != nil || !trimmedName.isEmpty))
        .onAppear(perform: loadExisting)
        .onChange(of: pickerItem) { _, item in
            guard let item else { return }
            Task { await loadPicked(item) }
        }
        .fullScreenCover(isPresented: $showCamera) {
            CameraCaptureView { captured, frame in
                pendingFrame = frame
                pendingCapture = captured
            }
        }
        .onChange(of: pendingCapture) { _, captured in
            // Apply while the camera cover is still up: the editor stays mounted behind it,
            // so the photo is in place before the dismissal starts.
            guard let captured else { return }
            applyNewPhoto(captured, framed: pendingFrame)
            pendingFrame = nil
            pendingCapture = nil
        }
        .onChange(of: showCamera) { _, showing in
            // When the cover has closed, bump the card's identity once. That forces a fresh
            // render even if the update made behind the cover was dropped — the bug where the
            // photo only appeared after the next touch.
            if !showing { cardNudge += 1 }
        }
        .confirmationDialog("Delete this Forehead?", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("Delete", role: .destructive) {
                if let existing { CustomForeheadStore.shared.delete(existing) }
                Haptics.tap()
                dismiss()
            }
        } message: {
            Text("It will no longer appear in your games.")
        }
        .alert("Couldn't save", isPresented: $saveFailed) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("The photo couldn't be stored on this phone. Free up some space and try again.")
        }
    }

    private var missingHint: String {
        if photo == nil { return "Add a photo" }
        if studioState == .working { return "Removing background…" }
        if trimmedName.isEmpty { return "Add a name" }
        return "Add all 4 clues"
    }

    private var zoomControls: some View {
        VStack(spacing: 8) {
            HStack(spacing: 12) {
                zoomButton(icon: "minus", label: "Zoom out") { stepZoom(-0.25) }
                Slider(value: $zoom, in: CustomForehead.zoomRange)
                    .tint(Theme.pink)
                    .accessibilityLabel("Zoom")
                zoomButton(icon: "plus", label: "Zoom in") { stepZoom(0.25) }
                Text(String(format: "%.1f×", zoom))
                    .font(.system(size: 14, weight: .heavy, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.white.opacity(0.8))
                    .frame(width: 40, alignment: .trailing)
            }
            Text("Pinch to zoom · drag the photo to frame it · drag the line to hide the face")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.5))
                .multilineTextAlignment(.center)
                .frame(maxWidth: .infinity)
        }
        .disabled(photo == nil)
        .opacity(photo == nil ? 0.35 : 1)
    }

    private func zoomButton(icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .black))
                .foregroundStyle(.white)
                .frame(width: 36, height: 36)
                .background(.white.opacity(0.08), in: .circle)
                .overlay(Circle().strokeBorder(.white.opacity(0.14)))
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel(label)
    }

    private func stepZoom(_ delta: Double) {
        let next = min(max((zoom + delta) / 0.25, 4), 12).rounded() * 0.25
        guard next != zoom else { return }
        withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) { zoom = next }
        Haptics.tap()
    }

    private var photoButtons: some View {
        HStack(spacing: 12) {
            PhotosPicker(selection: $pickerItem, matching: .images) {
                pill(title: "Choose Photo", icon: "photo.on.rectangle")
            }
            .buttonStyle(PressableStyle())

            Button {
                Haptics.tap()
                showCamera = true
            } label: {
                pill(title: "Take Photo", icon: "camera")
            }
            .buttonStyle(PressableStyle())
        }
    }

    private var studioToggle: some View {
        HStack(spacing: 14) {
            Image(systemName: "person.and.background.dotted")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(useStudio ? Theme.pink : .white.opacity(0.5))
                .frame(width: 28)
                .symbolEffect(.pulse, isActive: studioState == .working)
            VStack(alignment: .leading, spacing: 2) {
                Text("Studio background")
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(.white)
                Text(studioStatus)
                    .font(.system(size: 12, weight: .medium, design: .rounded))
                    .foregroundStyle(studioState == .failed && useStudio ? Theme.amber : .white.opacity(0.5))
                    .contentTransition(.opacity)
            }
            Spacer(minLength: 8)
            if studioState == .working {
                ProgressView().tint(Theme.pink)
            } else {
                Toggle("Studio background", isOn: $useStudio)
                    .labelsHidden()
                    .tint(Theme.pink)
            }
        }
        .padding(.horizontal, 16)
        .frame(minHeight: 64)
        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
        .animation(.easeInOut(duration: 0.2), value: studioState)
        .onChange(of: useStudio) { _, isOn in
            Haptics.tap()
            if isOn {
                makeStudioPhoto()
            } else {
                studioTask?.cancel()
                studioState = .idle
                if let originalPhoto, photo !== originalPhoto {
                    withAnimation(.easeInOut(duration: 0.3)) { photo = originalPhoto }
                    photoChanged = true
                }
            }
        }
    }

    private var studioStatus: String {
        switch studioState {
        case .working: return "Removing the background…"
        case .failed: return useStudio ? "Couldn't find a person, keeping the original" : "Keeping the original background"
        case .idle: return useStudio ? "Matches the built-in Foreheadz" : "Keeping the original background"
        }
    }

    private func pill(title: String, icon: String) -> some View {
        Label(title, systemImage: icon)
            .font(.system(size: 15, weight: .bold, design: .rounded))
            .foregroundStyle(.white)
            .lineLimit(1)
            .minimumScaleFactor(0.8)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(.white.opacity(0.07), in: .capsule)
            .overlay(Capsule().strokeBorder(.white.opacity(0.14)))
    }

    private var nameField: some View {
        HStack(spacing: 14) {
            Text("Name")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.5))
            Divider().frame(height: 24).overlay(.white.opacity(0.15))
            TextField("Uncle Ray", text: $name)
                .font(.system(size: 18, weight: .semibold, design: .rounded))
                .foregroundStyle(.white)
                .textInputAutocapitalization(.words)
                .autocorrectionDisabled()
                .submitLabel(.next)
                .focused($focused, equals: .name)
                .onSubmit { focused = .clue(0) }
                .onChange(of: name) { _, value in
                    if value.count > 40 { name = String(value.prefix(40)) }
                }
        }
        .padding(.horizontal, 16)
        .frame(height: 56)
        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
    }

    /// Boy / girl choice so the game's wrong answers match the face.
    private var genderField: some View {
        HStack(spacing: 14) {
            Text("Is this a …")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.5))
            Spacer()
            ForEach([("Boy", "male"), ("Girl", "female")], id: \.1) { label, value in
                Button {
                    gender = gender == value ? nil : value
                    Haptics.tap()
                } label: {
                    Text(label)
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .foregroundStyle(gender == value ? Theme.night : .white.opacity(0.7))
                        .padding(.horizontal, 18)
                        .frame(height: 36)
                        .background(gender == value ? Theme.pink : .white.opacity(0.06), in: .capsule)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
        .frame(height: 56)
        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
    }

    private var cluesCard: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("CLUES · HARDEST TO EASIEST")
                .font(.system(size: 11, weight: .bold, design: .rounded))
                .tracking(2)
                .foregroundStyle(.white.opacity(0.45))
                .padding(.horizontal, 16)
                .padding(.top, 14)
                .padding(.bottom, 4)
            ForEach(0..<4, id: \.self) { index in
                HStack(alignment: .firstTextBaseline, spacing: 10) {
                    Text("\(index + 1)")
                        .font(.system(size: 17, weight: .black, design: .rounded))
                        .foregroundStyle(Theme.pink.mix(with: .white, by: 0.35))
                        .frame(width: 18)
                    TextField(Self.clueHints[index], text: $clues[index], axis: .vertical)
                        .font(.system(size: 16, weight: .medium, design: .rounded))
                        .foregroundStyle(.white)
                        .lineLimit(1...3)
                        .submitLabel(index == 3 ? .done : .next)
                        .focused($focused, equals: .clue(index))
                        .onChange(of: clues[index]) { _, value in
                            if value.contains("\n") {
                                clues[index] = value.replacingOccurrences(of: "\n", with: "")
                                focused = index < 3 ? .clue(index + 1) : nil
                            } else if value.count > 70 {
                                clues[index] = String(value.prefix(70))
                            }
                        }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                if index < 3 {
                    Divider().overlay(.white.opacity(0.1)).padding(.leading, 44)
                }
            }
        }
        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
    }

    // MARK: Actions

    private func loadExisting() {
        guard let existing, photo == nil else { return }
        name = existing.name
        clues = (existing.clues + ["", "", "", ""]).prefix(4).map { $0 }
        visible = existing.visibleFraction
        cropOffset = existing.cropOffset
        cropX = existing.cropX
        zoom = existing.zoom
        gender = existing.gender
        photo = CustomForeheadStore.shared.photo(for: existing)
        originalPhoto = photo
        // A saved photo may already have a studio background; replacing it is opt-in.
        useStudio = false
    }

    private func loadPicked(_ item: PhotosPickerItem) async {
        loadingPhoto = true
        defer { loadingPhoto = false; pickerItem = nil }
        guard let data = try? await item.loadTransferable(type: Data.self),
              let image = UIImage(data: data) else { return }
        applyNewPhoto(image)
    }

    private func applyNewPhoto(_ image: UIImage, framed frame: CameraFrame? = nil) {
        let scaled = CustomForehead.downscaled(image)
        studioTask?.cancel()
        studioPhoto = nil
        studioState = .idle
        originalPhoto = scaled
        // Plain assignment on purpose: an animation here let the old frame survive
        // until the next interaction, so the photo appeared only after a drag.
        photo = scaled
        photoChanged = true
        if let frame {
            crop(to: frame, in: scaled)
        } else {
            cropOffset = 0.1
            cropX = 0.5
            zoom = 1
        }
        visible = 0.42
        Haptics.tap()
        if useStudio { makeStudioPhoto() }
    }

    /// Sets zoom and crop so the card shows the region the camera's guide frame covered. The
    /// full photo is kept, so the player can still pinch or drag to reframe. If the frame needs
    /// more zoom than the slider allows, the closest zoom wins and the frame stays on screen.
    private func crop(to frame: CameraFrame, in photo: UIImage) {
        let w = photo.size.width, h = photo.size.height
        let minDim = min(w, h)
        let wanted = 1 / max(frame.fFrac, 0.0001)
        zoom = min(max(wanted, CustomForehead.zoomRange.lowerBound), CustomForehead.zoomRange.upperBound)
        let cardScale = zoom / minDim
        let drawW = w * cardScale, drawH = h * cardScale
        let fx = frame.xFrac * w * cardScale
        let fy = frame.yFrac * h * cardScale
        cropX = clampUnit(drawW > 1 ? fx / (drawW - 1) : 0.5)
        cropOffset = clampUnit(drawH > 1 ? fy / (drawH - 1) : 0.5)
    }

    private func clampUnit(_ value: Double) -> Double {
        min(max(value, 0), 1)
    }

    /// Swaps in the studio-backdrop version, making it on the phone the first time.
    private func makeStudioPhoto() {
        guard let original = originalPhoto else { return }
        if let studioPhoto {
            withAnimation(.easeInOut(duration: 0.3)) { photo = studioPhoto }
            photoChanged = true
            return
        }
        studioTask?.cancel()
        studioState = .working
        studioTask = Task {
            let result = await BackgroundReplacer.studioVersion(of: original)
            guard !Task.isCancelled, originalPhoto === original else { return }
            studioPhoto = result
            studioState = result == nil ? .failed : .idle
            if let result, useStudio {
                withAnimation(.easeInOut(duration: 0.45)) { photo = result }
                photoChanged = true
                Haptics.tap()
            }
        }
    }

    private func save() {
        guard canSave else { return }
        let item = CustomForehead(
            id: existing?.id ?? UUID().uuidString,
            name: trimmedName,
            clues: trimmedClues,
            visibleFraction: visible,
            cropOffset: cropOffset,
            cropX: cropX,
            zoom: zoom,
            gender: gender,
            updatedAt: Date()
        )
        let needsPhoto = existing == nil || photoChanged
        if CustomForeheadStore.shared.save(item, photo: needsPhoto ? photo : nil) {
            Haptics.tap()
            dismiss()
        } else {
            saveFailed = true
        }
    }
}

/// Live preview drawn exactly like the in-game forehead card. Pinch to zoom, drag the photo to
/// frame it, drag the white line to choose how much of the face stays hidden. While framing,
/// a faint ghost of the hidden part shows so the face can be lined up; at rest it is the game look.
private struct GameCardEditor: View {
    let photo: UIImage?
    @Binding var visible: Double
    @Binding var offsetY: Double
    @Binding var offsetX: Double
    @Binding var zoom: Double
    let isLoading: Bool

    @State private var dragMode: DragMode?
    @State private var panStart: CGPoint = .zero
    @State private var maskStart: Double = 0
    @State private var pinchStart: Double?
    @State private var pulse: Bool = false

    private enum DragMode { case mask, pan }

    private var framing: Bool { dragMode == .pan || pinchStart != nil }

    var body: some View {
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 30, style: .continuous)
                .fill(LinearGradient(colors: [Theme.purple, Theme.indigo], startPoint: .topLeading, endPoint: .bottomTrailing))
                .blur(radius: 28)
                .opacity(0.35)

            GeometryReader { geo in
                let side = geo.size.width
                ZStack {
                    Color.white.opacity(0.05)
                    if let photo {
                        let draw = CustomForehead.coverSize(photo.size, side: side, zoom: zoom)
                        let origin = CustomForehead.coverOrigin(drawSize: draw, side: side, x: offsetX, y: offsetY)
                        photoLayer(photo, draw: draw, origin: origin)
                            .opacity(framing ? 0.28 : 0)
                        photoLayer(photo, draw: draw, origin: origin)
                            .mask {
                                LinearGradient(
                                    stops: [
                                        .init(color: .black, location: 0),
                                        .init(color: .black, location: max(0, visible - 0.08)),
                                        .init(color: .clear, location: visible),
                                    ],
                                    startPoint: .top, endPoint: .bottom
                                )
                            }
                        VStack {
                            Spacer()
                            Text("?")
                                .font(Theme.display(64))
                                .foregroundStyle(.white.opacity(0.08))
                            Spacer().frame(height: 18)
                        }
                        .allowsHitTesting(false)
                        maskLine(side: side)
                    } else {
                        placeholder
                    }
                }
                .frame(width: side, height: side)
                .clipShape(.rect(cornerRadius: 30, style: .continuous))
                .overlay {
                    RoundedRectangle(cornerRadius: 30, style: .continuous)
                        .strokeBorder(.white.opacity(0.12), lineWidth: 2)
                }
                .contentShape(.rect)
                // Fresh identity per photo: no stale diffing can leave the new
                // photo unrendered until the next touch.
                .id(photo)
                .gesture(dragGesture(side: side).simultaneously(with: pinchGesture), including: photo == nil ? .subviews : .all)
            }
            .aspectRatio(1, contentMode: .fit)
            .shadow(color: .black.opacity(0.5), radius: 20, y: 10)

            Text("WHO IS IT?")
                .font(.system(size: 12, weight: .heavy, design: .rounded))
                .tracking(1.5)
                .foregroundStyle(.white)
                .padding(.horizontal, 16)
                .padding(.vertical, 7)
                .background(LinearGradient(colors: [Theme.purple, Theme.indigo], startPoint: .leading, endPoint: .trailing), in: .capsule)
                .shadow(color: Theme.purple.opacity(0.6), radius: 10)
                .opacity(pulse ? 1 : 0.6)
                .offset(y: 14)
                .allowsHitTesting(false)
        }
        .aspectRatio(1, contentMode: .fit)
        .padding(.bottom, 14)
        .animation(.easeInOut(duration: 0.2), value: framing)
        .sensoryFeedback(.selection, trigger: dragMode == nil && pinchStart == nil)
        .onAppear {
            withAnimation(.easeInOut(duration: 1).repeatForever(autoreverses: true)) { pulse = true }
        }
    }

    private func photoLayer(_ photo: UIImage, draw: CGSize, origin: CGPoint) -> some View {
        Image(uiImage: photo)
            .resizable()
            .frame(width: draw.width, height: draw.height)
            .position(x: origin.x + draw.width / 2, y: origin.y + draw.height / 2)
            .contrast(1.1)
            .allowsHitTesting(false)
    }

    private var placeholder: some View {
        VStack(spacing: 10) {
            if isLoading {
                ProgressView().tint(Theme.pink).controlSize(.large)
            } else {
                Image("Logo")
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .frame(width: 60, height: 60)
                    .clipShape(.rect(cornerRadius: 14, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(Theme.pink.opacity(0.6), lineWidth: 1.5))
                    .accessibilityHidden(true)
                Text("Choose or take a photo")
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.7))
                Text("Faces looking straight at the camera work best")
                    .font(.system(size: 13, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.4))
            }
        }
    }

    private func maskLine(side: CGFloat) -> some View {
        ZStack {
            Rectangle()
                .fill(.white.opacity(dragMode == .mask ? 1 : 0.7))
                .frame(width: side, height: 2)
                .shadow(color: Theme.pink.opacity(0.8), radius: 6)
            Circle()
                .fill(.white)
                .frame(width: dragMode == .mask ? 30 : 24, height: dragMode == .mask ? 30 : 24)
                .shadow(color: .black.opacity(0.4), radius: 4)
                .overlay(Image(systemName: "arrow.up.and.down").font(.system(size: 11, weight: .black)).foregroundStyle(Theme.night))
        }
        .position(x: side / 2, y: side * visible)
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: dragMode)
        .allowsHitTesting(false)
    }

    private var pinchGesture: some Gesture {
        MagnifyGesture()
            .onChanged { value in
                guard photo != nil else { return }
                if pinchStart == nil { pinchStart = zoom }
                let next = (pinchStart ?? zoom) * value.magnification
                zoom = min(max(next, CustomForehead.zoomRange.lowerBound), CustomForehead.zoomRange.upperBound)
            }
            .onEnded { _ in pinchStart = nil }
    }

    private func dragGesture(side: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 2)
            .onChanged { value in
                guard let photo else { return }
                if dragMode == nil {
                    if pinchStart == nil, abs(value.startLocation.y - side * visible) < 36 {
                        dragMode = .mask
                        maskStart = visible
                    } else {
                        dragMode = .pan
                        panStart = CGPoint(x: offsetX, y: offsetY)
                    }
                }
                switch dragMode {
                case .mask:
                    let next = maskStart + value.translation.height / side
                    visible = min(max(next, CustomForehead.visibleRange.lowerBound), CustomForehead.visibleRange.upperBound)
                case .pan:
                    let draw = CustomForehead.coverSize(photo.size, side: side, zoom: zoom)
                    // Dragging the photo right reveals more of its left side, so the window moves left.
                    let overflowX = draw.width - side
                    if overflowX > 1 {
                        offsetX = min(max(panStart.x - value.translation.width / overflowX, 0), 1)
                    }
                    let overflowY = draw.height - side
                    if overflowY > 1 {
                        offsetY = min(max(panStart.y - value.translation.height / overflowY, 0), 1)
                    }
                case nil:
                    break
                }
            }
            .onEnded { _ in dragMode = nil }
    }
}
