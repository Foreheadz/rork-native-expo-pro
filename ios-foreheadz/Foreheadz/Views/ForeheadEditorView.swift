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
    @State private var pickerItem: PhotosPickerItem?
    @State private var showCamera: Bool = false
    @State private var confirmDelete: Bool = false
    @State private var saveFailed: Bool = false
    @State private var loadingPhoto: Bool = false
    @FocusState private var focused: Field?

    private enum Field: Hashable { case name, clue(Int) }

    private static let clueHints = [
        "Hardest: a deep-cut fact",
        "A bit easier",
        "Easier still",
        "Easiest: a dead giveaway",
    ]

    private var trimmedName: String { name.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var trimmedClues: [String] { clues.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) } }
    private var canSave: Bool { photo != nil && !trimmedName.isEmpty && trimmedClues.allSatisfy { !$0.isEmpty } }

    var body: some View {
        NavigationStack {
            ZStack {
                LinearGradient(colors: [Theme.indigoNight, Theme.night], startPoint: .top, endPoint: .bottom)
                    .ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        CropPreview(photo: photo, visible: $visible, offset: $cropOffset, isLoading: loadingPhoto)
                        photoButtons
                        nameField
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
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 110)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity)
                }
                .scrollDismissesKeyboard(.interactively)
            }
            .safeAreaInset(edge: .bottom) {
                Button {
                    save()
                } label: {
                    Text(canSave ? "Save Forehead" : missingHint)
                }
                .buttonStyle(canSave ? ArcadeButtonStyle.arcadePink : ArcadeButtonStyle.arcadeDisabled)
                .disabled(!canSave)
                .padding(.horizontal, 20)
                .padding(.bottom, 8)
                .frame(maxWidth: 560)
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
            CameraCaptureView { captured in
                applyNewPhoto(captured)
            }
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
        if trimmedName.isEmpty { return "Add a name" }
        return "Add all 4 clues"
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
        photo = CustomForeheadStore.shared.photo(for: existing)
    }

    private func loadPicked(_ item: PhotosPickerItem) async {
        loadingPhoto = true
        defer { loadingPhoto = false; pickerItem = nil }
        guard let data = try? await item.loadTransferable(type: Data.self),
              let image = UIImage(data: data) else { return }
        applyNewPhoto(image)
    }

    private func applyNewPhoto(_ image: UIImage) {
        withAnimation(.spring(response: 0.4, dampingFraction: 0.8)) {
            photo = CustomForehead.downscaled(image)
            photoChanged = true
            cropOffset = 0.1
            visible = 0.42
        }
        Haptics.tap()
    }

    private func save() {
        guard canSave else { return }
        let item = CustomForehead(
            id: existing?.id ?? UUID().uuidString,
            name: trimmedName,
            clues: trimmedClues,
            visibleFraction: visible,
            cropOffset: cropOffset,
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

/// Square preview of the forehead card. Drag the photo up or down to frame it; drag the
/// white line to choose how much of the face stays hidden.
private struct CropPreview: View {
    let photo: UIImage?
    @Binding var visible: Double
    @Binding var offset: Double
    let isLoading: Bool

    @State private var dragMode: DragMode?
    @State private var startValue: Double = 0

    private enum DragMode { case mask, pan }

    var body: some View {
        GeometryReader { geo in
            let side = geo.size.width
            ZStack(alignment: .topLeading) {
                Color.white.opacity(0.05)
                if let photo {
                    let draw = drawSize(photo.size, side: side)
                    Image(uiImage: photo)
                        .resizable()
                        .frame(width: draw.width, height: draw.height)
                        .offset(x: (side - draw.width) / 2, y: (side - draw.height) * offset)

                    // Everything below the line is what the game hides.
                    LinearGradient(
                        stops: [
                            .init(color: .clear, location: 0),
                            .init(color: .clear, location: max(0, visible - 0.08)),
                            .init(color: Theme.night.opacity(0.88), location: visible),
                            .init(color: Theme.night.opacity(0.88), location: 1),
                        ],
                        startPoint: .top, endPoint: .bottom
                    )
                    .allowsHitTesting(false)

                    maskLine(side: side)

                    Text("Drag the line to hide the face · drag the photo to frame it")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.75))
                        .multilineTextAlignment(.center)
                        .frame(width: side - 32)
                        .position(x: side / 2, y: side - 24)
                        .allowsHitTesting(false)
                } else {
                    VStack(spacing: 10) {
                        if isLoading {
                            ProgressView().tint(Theme.pink).controlSize(.large)
                        } else {
                            Image(systemName: "person.crop.square.badge.camera")
                                .font(.system(size: 54))
                                .foregroundStyle(Theme.pink.opacity(0.7))
                            Text("Choose or take a photo")
                                .font(.system(size: 16, weight: .bold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.7))
                            Text("Faces looking straight at the camera work best")
                                .font(.system(size: 13, weight: .medium, design: .rounded))
                                .foregroundStyle(.white.opacity(0.4))
                        }
                    }
                    .frame(width: side, height: side)
                }
            }
            .frame(width: side, height: side)
            .clipShape(.rect(cornerRadius: 24, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(.white.opacity(0.14), lineWidth: 1.5))
            .contentShape(.rect)
            .highPriorityGesture(dragGesture(side: side), including: photo == nil ? .subviews : .all)
        }
        .aspectRatio(1, contentMode: .fit)
        .sensoryFeedback(.selection, trigger: dragMode == nil)
    }

    private func maskLine(side: CGFloat) -> some View {
        let y = side * visible
        return ZStack {
            Rectangle()
                .fill(.white)
                .frame(width: side, height: 2.5)
                .shadow(color: Theme.pink.opacity(0.8), radius: 6)
            Circle()
                .fill(.white)
                .frame(width: dragMode == .mask ? 30 : 24, height: dragMode == .mask ? 30 : 24)
                .shadow(color: .black.opacity(0.4), radius: 4)
                .overlay(Image(systemName: "arrow.up.and.down").font(.system(size: 11, weight: .black)).foregroundStyle(Theme.night))
        }
        .position(x: side / 2, y: y)
        .animation(.spring(response: 0.25, dampingFraction: 0.7), value: dragMode)
        .allowsHitTesting(false)
    }

    private func drawSize(_ size: CGSize, side: CGFloat) -> CGSize {
        guard size.width > 0, size.height > 0 else { return CGSize(width: side, height: side) }
        let scale = side / min(size.width, size.height)
        return CGSize(width: size.width * scale, height: size.height * scale)
    }

    private func dragGesture(side: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 2)
            .onChanged { value in
                if dragMode == nil {
                    let lineY = side * visible
                    if abs(value.startLocation.y - lineY) < 36 {
                        dragMode = .mask
                        startValue = visible
                    } else {
                        dragMode = .pan
                        startValue = offset
                    }
                }
                switch dragMode {
                case .mask:
                    let next = startValue + value.translation.height / side
                    visible = min(max(next, CustomForehead.visibleRange.lowerBound), CustomForehead.visibleRange.upperBound)
                case .pan:
                    guard let photo else { return }
                    let overflow = drawSize(photo.size, side: side).height - side
                    guard overflow > 1 else { return }
                    // Dragging the photo down reveals more of its top, so the window moves up.
                    let next = startValue - value.translation.height / overflow
                    offset = min(max(next, 0), 1)
                case nil:
                    break
                }
            }
            .onEnded { _ in dragMode = nil }
    }
}
