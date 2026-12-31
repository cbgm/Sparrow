import UIKit
import UniformTypeIdentifiers
import UserNotifications

/// Sparrow in the share sheet of Photos, Safari, Files and other apps. It shows nothing of its own: it copies what was
/// shared into the App Group folder Sparrow and the extension share (both .entitlements files), then opens Sparrow,
/// where "Send to" appears (ShareHandoff.swift picks the files up). The files are copied on disk, never loaded into
/// memory, which share extensions have little of. An install without the App Group (a free Apple ID in Sideloadly
/// gets none) hands the items over on the clipboard instead, marked so Sparrow only takes its own. When Sparrow can't be
/// opened from here, a notification opens it with a tap; the items wait until then.
final class ShareViewController: UIViewController {
    /// Also in ShareHandoff.swift.
    private static let shareFolderName = "share"
    private static let textFileName = "text.txt"

    /// Also in the app's Info.plist (CFBundleURLTypes) and iOSApp.swift.
    private static let openURL = URL(string: "sparrow-share://receive")!

    private static let maxItems = 10

    /// Also in ShareHandoff.swift.
    private static let clipboardMarker = "com.cbgm.sparrow.share"

    /// The clipboard holds what it carries in memory: larger shares need the App Group.
    private static let clipboardLimitBytes = 50 * 1024 * 1024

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
            if let folder = Self.freshShareFolder() {
                var texts: [String] = []
                for provider in providers.prefix(Self.maxItems) {
                    if let text = await Self.loadText(provider) {
                        texts.append(text)
                    } else {
                        _ = await Self.copyFile(provider, into: folder)
                    }
                }
                if !texts.isEmpty {
                    try? texts.joined(separator: "\n").write(
                        to: folder.appendingPathComponent(Self.textFileName),
                        atomically: true,
                        encoding: .utf8
                    )
                }
            } else {
                await Self.putOnClipboard(Array(providers.prefix(Self.maxItems)))
            }
            if !(await openSparrow()) {
                await Self.notifyReady()
            }
            extensionContext?.completeRequest(returningItems: nil)
        }
    }

    /// The App Group's share folder, emptied of an earlier share that was never picked up.
    private static func freshShareFolder() -> URL? {
        guard let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: AppGroup.identifier) else {
            return nil
        }
        let folder = container.appendingPathComponent(shareFolderName, isDirectory: true)
        try? FileManager.default.removeItem(at: folder)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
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

    /// Shared text or a web link; nil for a picture, video or file.
    private static func loadText(_ provider: NSItemProvider) async -> String? {
        if [UTType.movie, UTType.image, UTType.data].contains(where: { provider.hasItemConformingToTypeIdentifier($0.identifier) }) {
            return nil
        }
        if provider.hasItemConformingToTypeIdentifier(UTType.url.identifier),
           let url = try? await provider.loadItem(forTypeIdentifier: UTType.url.identifier) as? URL {
            return url.absoluteString
        }
        if provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier),
           let text = try? await provider.loadItem(forTypeIdentifier: UTType.plainText.identifier) as? String {
            return text
        }
        return nil
    }

    /// Copies a picture, video or file into [folder], named so Sparrow knows its type; false when it could not be read.
    private static func copyFile(_ provider: NSItemProvider, into folder: URL) async -> Bool {
        for kind in [UTType.movie, UTType.image, UTType.data] where provider.hasItemConformingToTypeIdentifier(kind.identifier) {
            let identifier = provider.registeredTypeIdentifiers.first { UTType($0)?.conforms(to: kind) == true } ?? kind.identifier
            let copied = await withCheckedContinuation { continuation in
                provider.loadFileRepresentation(forTypeIdentifier: identifier) { url, _ in
                    // The file is only there during this call.
                    guard let url else {
                        continuation.resume(returning: false)
                        return
                    }
                    let fileExtension = url.pathExtension.isEmpty
                        ? (UTType(identifier)?.preferredFilenameExtension ?? "bin")
                        : url.pathExtension
                    let destination = folder.appendingPathComponent("\(UUID().uuidString).\(fileExtension)")
                    continuation.resume(returning: (try? FileManager.default.copyItem(at: url, to: destination)) != nil)
                }
            }
            if copied { return true }
        }
        return false
    }

    /// The marker first, then one item per text or file, each under its type identifier.
    private static func putOnClipboard(_ providers: [NSItemProvider]) async {
        var items: [[String: Any]] = [[clipboardMarker: Data("1".utf8)]]
        var bytes = 0
        for provider in providers {
            if let text = await loadText(provider) {
                items.append([UTType.plainText.identifier: text])
            } else if let file = await loadData(provider), bytes + file.data.count <= clipboardLimitBytes {
                bytes += file.data.count
                items.append([file.identifier: file.data])
            }
        }
        UIPasteboard.general.setItems(
            items,
            options: [.localOnly: true, .expirationDate: Date().addingTimeInterval(clipboardLifetimeSeconds)]
        )
    }

    private static let clipboardLifetimeSeconds: TimeInterval = 300

    /// A picture, video or file read into memory, with its type identifier.
    private static func loadData(_ provider: NSItemProvider) async -> (identifier: String, data: Data)? {
        for kind in [UTType.movie, UTType.image, UTType.data] where provider.hasItemConformingToTypeIdentifier(kind.identifier) {
            let identifier = provider.registeredTypeIdentifiers.first { UTType($0)?.conforms(to: kind) == true } ?? kind.identifier
            let data: Data? = await withCheckedContinuation { continuation in
                provider.loadFileRepresentation(forTypeIdentifier: identifier) { url, _ in
                    continuation.resume(returning: url.flatMap { try? Data(contentsOf: $0) })
                }
            }
            if let data { return (identifier: identifier, data: data) }
        }
        return nil
    }

    private static func notifyReady() async {
        let content = UNMutableNotificationContent()
        content.title = String(localized: "share_ready_title")
        content.body = String(localized: "share_ready_text")
        let request = UNNotificationRequest(identifier: "share-ready", content: content, trigger: nil)
        try? await UNUserNotificationCenter.current().add(request)
    }
}

enum AppGroup {
    static let declared = "group.com.cbgm.sparrow"

    static var identifier: String { provisioned.first ?? declared }

    static let provisioned: [String] = {
        guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
              let data = try? Data(contentsOf: url),
              let text = String(data: data, encoding: .isoLatin1),
              let start = text.range(of: "<?xml"),
              let end = text.range(of: "</plist>"),
              let plist = try? PropertyListSerialization.propertyList(
                  from: Data(text[start.lowerBound..<end.upperBound].utf8),
                  format: nil
              ) as? [String: Any],
              let entitlements = plist["Entitlements"] as? [String: Any]
        else { return [] }
        return entitlements["com.apple.security.application-groups"] as? [String] ?? []
    }()
}
