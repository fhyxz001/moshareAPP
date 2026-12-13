import XCTest
@testable import MoeShare

final class ReadingStoreTests: XCTestCase {
    func testRoutes() throws {
        let topic = Topic(id: "123", title: "资源帖")
        let page = try XCTUnwrap(ThreadPage(topic.url(page: 4)))
        XCTAssertEqual(page.tid, "123")
        XCTAssertEqual(page.page, 4)
        XCTAssertEqual(page, ThreadPage(URL(string: "https://moeshare.cc/read.php?tid=123&page=4")!))
        XCTAssertEqual(ThreadPage(topic.url())?.page, 1)
        XCTAssertNil(ThreadPage(URL(string: "https://notmoeshare.cc/read.php?tid=123")!))
        XCTAssertNil(ThreadPage(URL(string: "https://moeshare.cc/read.php?tid=abc")!))
    }

    func testPersistence() throws {
        let key = UUID().uuidString
        let defaults = try XCTUnwrap(UserDefaults(suiteName: key))
        defer { defaults.removePersistentDomain(forName: key) }
        let topic = Topic(id: "1", title: "补档")
        let store = Library(defaults: defaults)
        XCTAssertNil(store.visit(topic))
        let position = ReadingPosition(page: 3, pid: "95", label: "24楼")
        store.update(topic.id, position)
        store.toggle(topic)
        let restored = Library(defaults: defaults)
        XCTAssertNil(restored.visit(Topic(id: "2", title: "纠错")))
        XCTAssertEqual(restored.visit(topic), position)
        XCTAssertEqual(restored.history.count, 2)
        restored.clear()
        XCTAssertNil(restored.visit(topic))
        XCTAssertEqual(restored.saved, [topic])
    }

    func testReaderBundled() {
        XCTAssertNotNil(Bundle(for: Browser.self).url(forResource: "Reader", withExtension: "js"))
    }
}
