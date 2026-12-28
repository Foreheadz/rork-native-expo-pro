import SwiftUI
import LinkPresentation
import UniformTypeIdentifiers

/// The player's own Foreheadz: the mix-in toggle, a grid of their faces and an add button.
struct MyForeheadzView: View {
    @State private var store = CustomForeheadStore.shared
    @State private var editing: EditorTarget?
    @State private var sharePackage: SharePackage?
    @State private var importing = false

    private let columns = [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)]
    private let borders: [Color] = [Theme.pink, Theme.amber, Theme.purple]

    var body: some View {
        ZStack {
            GameBackground()
            ScrollView {
                VStack(spacing: 18) {
                    Text("MY FOREHEADZ")
                        .font(Theme.display(32))
                        .tracking(2)
                        .foregroundStyle(Theme.titleGradient)
                        .shadow(color: Theme.pink.opacity(0.7), radius: 18)
                        .minimumScaleFactor(0.7)
                        .lineLimit(1)

                    toggleCard

                    if store.items.isEmpty {
                        emptyState
                    } else {
                        Text("Tap a Forehead to share it with friends via Messages or AirDrop")
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(.white.opacity(0.5))
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: .infinity)
                            .padding(.horizontal, 12)
                        LazyVGrid(columns: columns, spacing: 14) {
                            ForEach(Array(store.items.enumerated()), id: \.element.id) { index, item in
                                Button {
                                    Haptics.tap()
                                    shareForehead(item)
                                } label: {
                                    CustomForeheadTile(item: item, border: borders[index % borders.count])
                                }
                                .buttonStyle(PressableStyle())
                                .contextMenu {
                                    Button("Edit", systemImage: "pencil") { editing = EditorTarget(item: item) }
                                    Button("Share", systemImage: "square.and.arrow.up") {
                                        shareForehead(item)
                                    }
                                    Button("Delete", systemImage: "trash", role: .destructive) {
                                        withAnimation(.snappy) { store.delete(item) }
                                    }
                                }
                            }
                        }
                    }
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 110)
                .frame(maxWidth: 560)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .safeAreaInset(edge: .bottom) {
            Button {
                Haptics.tap()
                editing = EditorTarget(item: nil)
            } label: {
                Label("Add a Forehead", systemImage: "plus")
            }
            .buttonStyle(ArcadeButtonStyle.arcadePink)
            .padding(.horizontal, 22)
            .padding(.bottom, 10)
            .frame(maxWidth: 520)
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    Haptics.tap()
                    importing = true
                } label: {
                    Label("Import a forehead", systemImage: "square.and.arrow.down")
                }
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [ForeheadShare.contentType, .data]) { result in
            switch result {
            case let .success(url):
                ShareInbox.shared.receive(url)
            case .failure:
                ShareInbox.shared.showError("Couldn't open that file")
            }
        }
        .sheet(item: $editing) { target in
            ForeheadEditorView(existing: target.item)
        }
        .sheet(item: $sharePackage) { package in
            ShareSheet(package: package)
        }
    }

    /// Packages the face (photo, name, clues) into one file and opens the share sheet.
    private func shareForehead(_ item: CustomForehead) {
        Task { @MainActor in
            guard let photo = store.photo(for: item),
                  let url = ForeheadShare.file(for: item, photo: photo) else { return }
            // The same masked card the game draws; the logo only if it can't be made.
            let picture = ForeheadShare.card(for: item, photo: photo) ?? UIImage(named: "Logo")
            sharePackage = SharePackage(url: url, name: item.name, picture: picture)
        }
    }

    private var toggleCard: some View {
        Toggle(isOn: $store.mixIn) {
            VStack(alignment: .leading, spacing: 3) {
                Text("Mix my Foreheadz into games")
                    .font(.system(size: 17, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                Text("Up to \(CustomForeheadStore.maxPerGame) of yours appear in each Single Player or Head to Head game")
                    .font(.system(size: 13, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.55))
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .tint(Theme.emerald)
        .padding(16)
        .background(.white.opacity(0.06), in: .rect(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(.white.opacity(0.12)))
        .sensoryFeedback(.selection, trigger: store.mixIn)
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            Image("Logo")
                .resizable()
                .aspectRatio(contentMode: .fill)
                .frame(width: 56, height: 56)
                .clipShape(.rect(cornerRadius: 13, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).strokeBorder(Theme.pink.opacity(0.6), lineWidth: 1.5))
                .shadow(color: Theme.pink.opacity(0.5), radius: 14)
                .accessibilityHidden(true)
            Text("Put your people in the game")
                .font(.system(size: 19, weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
            Text("Snap a friend, the family dog or your boss, add four clues, and they'll pop up in your games.")
                .font(.system(size: 14, weight: .medium, design: .rounded))
                .foregroundStyle(.white.opacity(0.5))
                .multilineTextAlignment(.center)
        }
        .padding(.top, 50)
        .padding(.horizontal, 20)
    }
}

/// Wraps the editor's target so a sheet can open for "new" (nil) as well as an existing face.
private struct EditorTarget: Identifiable {
    let id = UUID()
    let item: CustomForehead?
}

/// A packaged forehead ready for the share sheet.
private struct SharePackage: Identifiable {
    let id = UUID()
    let url: URL
    let name: String
    let picture: UIImage?
}

/// The standard iOS share sheet, pointed at the share file.
private struct ShareSheet: UIViewControllerRepresentable {
    let package: SharePackage

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [ForeheadShareItem(package: package)], applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

/// Shares the file while heading the share sheet with just the name and the forehead
/// picture (no file type or size line).
private final class ForeheadShareItem: NSObject, UIActivityItemSource {
    private let package: SharePackage

    init(package: SharePackage) {
        self.package = package
    }

    func activityViewControllerPlaceholderItem(_ controller: UIActivityViewController) -> Any {
        package.url
    }

    func activityViewController(_ controller: UIActivityViewController, itemForActivityType type: UIActivity.ActivityType?) -> Any? {
        package.url
    }

    func activityViewController(_ controller: UIActivityViewController, subjectForActivityType type: UIActivity.ActivityType?) -> String {
        package.name
    }

    func activityViewControllerLinkMetadata(_ controller: UIActivityViewController) -> LPLinkMetadata? {
        let metadata = LPLinkMetadata()
        metadata.title = package.name
        if let picture = package.picture {
            metadata.iconProvider = NSItemProvider(object: picture)
            metadata.imageProvider = NSItemProvider(object: picture)
        }
        return metadata
    }
}

/// One face in the grid, drawn like the card in a game: square crop with the face's own framing,
/// the mask hiding everything below the line, a "?" in the dark zone, the name at the bottom.
private struct CustomForeheadTile: View {
    let item: CustomForehead
    let border: Color
    @State private var card: UIImage?

    var body: some View {
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(LinearGradient(colors: [Theme.purple, Theme.indigo], startPoint: .topLeading, endPoint: .bottomTrailing))
                .blur(radius: 18)
                .opacity(0.35)

            if let card {
                Image(uiImage: card)
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .mask(alignment: .top) {
                        LinearGradient(
                            stops: [
                                .init(color: .black, location: 0),
                                .init(color: .black, location: max(0, item.visibleFraction - 0.08)),
                                .init(color: .clear, location: item.visibleFraction),
                            ],
                            startPoint: .top, endPoint: .bottom
                        )
                    }
                    .allowsHitTesting(false)
            } else {
                ProgressView().tint(border)
            }

            VStack(spacing: 0) {
                Spacer()
                Text("?")
                    .font(Theme.display(34))
                    .foregroundStyle(.white.opacity(0.08))
                Text(item.name)
                    .font(.system(size: 16, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .shadow(color: .black.opacity(0.7), radius: 4)
                    .padding(.horizontal, 8)
                    .padding(.bottom, 10)
            }
            .allowsHitTesting(false)
        }
        .aspectRatio(1, contentMode: .fit)
        .clipShape(.rect(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(border, lineWidth: 2.5))
        .shadow(color: border.opacity(0.45), radius: 12)
        .task(id: item.updatedAt) {
            let store = CustomForeheadStore.shared
            guard let photo = store.photo(for: item) else { return }
            card = await Task.detached(priority: .utility) {
                CustomForehead.renderSquare(photo, offset: item.cropOffset, x: item.cropX, zoom: item.zoom, side: 480)
            }.value
        }
    }
}

extension ButtonStyle where Self == ArcadeButtonStyle {
    static var arcadePink: ArcadeButtonStyle {
        ArcadeButtonStyle(top: Color(hex: 0xFF3D8B), bottom: Theme.pink, lip: Color(hex: 0x9D0043), glow: Theme.pink)
    }
}
