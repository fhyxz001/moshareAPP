import Foundation
import Combine

struct Topic: Identifiable, Codable, Equatable {
    let id: String
    let title: String

    func url(page: Int = 1) -> URL {
        let suffix = page > 1 ? "-page-\(page)" : ""
        return URL(string: "https://moeshare.cc/read-htm-tid-\(id)\(suffix).html")!
    }
}

struct ThreadPage: Equatable {
    let tid: String
    let page: Int

    static func trusted(_ url: URL) -> Bool {
        url.scheme == "https" && ["moeshare.cc", "www.moeshare.cc"].contains(url.host ?? "") && (url.port ?? 443) == 443
    }

    init?(_ url: URL) {
        guard Self.trusted(url) else { return nil }
        let query = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        let parts = url.deletingPathExtension().lastPathComponent.components(separatedBy: "-")
        func value(_ key: String) -> String? {
            if url.path == "/read.php" { return query.first { $0.name == key }?.value }
            guard url.path.hasPrefix("/read-htm-tid-"), let i = parts.firstIndex(of: key), i + 1 < parts.count else { return nil }
            return parts[i + 1]
        }
        guard let id = value("tid"), let number = Int(id), number > 0, String(number) == id,
              let p = Int(value("page") ?? "1"), p > 0 else { return nil }
        tid = id
        page = p
    }
}

struct ReadingPosition: Codable, Equatable {
    let page: Int
    let pid: String
    let label: String
}

struct Visit: Identifiable, Codable {
    let topic: Topic
    var position: ReadingPosition?
    var id: String { topic.id }
}

final class Library: ObservableObject {
    @Published private(set) var history: [Visit]
    @Published private(set) var saved: [Topic]
    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let decoder = JSONDecoder()
        history = (try? decoder.decode([Visit].self, from: defaults.data(forKey: "history") ?? Data())) ?? []
        saved = (try? decoder.decode([Topic].self, from: defaults.data(forKey: "saved") ?? Data())) ?? []
    }

    func visit(_ topic: Topic) -> ReadingPosition? {
        let previous = history.first { $0.id == topic.id }?.position
        history = [Visit(topic: topic, position: previous)] + Array(history.filter { $0.id != topic.id }.prefix(49))
        persistHistory()
        return previous
    }

    func update(_ id: String, _ position: ReadingPosition) {
        guard let index = history.firstIndex(where: { $0.id == id }), history[index].position != position else { return }
        history[index].position = position
        persistHistory()
    }

    func clear() { history = []; defaults.removeObject(forKey: "history") }

    private func persistHistory() {
        defaults.set(try? JSONEncoder().encode(history), forKey: "history")
    }

    func toggle(_ topic: Topic) {
        if saved.contains(where: { $0.id == topic.id }) { saved.removeAll { $0.id == topic.id } }
        else { saved.insert(topic, at: 0) }
        defaults.set(try? JSONEncoder().encode(saved), forKey: "saved")
    }
}
