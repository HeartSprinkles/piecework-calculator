# 化工计件工资计算（com.chemical.piecework）

Android 原生应用，minSdk 24，单 Activity + Compose Navigation，Miuix UI `0.9.5-rc06`。

## 已加载 Skill 声明

| Skill | 版本 | 来源 |
|---|---|---|
| miuix-guidelines | commit `9098b23` | https://github.com/limczhh/miuix-skill |
| miuix-components | commit `9098b23`（SKILL.md 锁定 Miuix API 契约 `0.9.5-rc05`） | https://github.com/limczhh/miuix-skill |

版本选择：按“0.9.5 + 发现更新 release 自动升级”执行，锁到 `0.9.5-rc06`——Maven Central `<release>/<latest>` 与 GitHub `/releases/latest` 均指向它（v0.9.5-rc06，2026-12-10）。注意它是预发布版本，相对 rc05 的破坏性变更（NavigationBar 底部 inset、Pager 无障碍、`rememberLayerBackdrop` 签名）本项目不涉及。Skill 的 reference 锁定 rc05，本项目用 rc06；图标等 API 已按 rc06 AAR 字节码与 Skill `effects-and-icons.md`、`rc05-migration.md` 双重核对，未编造符号。

## 0.9.5 迁移要点（相对初版 0.9.4）

- 坐标升级：`miuix = "0.9.5-rc06"`；`miuix-icons-android` → `miuix-icons-symbol-android`（rc03 起旧图标包被移除）。
- 图标 API：`MiuixIcons.Xxx`（ImageVector）→ 可变符号 `MiuixIcons.Symbol.Xxx`（`VariableSymbol`）；
  - 普通图标：`Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Scan))`
  - 底栏项（要求 ImageVector）：`MiuixIcons.Symbol.ListView.toImageVector(weight = SymbolWeights.Regular)` 并 `remember` 缓存。
- 工具链：compileSdk 37（AAR 元数据 `minCompileSdk=37, minor=2`）、AGP 8.13.0、Gradle 8.13、Kotlin 2.5.0、KSP 2.3.15（KSP2 与 Kotlin 版本解耦）、Compose BOM 2026.12.00、JDK 17+。所有坐标已逐一在 Maven Central / Google Maven 验证为 200。

## 依赖坐标（带 -android 后缀）

见 `gradle/libs.versions.toml`：

```toml
[versions]
miuix = "0.9.5-rc06"

[libraries]
miuix-ui-android = { module = "top.yukonga.miuix.kmp:miuix-ui-android", version.ref = "miuix" }
miuix-icons-symbol-android = { module = "top.yukonga.miuix.kmp:miuix-icons-symbol-android", version.ref = "miuix" }
```

## 计薪公式

应发 = 合格数×合格单价 + 返工数×返工单价 + 料废数×料废工价 − 工废数×工废工价 + 调整工资

- 工废（工人责任）：不计酬，另计罚款。
- 料废（材料责任）：视同合格品计酬，用料废工价。
- 返工：用折减后的返工单价，不与“返修工时另计”叠加。
- 阶梯价、班组计件：开关控制；班组计件为总额按人数均分。
- 计价单位：件/千克/吨/平方米/米/工时；辅单位按主—辅换算率折算。

## 1.1.0 本地报工

- 按产品和工序管理单价。合格单价必填，其他单价留空按零。阶梯按累计上限严格递增，超过末档沿用末档单价。
- 班组按报工人数均分到分，月度统计每人应发，尾差在快照展示，不自动摊给某一人。辅助数量先按换算率折算至主单位，保留六位小数。
- 流水及价格仅存本机。记录可作废及恢复。删除单价不会删除流水。建议升级前备份，数据库升级后不支持直接降级。
- Room v1 → v2 保留旧记录及同名配置，旧版浮点误差和缺失的计价快照无法追溯。新数据以十进制文本保存。
- `core/PieceworkCalculator.kt` 负责计薪，`ui/PayrollInput.kt` 校验输入并生成快照，`data/WorkRepository.kt` 负责事务和防重，`data/Migration1To2.kt` 负责升级。

GitHub Actions 执行 Debug 构建、计算和输入测试、Robolectric 数据库升级及作废恢复测试。
