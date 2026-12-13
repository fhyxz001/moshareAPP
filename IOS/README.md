# 萌享 · MoeShare iOS

面向 iPhone、iPad（iOS 16+）的独立客户端。SwiftUI 提供导航和阅读记录，WKWebView 展示 moeshare.cc 原站，WebKit 默认网站数据存储保留站点登录状态。不是 Android Compose 全部功能的原生重写。

- 底栏：版块、发现（最新、今日、精华）、搜索、阅读记录。头像菜单：登录、个人中心、分享链接、原生外观。站内登录、验证、搜帖、翻页、回复、交易操作由原站处理，确认框需用户手动确认。外链由系统打开。
- 打开有楼层的帖子后可收藏。滚动停止或网页隐藏时记录可见楼层，到底时记录末楼。重开首页不会自动覆盖旧进度。点顶部续读条或阅读足迹直接跨页定位。优先匹配回复 ID，其次楼层号，最后页首。只保留最近 50 条足迹，清空时同时删除进度，不会删除收藏。
- 依赖站点的 `.read_t`、`readfloor_*` 和 `.tipTop a.s2` 标记。论坛改版、登录失效或验证页可能影响定位。未移植 Android 的 Bangumi 封面、原生资源提取、原生购买与图片查看器。没有跨设备同步。

## GitHub 自动编译与发布

使用仓库根目录的[双端发布工作流](../.github/workflows/release.yml)，无需另建仓库。请启用 Actions 并允许发布任务写入 contents。

| 触发方式 | 行为 |
| --- | --- |
| Pull request | 运行 Node 续读测试、XCTest、设备构建，上传未签名构件，不发布 |
| 推送 main / master，或手动 Run workflow（分支） | 双端构建成功后自动创建同一份 Release |
| 推送 `v*` 标签 | 创建正式 GitHub Release，例如 `git tag v1.0.0` 后 `git push origin v1.0.0` |

Release 包含已签名 APK、未签名 IPA 和 `SHA256SUMS`。**未签名 IPA 不能直接安装到普通 iPhone**，需另行签名。标签不是 App 版本号：修改 `project.yml` 中 MARKETING_VERSION 后再打标签；构建号自动采用 GitHub 运行编号。GitHub Release 不等于提交 App Store 或 TestFlight。

## 可选：导出已签名 Ad Hoc IPA

工作流仅允许私有仓库使用此选项。需要 Apple Developer 账户、Apple Distribution 证书及私钥、包含目标设备 UDID 的 Ad Hoc 描述文件，使用显式 App ID。仅在可信分支上手动运行。不要把签名文件提交到 Git。

1. 在 Settings → Secrets and variables → Actions → Variables 设置 `IOS_BUNDLE_ID`，默认 `cc.moeshare.ios`，应与描述文件一致。
2. 在 Secrets 设置 `IOS_CERTIFICATE_P12_BASE64`（带私钥的 p12 文件的 Base64）、`IOS_CERTIFICATE_PASSWORD`（非空密码）、`IOS_PROVISION_PROFILE_BASE64`（mobileprovision 文件的 Base64）。macOS 可用 `base64 -i 文件路径 | pbcopy` 复制，切勿将输出写入日志。团队 ID 从描述文件读取。
3. Actions → Build and Release APK + IPA → Run workflow，勾选 `signed`。成功后从该次运行的 `ios-adhoc` 构件下载，保留 3 天。签名包包含设备信息，所以不会上传到 Release。只有描述文件已登记的设备可以安装。

## 本机开发与验证

进入 `IOS/` 目录，使用 macOS、Xcode 16+、Node 20+ 和 XcodeGen：

```sh
brew install xcodegen
node --test Tests/reader.test.js
xcodegen generate
open MoeShare.xcodeproj
```

选择 MoeShare scheme 和 iPhone 模拟器，Cmd+U 跑测试，Cmd+R 运行。工程由 `project.yml` 生成；不要直接编辑生成文件。真机开发需在 Signing & Capabilities 设置自己的 Team 和可用 Bundle ID。

手动验收：打开长帖，翻到第三页，停在中间一条回复，切后台再重开；通过阅读记录续读，再从首页重进同一帖确认跳转；核对只清空历史不会清除收藏。另测登录、站外链接、加载失败后重试以及横竖屏。首次发布前请在真实 macOS 运行器核对构建日志并在设备上验收。
