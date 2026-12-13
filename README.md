# 萌享 MoeShare · Android + iOS

| 工程 | 说明 | 构建产物 |
| --- | --- | --- |
| [Android](Android/) | Kotlin / Jetpack Compose，Android 7.0+ | 已签名 APK |
| [IOS](IOS/README.md) | SwiftUI / WebKit，iOS 16+ | 未签名 IPA，安装前需自行签名 |

两端支持阅读足迹和跨页续读，进度保存在各自设备上。iOS 版使用原站展示内容，功能范围见 [iOS 说明](IOS/README.md)。

## Android 客户端

基于原站 `https://moeshare.cc` 设计的现代化萌享 Android 客户端，采用 **Jetpack Compose + Material 3 + 分层 MVVM / Repository 架构**重构，提供更流畅的交互体验、更清晰的视觉层次与更完善的核心功能。

## 架构与技术栈
- **UI 层**: 100% Jetpack Compose + Material 3（全面适配 Edge-to-Edge、`跟随系统 / 纯白日间 / 星空暗夜` 三态主题实时切换、折叠屏/平板自适应分栏）。
- **状态与导航**: 单 Activity 驱动（`MainActivity`）配合独立作用域的页面回退栈（`MoeNavViewModel`）与单向数据流 `ViewModel` + `StateFlow`。
- **数据与缓存**: `MoeRepository` 统一协调网络请求、防重并发封面加载（`BangumiClient` / 原帖首图）、`MoeCache`（线程安全纯 JVM LRU 缓存）与 `AppPreferences`（设置、搜索历史、收藏夹与阅读足迹）。
- **网络与过盾**: `WebSessionManager` 内置无头 WebView Fetch 桥接引擎与 OkHttp 回退，配合独立 Compose 托管的 `WebBrowserActivity` 处理登录与 Cloudflare 验证。

## 核心功能
1. **版块导航（版块）**: 展示全站发帖/在线脉冲数据、置顶公告直达、快捷搜索入口与分类版块网格（自动按屏幕宽度切换 1/2/3 列）。
2. **发现广场（发现）**: 聚合最新发帖、今日热帖、精华推荐与坛娘相谈，支持列表 / 瀑布流视图即时切换与页码跳转。
3. **全站搜索（搜索）**: 支持搜主题与搜作者切换、本地搜索历史记录、多页结果翻页与简繁提示。
4. **阅读与资源解锁（帖子详情）**:
   - 结构化引用块、楼层「只看楼主」筛选、帖子收藏、引用回复底部弹窗与页码快速跳转。
   - 自动识别百度、夸克、115、阿里、PikPak、MEGA、蓝奏云、123云盘、磁力及论坛附件，按链接就近匹配提取码与解压密码并支持一键复制。
   - 完整支持付费隐藏帖购买流程与 `verifyhash` 过期自动重试。
5. **全屏看图器**: 支持多图左右翻页、双指捏合缩放、双击放大及保存图片至相册（`Pictures/MoeShare`）。
6. **个人中心（我的）**: 展示积分与活跃数据（MB / MD / 国库券 / 打卡 / 活跃度 / 发帖 / 在线时长 / YQBD）、收藏夹与阅读足迹、Bangumi 封面接口设置、Cookie 导入与主题设置。

## 自动构建与测试
- 在 `Android/` 目录运行 `./gradlew testDebugUnitTest assembleDebug assembleRelease --no-daemon`。Android Studio 也应打开该目录。
- 在 `IOS/` 目录运行 `node --test Tests/reader.test.js`；在 macOS 上用 XcodeGen 生成工程并运行 XCTest。
- [统一工作流](.github/workflows/release.yml) 在推送 `main`、`master`、`v*` 标签或手动触发后并行测试、构建两端。只有两端成功后才在同一个 GitHub Release 发布 APK、IPA 和 `SHA256SUMS`。PR 只测试和构建。macOS 运行器可能计费。
- 分支构建使用运行编号和提交短哈希生成发布标签，标签构建直接使用所推标签。应用内版本分别在 `Android/app/build.gradle.kts` 和 `IOS/project.yml` 中维护。
