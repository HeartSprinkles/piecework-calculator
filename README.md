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

## 项目结构树

```
com.chemical.piecework/
├── settings.gradle.kts / build.gradle.kts
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/values/styles.xml
        │   └── java/com/chemical/piecework/
        │       ├── MainActivity.kt                 # 单 Activity + 导航图 + MiuixTheme
        │       ├── core/PieceworkCalculator.kt     # 纯 Kotlin 计薪内核（零 Android 依赖）
        │       ├── data/
        │       │   ├── Entities.kt                 # Room 实体
        │       │   ├── AppDatabase.kt              # Room 数据库 + DAO
        │       │   └── SyncRepository.kt           # 远程同步接口预留 + Repository
        │       └── ui/
        │           ├── AppViewModel.kt             # ViewModel + StateFlow
        │           ├── PageScaffold.kt             # 统一 TopAppBar（Miuix 公共组件）
        │           ├── ReportScreen.kt             # 页面1 报工
        │           ├── WageScreen.kt               # 页面2 工资核算
        │           ├── PriceConfigScreen.kt        # 页面3 单价配置
        │           └── RecordsScreen.kt            # 页面4 报工记录
        └── test/java/com/chemical/piecework/core/
            └── PieceworkCalculatorTest.kt         # 7+ 场景单元测试
```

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

## 验证状态（GitHub Actions 已通过）

- 仓库：https://github.com/HeartSprinkles/piecework-calculator （公开）
- CI workflow：`.github/workflows/android.yml`，成功 run：https://github.com/HeartSprinkles/piecework-calculator/actions/runs/48653645506
  - `assembleDebug` ✅ 产出 `app-debug.apk`
  - `testDebugUnitTest` ✅ 9 个测试全部通过（0 失败）：纯计件、工废罚款、料废计酬、返工折减、阶梯价边界、班组均分、调整叠加、完整公式、辅单位换算
  - 产物已上传为 Actions artifacts：`app-debug`、`unit-test-reports`
- 工具链（CI 验证可用）：AGP 9.5.3 / Gradle 9.9.3 / JDK 21 / compileSdk 37.2 / Kotlin 2.5.0 / KSP 2.3.15。
- 迁移踩坑记录（均已修复）：
  1. rc06 要求 `compileSdk 37.2`（`platforms;android-37.2`），不是 37；
  2. AGP 9.x 内置 Kotlin，需移除 `kotlin-android` 插件，由 `kotlin-compose` 版本对齐 KGP；
  3. minSdk 24 使用 `java.time.YearMonth` 需开启 core library desugaring；
  4. 测试类需本地 `bd()` 辅助函数。
- API 核对：全部 Miuix 符号对照 rc06 AAR 字节码与 Skill reference 核实；未编造符号。
