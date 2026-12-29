import Foundation
import Shared
import UIKit
import UniformTypeIdentifiers

/// Picks up what the share extension (ShareExtension/ShareViewController.swift) left on the named pasteboard and hands
/// it to the shared code, which opens "Send to". The files are written to the app's temporary folder first; the shared
/// code deletes them once they are copied.
enum ShareHandoff {
    /// Also in ShareViewController.swift.
    private static let pasteboardName = UIPasteboard.Name("com.cbgm.sparrow.share")

    static func receive() {
        guard let pasteboard = UIPasteboard(name: pasteboardName, create: false), pasteboard.numberOfItems > 0 else { return }
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("sparrow-shared", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        var texts: [String] = []
        var files: [String] = []
        for index in 0..<pasteboard.numberOfItems {
            let itemSet = IndexSet(integer: index)
            guard let type = pasteboard.types(forItemSet: itemSet)?.first?.first else { continue }
            if UTType(type)?.conforms(to: .text) == true {
                if let text = pasteboard.values(forPasteboardType: type, inItemSet: itemSet)?.first as? String {
                    texts.append(text)
                }
            } else if let data = pasteboard.data(forPasteboardType: type, inItemSet: itemSet)?.first {
                let fileExtension = UTType(type)?.preferredFilenameExtension ?? "bin"
                let file = folder.appendingPathComponent("\(UUID().uuidString).\(fileExtension)")
                if (try? data.write(to: file, options: .completeFileProtection)) != nil {
                    files.append(file.absoluteString)
                }
            }
        }
        pasteboard.items = []
        guard !texts.isEmpty || !files.isEmpty else { return }
        _ = IosDependencyInjectionKt.handleSharedContent(text: texts.joined(separator: "\n"), urls: files)
    }
}
