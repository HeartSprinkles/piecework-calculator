# PieceworkCalculator 交接记录

## 2026-12-15 · 3.1.1 桌面图标

`main` 从 `dd825d9` 到 `d40fc17`。补齐烧瓶与计分勾图标，含五档 PNG、自适应和单色资源。`versionCode` 升至 6，计分与存储逻辑未改。

[Actions](https://github.com/HeartSprinkles/piecework-calculator/actions/runs/49389745714) 构建、测试与固定签名通过。已校验下载的 APK。安装包和预览图在手机 Download 目录。未安装，真机桌面裁切和主题着色仍待体验。

## 2026-12-15 · 统一到 main

从原 `main` 的 `90749d8` 和醚化计分的 `1eec538` 整合。后续只使用 `main`。保留原工资版历史，早期重构 `0ff7f65` 和重写版 `995e763` 均可按提交查阅。已验证合并前的 Git bundle。应用沿用固定签名版 3.1.0，CI 的分支条件和协作指南已同步调整。

本轮未改应用代码，未做真机测试。本地和远端均只保留 `main`。合并提交 `1b632d0` 的 [构建、测试与签名](https://github.com/HeartSprinkles/piecework-calculator/actions/runs/49387163718) 已通过。四个原分支的完整备份在仓库外的 `../before-single-main-90749d8.bundle`。下轮直接在 `main` 继续。以下历史条目中的分支指引已失效。

## 2026-12-15 · 建立每轮交接流程

本轮从 `feature/shift-points` 的 `41b3ffb` 开始。醚化计分沿用固定签名版 `3.1.0`（`versionCode 5`，`1029bb9`）。后续覆盖更新需沿用固定证书。

- 在 [AGENTS.md](AGENTS.md) 中加入每轮交接要求，并创建本分支的交接记录。
- 已核对两个工作树的分支和起始提交。本轮仅改文档，未修改应用或版本号，未做真机测试。
- 本轮无遗留事项。下轮先读最新条目并核对分支，再根据新需求继续。

## 2026-12-15 · 原工资版交接归档

本轮从 `main` 的 `9b8c568` 开始。原计件工资版为 `1.0.0`（`versionCode 1`）。醚化计分需求请转到 `feature/shift-points`。

- 在 [AGENTS.md](AGENTS.md) 中加入每轮交接要求，并创建本分支的交接记录。
- 已核对两个工作树的分支和起始提交。本轮仅改文档，未修改应用或版本号，未做真机测试。
- 本轮无遗留事项。下轮先读最新条目并核对分支，再根据新需求继续。
