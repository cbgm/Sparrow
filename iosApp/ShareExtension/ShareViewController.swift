import UIKit
import UniformTypeIdentifiers
import UserNotifications

/// Sparrow in the share sheet of Photos, Safari, Files and other apps. It shows nothing of its own: it takes what was
/// shared and opens Sparrow, where "Send to" appears. Without a paid Apple account there is no App Group, so the items go
/// through a named pasteboard that only apps of the same developer can read (ShareHandoff.swift picks them up). When
/// Sparrow can't be opened from here, a notification opens it with a tap.
final class ShareViewController: UIViewController {
    /// Also in ShareHandoff.swift.
    private static let pasteboardName = UIPasteboard.Name("com.cbgm.sparrow.share")

    /// Also in the app's Info.plist (CFBundleURLTypes) and iOSApp.swift.
    private static let openURL = URL(string: "sparrow-share://receive")!

    /// Share extensions get little memory (about 120 MB) and every file is held twice, once here and once on the
    /// pasteboard: larger files, and files past the total, are left out.
    private static let maxFileBytes = 30 * 1024 * 1024
    private static let maxTotalBytes = 40 * 1024 * 1024

    /// Long enough to open Sparrow from the notification when it could not be opened directly.
    private static let pickupWaitSeconds: TimeInterval = 60
    private static let maxItems = 10

    private var started = false

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .clear
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard !started else { return }
        started = true
        let providers = (extensionContext?.inputItems as? [NSExtensionItem] ?? []).flatMap { $0.attachments ?? [] }
        Task {
            var items: [[String: Any]] = []
            var totalBytes = 0
            for provider in providers.prefix(Self.maxItems) {
                guard let item = await Self.load(provider) else { continue }
                let bytes = (item.values.first as? Data)?.count ?? 0
                guard totalBytes + bytes <= Self.maxTotalBytes else { continue }
                totalBytes += bytes
                items.append(item)
            }
            guard !items.isEmpty else {
                extensionContext?.completeRequest(returningItems: nil)
                return
            }
            let pasteboard = UIPasteboard(name: Self.pasteboardName, create: true)
            pasteboard?.items = items
            if !(await openSparrow()) {
                await Self.notifyReady()
            }
            // A named pasteboard lives only as long as the process that made it: the extension stays until Sparrow
            // has taken the items (ShareHandoff empties the pasteboard) or the wait runs out.
            if let pasteboard {
                await Self.waitForPickup(pasteboard)
            }
            extensionContext?.completeRequest(returningItems: nil)
        }
    }

    private static func waitForPickup(_ pasteboard: UIPasteboard) async {
        let deadline = Date().addingTimeInterval(Self.pickupWaitSeconds)
        while pasteboard.numberOfItems > 0 && Date() < deadline {
            try? await Task.sleep(nanoseconds: 200_000_000)
        }
    }

    /// Opens Sparrow through the extension's UIApplication; extensions have no direct way to open an app.
    /// UIApplication.shared and open aren't available to extensions at compile time, so they are reached by name: the
    /// shared application first, else the one up the responder chain.
    private func openSparrow() async -> Bool {
        typealias Open = @convention(c) (AnyObject, Selector, NSURL, NSDictionary, (@convention(block) (Bool) -> Void)?) -> Void
        let selector = NSSelectorFromString("openURL:options:completionHandler:")
        guard let application = sharedApplication() ?? applicationInResponderChain(),
              application.responds(to: selector),
              let method = application.method(for: selector)
        else { return false }
        let open = unsafeBitCast(method, to: Open.self)
        return await withCheckedContinuation { continuation in
            open(application, selector, Self.openURL as NSURL, NSDictionary()) { opened in
                continuation.resume(returning: opened)
            }
        }
    }

    private func sharedApplication() -> NSObject? {
        guard let applicationClass = NSClassFromString("UIApplication") as? NSObject.Type else { return nil }
        let selector = NSSelectorFromString("sharedApplication")
        guard applicationClass.responds(to: selector) else { return nil }
        return applicationClass.perform(selector)?.takeUnretainedValue() as? NSObject
    }

    private func applicationInResponderChain() -> NSObject? {
        guard let applicationClass = NSClassFromString("UIApplication") else { return nil }
        var responder: UIResponder? = self
        while let current = responder {
            if current.isKind(of: applicationClass) { return current }
            responder = current.next
        }
        return nil
    }

    /// A picture, video or file as its data under its type, or shared text or a web link as text.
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
        if provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier),
           let text = try? await provider.loadItem(forTypeIdentifier: UTType.plainText.identifier) as? String {
            return [UTType.utf8PlainText.identifier: text]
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
