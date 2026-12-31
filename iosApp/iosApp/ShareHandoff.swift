import Foundation
import Shared

/// Picks up what the share extension (ShareExtension/ShareViewController.swift) left in the App Group folder, or a file
/// another app opened in Sparrow, and hands it to the shared code, which opens "Send to". The files are moved to the
/// app's temporary folder first; the shared code deletes them once they are copied.
enum ShareHandoff {
    /// Also in ShareViewController.swift and in both .entitlements files.
    private static let appGroup = "group.com.cbgm.sparrow"

    /// Also in ShareViewController.swift.
    private static let shareFolderName = "share"
    private static let textFileName = "text.txt"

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

    /// Reads the App Group folder off the main thread, so a slow disk never holds up the screen. [expectingItems]:
    /// Sparrow was opened by the share extension, so finding nothing is a failure to report.
    static func receive(expectingItems: Bool = false) {
        if expectingItems { expecting = true }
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
                    if expected, !justHandedOver, let missing {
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
        guard let container = manager.containerURL(forSecurityApplicationGroupIdentifier: appGroup) else {
            return ("", [], "no App Group container (was the App Group registered when installing?)")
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
