import Foundation
import MediaPipeTasksText
import Shared

/// MediaPipe's text embedder for Sparrow's search (EmbeddingGemma, downloaded by the app). MediaPipe comes as a Swift
/// package, so it is used here and handed to the shared code as OnDeviceTextEmbedding (OnDeviceTextEmbedding.kt).
final class MediaPipeTextEmbedding: NSObject, OnDeviceTextEmbedding {
    static let shared = MediaPipeTextEmbedding()

    private let lock = NSLock()
    private var embedder: TextEmbedder?

    func load(modelPath: String) -> String? {
        lock.lock()
        defer { lock.unlock() }
        do {
            let options = TextEmbedderOptions()
            options.baseOptions.modelAssetPath = modelPath
            embedder = try TextEmbedder(options: options)
            return nil
        } catch {
            embedder = nil
            return error.localizedDescription
        }
    }

    func embed(text: String) -> KotlinFloatArray? {
        lock.lock()
        defer { lock.unlock() }
        guard let embedder,
              let values = try? embedder.embed(text: text).embeddingResult.embeddings.first?.floatEmbedding
        else { return nil }
        let result = KotlinFloatArray(size: Int32(values.count))
        for (index, value) in values.enumerated() {
            result.set(index: Int32(index), value: value.floatValue)
        }
        return result
    }

    func close() {
        lock.lock()
        defer { lock.unlock() }
        embedder = nil
    }
}
