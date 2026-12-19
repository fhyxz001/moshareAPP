import SwiftUI
import WebKit

@MainActor
final class Browser: NSObject, ObservableObject, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
    let library = Library()
    weak var view: WKWebView?
    @Published var topic: Topic?
    @Published var previous: ReadingPosition?
    @Published var canBack = false
    @Published var loading = false
    @Published var notice: String?
    private var pending: (id: String, position: ReadingPosition)?
    private var active: ThreadPage?

    func open(_ url: URL) {
        pending = nil
        view?.load(URLRequest(url: url))
    }

    func route(_ path: String) { open(URL(string: "https://moeshare.cc/" + path)!) }

    func resume(_ topic: Topic, _ position: ReadingPosition) {
        if active?.tid == topic.id, active?.page == position.page {
            scroll(position)
        } else {
            pending = (topic.id, position)
            view?.load(URLRequest(url: topic.url(page: position.page)))
        }
    }

    private func scroll(_ position: ReadingPosition) {
        view?.callAsyncJavaScript("return reader.resume(pid, label)",
            arguments: ["pid": position.pid, "label": position.label], in: nil, in: .defaultClient) { [weak self] result in
            switch result {
            case .success(let exact):
                self?.previous = nil
                if exact as? Bool != true { self?.notice = "原楼层已变动，已按楼层号或页首定位。" }
            case .failure: self?.notice = "定位失败，请刷新后重试。"
            }
        }
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
        loading = true
        notice = nil
    }

    func webView(_ webView: WKWebView, didCommit navigation: WKNavigation!) {
        active = nil
        topic = nil
        previous = nil
        canBack = webView.canGoBack
    }

    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        loading = false
        canBack = webView.canGoBack
        guard let url = webView.url, let page = ThreadPage(url) else { pending = nil; return }
        webView.evaluateJavaScript("reader.count()", in: nil, in: .defaultClient) { [weak self, weak webView] result in
            guard let self, let webView, webView.url == url,
                  case .success(let count) = result, (count as? Int ?? 0) > 0 else { return }
            let rawTitle = webView.title?.trimmingCharacters(in: .whitespacesAndNewlines)
            let resolvedTitle = (rawTitle?.isEmpty == false ? rawTitle! : "帖子 #\(page.tid)")
            let current = Topic(id: page.tid, title: resolvedTitle)
            self.active = page
            self.topic = current
            let old = self.library.visit(current)
            self.previous = page.page == 1 ? old : nil
            let request = self.pending
            self.pending = nil
            if let request, request.id == page.tid, request.position.page == page.page {
                self.scroll(request.position)
            } else if page.page > 1 {
                webView.evaluateJavaScript("reader.recordStart()", in: nil, in: .defaultClient, completionHandler: nil)
            }
        }
    }

    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
        guard message.frameInfo.isMainFrame, let url = message.frameInfo.request.url,
              let page = ThreadPage(url), active == page,
              let data = message.body as? [String: String], let pid = data["pid"], !pid.isEmpty,
              let label = data["label"] else { return }
        library.update(page.tid, ReadingPosition(page: page.page, pid: pid, label: String(label.prefix(32))))
    }

    private func failed(_ error: Error) {
        guard (error as NSError).code != NSURLErrorCancelled else { return }
        loading = false
        pending = nil
        notice = error.localizedDescription
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { failed(error) }
    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) { failed(error) }

    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = action.request.url else { decisionHandler(.cancel); return }
        if action.targetFrame?.isMainFrame == false { decisionHandler(.allow); return }
        if ThreadPage.trusted(url) {
            if action.targetFrame == nil { decisionHandler(.cancel); webView.load(action.request) }
            else { decisionHandler(.allow) }
        } else {
            decisionHandler(.cancel)
            if ["https", "http", "magnet"].contains(url.scheme ?? ""), action.navigationType == .linkActivated {
                UIApplication.shared.open(url)
            }
        }
    }

    func webView(_ webView: WKWebView, runJavaScriptAlertPanelWithMessage message: String,
                 initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping () -> Void) {
        notice = message
        completionHandler()
    }

    func webView(_ webView: WKWebView, runJavaScriptConfirmPanelWithMessage message: String,
                 initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (Bool) -> Void) {
        guard let host = webView.window?.rootViewController, host.presentedViewController == nil,
              let url = frame.request.url, ThreadPage.trusted(url) else { completionHandler(false); return }
        let alert = UIAlertController(title: "萌享", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "取消", style: .cancel) { _ in completionHandler(false) })
        alert.addAction(UIAlertAction(title: "确认", style: .default) { _ in completionHandler(true) })
        host.present(alert, animated: true)
    }
}

struct ForumWebView: UIViewRepresentable {
    let browser: Browser

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        let bridge = config.userContentController
        if let source = Bundle.main.url(forResource: "Reader", withExtension: "js"),
           let js = try? String(contentsOf: source, encoding: .utf8) {
            bridge.add(browser, contentWorld: .defaultClient, name: "reading")
            bridge.addUserScript(WKUserScript(source: js, injectionTime: .atDocumentEnd,
                                              forMainFrameOnly: true, in: .defaultClient))
        }
        let web = WKWebView(frame: .zero, configuration: config)
        web.navigationDelegate = browser
        web.uiDelegate = browser
        web.allowsBackForwardNavigationGestures = true
        browser.view = web
        browser.route("index.php")
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}
}
