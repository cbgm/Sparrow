import Foundation
import Shared
import UIKit
import UniformTypeIdentifiers

/// Picks up what the share extension (ShareExtension/ShareViewController.swift) left in the App Group folder or, in an
/// install without the App Group, on the clipboard, or a file another app opened in Sparrow, and hands it to the shared code, which opens "Send to". The files are moved to the
/// app's temporary folder first; the shared code deletes them once they are copied.
enum ShareHandoff {
    /// Also in ShareViewController.swift.
    private static let shareFolderName = "share"
    private static let textFileName = "text.txt"
    private static let clipboardMarker = "com.cbgm.sparrow.share"

    private static var folder: URL {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("sparrow-shared", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }

    /// "Open in Sparrow" (Info.plist: CFBundleDocumentTypes). With LSSupportsOpeningDocumentsInPlace the file stays in the
    /// other app's storage and is readable only through this URL's access grant, which its address alone doesn't carry:
    /// it is copied here while the grant is held.
    static func receiveOpened(_ url: URL) {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        let copy = folder.appendingPathComponent("\(UUID().uuidString).\(url.pathExtension.isEmpty ? "bin" : url.pathExtension)")
        var copied = false
        NSFileCoordinator().coordinate(readingItemAt: url, options: .withoutChanges, error: nil) { readable in
            copied = (try? FileManager.default.copyItem(at: readable, to: copy)) != nil
        }
        // Without opening in place, iOS put its own copy into Documents/Inbox: only this copy is needed now.
        if url.path.contains("/Documents/Inbox/") {
            try? FileManager.default.removeItem(at: url)
        }
        guard copied else { return }
        _ = IosDependencyInjectionKt.handleOpenedFile(url: copy.absoluteString)
    }

    /// Only one pickup at a time: launching, coming to the front and the extension's link can all ask at once.
    private static var receiving = false

    /// Sparrow was opened by the share extension: finding nothing then is a failure to report.
    private static var expecting = false

    /// When the last pickup handed something over; another pickup right after it finds the folder emptied.
    private static var lastHandedOver: Date?

    /// iOS only lets the app read the clipboard once it is in front, which the extension's link can arrive before:
    /// an expected share that is not there yet is looked for again a few times before it counts as missing.
    private static var retriesLeft = 0
    private static let retries = 4
    private static let retryDelaySeconds = 0.5

    /// Reads the App Group folder off the main thread, so a slow disk never holds up the screen. [expectingItems]:
    /// Sparrow was opened by the share extension, so finding nothing is a failure to report.
    static func receive(expectingItems: Bool = false) {
        if expectingItems {
            expecting = true
            retriesLeft = retries
        }
        guard !receiving else { return }
        receiving = true
        DispatchQueue.global(qos: .userInitiated).async {
            let (text, files, missing) = takeSharedItems()
            DispatchQueue.main.async {
                receiving = false
                let expected = expecting
                expecting = false
                guard !text.isEmpty || !files.isEmpty else {
                    let justHandedOver = lastHandedOver.map { Date().timeIntervalSince($0) < 10 } ?? false
                    guard expected, !justHandedOver, let missing else { return }
                    if retriesLeft > 0 {
                        retriesLeft -= 1
                        expecting = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + retryDelaySeconds) { receive() }
                    } else {
                        IosDependencyInjectionKt.reportSharedContentMissing(reason: missing)
                    }
                    return
                }
                lastHandedOver = Date()
                _ = IosDependencyInjectionKt.handleSharedContent(text: text, urls: files)
            }
        }
    }

    /// The text, the files, and why nothing was found when that is the case. The share folder is emptied right away, so
    /// a failed pickup never repeats.
    private static func takeSharedItems() -> (String, [String], String?) {
        let manager = FileManager.default
        guard let container = manager.containerURL(forSecurityApplicationGroupIdentifier: AppGroup.identifier) else {
            return takeClipboardItems()
        }
        let shareFolder = container.appendingPathComponent(shareFolderName, isDirectory: true)
        let entries = (try? manager.contentsOfDirectory(at: shareFolder, includingPropertiesForKeys: nil)) ?? []
        guard !entries.isEmpty else {
            return ("", [], "the share folder is empty")
        }
        let folder = folder
        var text = ""
        var files: [String] = []
        for entry in entries {
            if entry.lastPathComponent == textFileName {
                text = (try? String(contentsOf: entry, encoding: .utf8)) ?? ""
                continue
            }
            let file = folder.appendingPathComponent(entry.lastPathComponent)
            if (try? manager.moveItem(at: entry, to: file)) != nil {
                files.append(file.absoluteString)
            }
        }
        try? manager.removeItem(at: shareFolder)
        let missing = text.isEmpty && files.isEmpty ? "\(entries.count) items could not be moved" : nil
        return (text, files, missing)
    }
}

extension ShareHandoff {
    /// Only a clipboard the extension marked is read, so nothing the user copied elsewhere is taken; it is emptied after.
    fileprivate static func takeClipboardItems() -> (String, [String], String?) {
        let pasteboard = UIPasteboard.general
        guard pasteboard.contains(pasteboardTypes: [clipboardMarker]) else {
            return ("", [], "no App Group and nothing shared on the clipboard")
        }
        let items = pasteboard.items
        pasteboard.items = []
        var texts: [String] = []
        var files: [String] = []
        for item in items {
            for (identifier, value) in item where identifier != clipboardMarker {
                if let text = value as? String {
                    texts.append(text)
                } else if let content = fileData(value, identifier: identifier) {
                    let file = folder.appendingPathComponent("\(UUID().uuidString).\(content.fileExtension)")
                    if (try? content.data.write(to: file)) != nil { files.append(file.absoluteString) }
                }
            }
        }
        let text = texts.joined(separator: "\n")
        let missing = text.isEmpty && files.isEmpty ? "the clipboard held \(items.count) items Sparrow could not read" : nil
        return (text, files, missing)
    }

    /// iOS gives pictures back as images rather than their bytes: those are written as PNG.
    private static func fileData(_ value: Any, identifier: String) -> (data: Data, fileExtension: String)? {
        if let data = value as? Data {
            return (data, UTType(identifier)?.preferredFilenameExtension ?? "bin")
        }
        if let png = (value as? UIImage)?.pngData() {
            return (png, "png")
        }
        return nil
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
