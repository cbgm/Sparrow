import Foundation
import Shared
import UIKit
import UniformTypeIdentifiers

/// Picks up what the share extension (ShareExtension/ShareViewController.swift) left on the named pasteboard, or a file
/// another app opened in Sparrow, and hands it to the shared code, which opens "Send to". The files are written to the
/// app's temporary folder first; the shared code deletes them once they are copied.
enum ShareHandoff {
    /// Also in ShareViewController.swift.
    private static let pasteboardName = UIPasteboard.Name("com.cbgm.sparrow.share")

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

    /// Reads the pasteboard off the main thread: reading another process's pasteboard can block. The pasteboard is
    /// emptied right after it is read: that tells the waiting share extension it may end (a named pasteboard ends with
    /// the process that made it), and a failed pickup never repeats.
    static func receive() {
        guard !receiving else { return }
        receiving = true
        DispatchQueue.global(qos: .userInitiated).async {
            let (text, files) = takeSharedItems()
            DispatchQueue.main.async {
                receiving = false
                guard !text.isEmpty || !files.isEmpty else { return }
                _ = IosDependencyInjectionKt.handleSharedContent(text: text, urls: files)
            }
        }
    }

    private static func takeSharedItems() -> (String, [String]) {
        guard let pasteboard = UIPasteboard(name: pasteboardName, create: false), pasteboard.numberOfItems > 0 else {
            return ("", [])
        }
        // Raw data per item: reading `items` turns pictures into UIImage, which loses the original file.
        var entries: [(type: String, data: Data)] = []
        for index in 0..<pasteboard.numberOfItems {
            let itemSet = IndexSet(integer: index)
            guard let type = pasteboard.types(forItemSet: itemSet)?.first?.first,
                  let data = pasteboard.data(forPasteboardType: type, inItemSet: itemSet)?.first
            else { continue }
            entries.append((type, data))
        }
        pasteboard.items = []
        let folder = folder
        var texts: [String] = []
        var files: [String] = []
        for (type, data) in entries {
            if UTType(type)?.conforms(to: .text) == true {
                if let text = String(data: data, encoding: .utf8) {
                    texts.append(text)
                }
            } else {
                let fileExtension = UTType(type)?.preferredFilenameExtension ?? "bin"
                let file = folder.appendingPathComponent("\(UUID().uuidString).\(fileExtension)")
                if (try? data.write(to: file, options: .completeFileProtection)) != nil {
                    files.append(file.absoluteString)
                }
            }
        }
        return (texts.joined(separator: "\n"), files)
    }
}
