import Shared
import SwiftUI
import UIKit

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController(
            phoneSignIn: FirebaseSdkPhoneSignIn.shared,
            textEmbedding: MediaPipeTextEmbedding.shared
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

/// Counts how often the screens were built; a new count builds them anew. A restore reloads Sparrow inside the running
/// app this way (AppReload.kt), because iOS lets no app start itself again.
final class AppScreens: ObservableObject {
    static let shared = AppScreens()

    @Published private(set) var generation = 0

    private init() {
        AppReloadKt.setScreenRebuild { [weak self] in
            self?.generation += 1
        }
    }
}

struct ContentView: View {
    @ObservedObject private var screens = AppScreens.shared

    var body: some View {
        ComposeView()
            .id(screens.generation)
            .ignoresSafeArea()
    }
}