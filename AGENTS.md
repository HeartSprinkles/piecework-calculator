# PieceworkCalculator 协作指南

适用于本仓库。开始前运行 `git status -sb`、`git worktree list` 和 `git log -1 --oneline`，核对当前分支、工作树和已有修改。阅读所在分支的 [README](README.md)、[应用配置](app/build.gradle.kts) 和 [Android CI](.github/workflows/android.yml)。保留用户未提交的工作，只提交本次任务涉及的文件。

## 选择工作分支

| 需求 | 分支 | 主要入口 |
| --- | --- | --- |
| 醚化交接班、快速计分、逐釜填写、班次记录 | `feature/shift-points` | `Shift.kt`、`ShiftForm.kt`、`ShiftStore.kt`、`ShiftHistory.kt` |
| 原计件工资、单价、工资报表、同步 | `main` | `core/PieceworkCalculator.kt`、`data/`、`ui/` |

默认分支是 `main`。两个版本共用 `com.chemical.piecework`，签名相同也可能有不同的业务功能和数据库。交付前核对分支、提交、`versionName` 和 `versionCode`。维护醚化计分时从 `feature/shift-points` 取产物。跨分支同步公共文档或工作流时，先检查差异，保留各自的业务代码。

Kotlin 源码位于 `app/src/main/java/com/chemical/piecework/`，对应测试在 `app/src/test/java/com/chemical/piecework/`。界面使用 Compose 和 Miuix，依赖版本查 [版本目录](gradle/libs.versions.toml)。改界面前核对该版本可用的组件和导入路径。金额和分数沿用 `BigDecimal`，避免经由浮点数转换。工资版的金额精度、舍入和单价规则见 `PieceworkCalculator.kt` 与 `PieceworkCalculatorTest.kt`。

## 醚化计分规则

- `Shift.kt` 负责解析、校验和计算。表单、保存明细与历史展示共用计算结果。总分为接班分数之和加交班分数之和，再加整批数乘以 50.5。每笔允许 0 到 50.5 分，零分也占一笔。
- 快速模式接受空格、逗号或加号分隔的分数。自动整批数为 `交班最大批号 − 接班最大批号 − 交班笔数`。适用条件为同月连续编号，且交班批次均由本班新投料。快速模式只保留实际输入的信息，不推造逐釜明细。
- 逐釜模式使用 `釜号-月批号`。所有釜共享当月投料序号。两侧在制批次列全且最大号能代表最新投料时，检查接班最大号之后至交班最大号之间的批次，未列在交班侧的计为整批。核对重复批号和缺项。
- 跨月、跳号、交接重叠或资料不足时，引导用户手填整批数。负数或无效输入要给出明确提示，不能静默改成零。

用以下输入做回归检查。接班最大号 100，交班最大号 105，接班分数 `10 20`，交班分数 `0 15.5`。交班有两笔，整批为 3 批，总分为 `30 + 15.5 + 3 × 50.5 = 197`。改动解析或计算时，更新 `QuickInputTest.kt` 和 `ShiftTest.kt` 中对应的用例，覆盖零分、分隔符、边界、手填及两种模式的一致性。

## 数据保护

`ShiftStore.kt` 使用本机 SQLite `shifts.db`。保留旧工资库，不能直接把旧金额换算为分数。班次按本机保存时间归月，作废记录可恢复，统计仅纳入有效记录。相同保存请求重试应保留首份快照，不同班次即使内容一致也可分别保存。

修改表结构时提供保留现有记录的升级路径，用 `ShiftStoreTest.kt` 覆盖升级、重开、重复保存、作废恢复和月统计中受影响的行为。涉及真机数据迁移时，先备份旧 APK 与数据，检查数据库完整性及记录数，迁移后复核。禁止把真实记录、数据库、密钥或密码提交到仓库或输出到日志。

## 构建、签名与交付

1. 手机本地仅做源码编辑、轻量检查和 Git 操作。提交前检查 `git diff --check` 和暂存差异。编译、测试、打包、签名和发布使用 GitHub Actions。纯文档修改核对链接、路径、命令和示例即可。
2. `main` 推送会触发 Android CI。计分分支推送后按需执行 `gh workflow run android.yml --ref feature/shift-points`。通过 `gh run view <运行ID> --json headSha,headBranch,conclusion,url` 核对目标提交和结果。检查组装、单元测试以及适用的签名任务。依赖下载失败时说明原因，保留测试步骤。
3. 当前工作流只为 `main` 和 `feature/shift-points` 的非 PR 运行签名。项目固定签名由独立任务处理。维护时保留单签名检查和证书 SHA-256 校验，预期指纹见工作流。验签失败时排查实际证书和工具输出，避免直接替换预期指纹。调整签名流程后，用同一提交的两次独立构建核对证书一致性。
4. 执行 `gh run download <运行ID> -n app-debug -D <独立目录>`，进入该目录执行 `sha256sum -c SHA256SUMS`，检查 `verification.txt`。`build-input` 是中间产物，不能用于交付。证书指纹用于确认签名身份，APK 文件哈希用于确认文件完整性。
5. 发布时遵循 SemVer 2.0.0，同步版本号、发布包名、文档和变更记录。覆盖更新时核对包名、签名和递增的 `versionCode`。交付 APK 时报告共享存储路径、文件 SHA-256、提交与 CI 链接。仅在用户明确要求时安装、更新或卸载。分别说明 CI 结果和实际完成的真机验证。
