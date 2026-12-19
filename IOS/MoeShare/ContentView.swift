import SwiftUI
import WebKit

@main
struct MoeShareApp: App {
    var body: some Scene { WindowGroup { ContentView() } }
}

struct ContentView: View {
    @StateObject private var browser = Browser()
    @State private var showLibrary = false
    @AppStorage("theme") private var theme = 0

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if let notice = browser.notice {
                    HStack {
                        Text(notice).font(.callout).lineLimit(4)
                        Spacer()
                        Button("关闭") {
                            withAnimation(.easeInOut(duration: 0.2)) { browser.notice = nil }
                        }
                    }
                    .padding(10)
                    .background(.thinMaterial)
                    .transition(.move(edge: .top).combined(with: .opacity))
                }
                if let topic = browser.topic, let last = browser.previous {
                    HStack {
                        Button { browser.resume(topic, last) } label: {
                            Label("跳到上次读到的第 \(last.page) 页 · \(last.label)", systemImage: "bookmark.circle.fill")
                                .lineLimit(1)
                        }.disabled(browser.loading)
                        Spacer()
                        Button {
                            withAnimation(.easeInOut(duration: 0.2)) { browser.previous = nil }
                        } label: { Image(systemName: "xmark") }
                            .accessibilityLabel("收起续读提示")
                    }
                    .font(.callout)
                    .padding(12)
                    .background(Color.teal.opacity(0.1))
                    .transition(.move(edge: .top).combined(with: .opacity))
                }
                ForumWebView(browser: browser)
                    .overlay(alignment: .top) { if browser.loading { ProgressView().padding(8).background(.regularMaterial, in: Capsule()) } }
            }
            .animation(.easeInOut(duration: 0.2), value: browser.notice)
            .animation(.easeInOut(duration: 0.2), value: browser.previous)
            .navigationTitle(browser.topic?.title ?? "萌享")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItemGroup(placement: .navigationBarLeading) {
                    Button { browser.view?.goBack() } label: { Label("后退", systemImage: "chevron.backward") }
                        .disabled(!browser.canBack)
                    Button { browser.view?.reload() } label: { Label("刷新", systemImage: "arrow.clockwise") }
                }
                ToolbarItemGroup(placement: .navigationBarTrailing) {
                    if let topic = browser.topic { BookmarkButton(library: browser.library, topic: topic) }
                    Menu {
                        Button("登录") { browser.route("login.php") }
                        Button("个人中心") { browser.route("u.php") }
                        if let url = browser.view?.url { ShareLink(item: url) }
                        Picker("外观", selection: $theme) {
                            Text("跟随系统").tag(0)
                            Text("浅色").tag(1)
                            Text("深色").tag(2)
                        }
                    } label: { Label("我的", systemImage: "person.crop.circle") }
                }
                ToolbarItemGroup(placement: .bottomBar) {
                    Button { browser.route("index.php") } label: { Label("版块", systemImage: "square.grid.2x2") }
                    Spacer()
                    Menu {
                        Button("最新发帖") { browser.route("searcher.php?sch_time=newatc") }
                        Button("今日热帖") { browser.route("searcher.php?sch_time=today") }
                        Button("精华推荐") { browser.route("searcher.php?digest=1") }
                    } label: { Label("发现", systemImage: "flame") }
                    Spacer()
                    Button { browser.route("searcher.php") } label: { Label("搜索", systemImage: "magnifyingglass") }
                    Spacer()
                    Button { showLibrary = true } label: { Label("阅读记录", systemImage: "books.vertical") }
                }
            }
            .sheet(isPresented: $showLibrary) {
                LibraryView(library: browser.library) { topic, position in
                    showLibrary = false
                    if let position { browser.resume(topic, position) } else { browser.open(topic.url()) }
                } onClear: { browser.previous = nil }
            }
        }
        .tint(.teal)
        .preferredColorScheme(theme == 0 ? nil : (theme == 1 ? .light : .dark))
    }
}

struct BookmarkButton: View {
    @ObservedObject var library: Library
    let topic: Topic
    var body: some View {
        let saved = library.saved.contains { $0.id == topic.id }
        Button { library.toggle(topic) } label: {
            Label(saved ? "取消收藏" : "收藏", systemImage: saved ? "bookmark.fill" : "bookmark")
        }
    }
}

struct LibraryView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var library: Library
    let open: (Topic, ReadingPosition?) -> Void
    let onClear: () -> Void
    @State private var history = true
    @State private var confirm = false

    var body: some View {
        NavigationStack {
            List {
                Picker("阅读记录", selection: $history) {
                    Text("阅读足迹").tag(true)
                    Text("我的收藏").tag(false)
                }.pickerStyle(.segmented)
                if history {
                    if library.history.isEmpty { Text("读过的帖子会显示在这里").foregroundStyle(.secondary) }
                    ForEach(library.history) { item in
                        Button { open(item.topic, item.position) } label: {
                            VStack(alignment: .leading, spacing: 6) {
                                Text(item.topic.title).foregroundStyle(.primary).lineLimit(2)
                                if let p = item.position { Text("继续阅读 · 第 \(p.page) 页 · \(p.label)").font(.caption) }
                            }
                        }
                    }
                } else {
                    if library.saved.isEmpty { Text("打开帖子，点书签图标收藏").foregroundStyle(.secondary) }
                    ForEach(library.saved) { topic in
                        Button(topic.title) { open(topic, nil) }
                            .swipeActions { Button("移除", role: .destructive) { library.toggle(topic) } }
                    }
                }
            }
            .navigationTitle("阅读记录")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("完成") { dismiss() } }
                if history && !library.history.isEmpty {
                    ToolbarItem(placement: .primaryAction) { Button("清空") { confirm = true } }
                }
            }
            .confirmationDialog("清空足迹和续读进度？", isPresented: $confirm, titleVisibility: .visible) {
                Button("清空", role: .destructive) { library.clear(); onClear() }
            }
        }
    }
}
