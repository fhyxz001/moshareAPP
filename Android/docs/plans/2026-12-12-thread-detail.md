# Thread Detail Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** 修复回复误判和原帖信息在翻页时丢失的问题。

**Architecture:** 保持 Repository + ViewModel。原帖信息独立于当前页，回复只接受明确成功信号。

**Tech Stack:** Kotlin, Compose, Jsoup, JUnit 4

---

### 1. 回归测试
在 `app/src/test/java/cc/moeshare/app/data/MoeRepositoryTest.kt` 用 FakeNetwork 返回拒绝、未知、成功和两页不同作者的 HTML。运行 `gradlew.bat --offline testDebugUnitTest` 确认拒绝和足迹断言失败。

### 2. 数据层
以下路径相对于 `app/src/main/java/cc/moeshare/app/`。在 `data/MoeParser.kt` 解析回复提示，`data/MoeRepository.kt` 将不确定结果作为错误返回，仅成功后清缓存。在 `data/MoeModels.kt` 定义原帖信息和 `matches`、`savedEntry`，由 Repository 将原帖信息附在详情结果中。

### 3. 详情交互
`ui/viewmodel/ThreadDetailViewModel.kt` 持有原帖信息、复用保存逻辑、阻止重复提交。`ui/screens/ThreadDetailScreen.kt` 使用原帖信息筛选，提交中锁定草稿。补测同名不同 UID、匿名、缓存失效。执行 `gradlew.bat --offline testDebugUnitTest assembleDebug`，预期全部通过。
