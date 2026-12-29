import Social
import UIKit
import UniformTypeIdentifiers
import UserNotifications

/// Sparrow in the share sheet of Photos, Safari, Files and other apps. Without a paid Apple account there is no App
/// Group, so this extension cannot write into the app's storage. It puts what was shared on a named pasteboard instead,
/// which only apps of the same developer can read; Sparrow picks it up the next time it opens (ShareHandoff.swift), and
/// a notification opens it with a tap.
final class ShareViewController: SLComposeServiceViewController {
    /// Also in ShareHandoff.swift.
    private static let pasteboardName = UIPasteboard.Name("com.cbgm.sparrow.share")

    /// Share extensions get little memory: larger files are left out.
    private static let maxFileBytes = 60 * 1024 * 1024
    private static let maxItems = 10

    override func isContentValid() -> Bool { true }

    override func configurationItems() -> [Any]! { [] }

    override func didSelectPost() {
        let providers = (extensionContext?.inputItems as? [NSExtensionItem] ?? []).flatMap { $0.attachments ?? [] }
        let text = contentText?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        Task {
            var items: [[String: Any]] = []
            for provider in providers.prefix(Self.maxItems) {
                if let item = await Self.load(provider) {
                    items.append(item)
                }
            }
            if !text.isEmpty {
                items.append([UTType.utf8PlainText.identifier: text])
            }
            if !items.isEmpty {
                UIPasteboard(name: Self.pasteboardName, create: true)?.items = items
                await Self.notifyReady()
            }
            extensionContext?.completeRequest(returningItems: nil)
        }
    }

    /// A picture, video or file as its data under its type, or a shared web link as text.
    private static func load(_ provider: NSItemProvider) async -> [String: Any]? {
        for kind in [UTType.movie, UTType.image, UTType.data] where provider.hasItemConformingToTypeIdentifier(kind.identifier) {
            let identifier = provider.registeredTypeIdentifiers.first { UTType($0)?.conforms(to: kind) == true } ?? kind.identifier
            if let data = await loadData(provider, identifier) {
                return [identifier: data]
            }
        }
        if provider.hasItemConformingToTypeIdentifier(UTType.url.identifier),
           let url = try? await provider.loadItem(forTypeIdentifier: UTType.url.identifier) as? URL {
            return [UTType.utf8PlainText.identifier: url.absoluteString]
        }
        return nil
    }

    private static func loadData(_ provider: NSItemProvider, _ identifier: String) async -> Data? {
        await withCheckedContinuation { continuation in
            provider.loadFileRepresentation(forTypeIdentifier: identifier) { url, _ in
                // The file is only there during this call.
                guard let url,
                      let size = try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize,
                      size <= Self.maxFileBytes
                else {
                    continuation.resume(returning: nil)
                    return
                }
                continuation.resume(returning: try? Data(contentsOf: url))
            }
        }
    }

    private static func notifyReady() async {
        let content = UNMutableNotificationContent()
        content.title = String(localized: "share_ready_title")
        content.body = String(localized: "share_ready_text")
        let request = UNNotificationRequest(identifier: "share-ready", content: content, trigger: nil)
        try? await UNUserNotificationCenter.current().add(request)
    }
}
