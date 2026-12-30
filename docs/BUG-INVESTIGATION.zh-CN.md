# Audio Fix — Bug 根因调查

[English](BUG-INVESTIGATION.md)

[Evidence index](evidence/EVIDENCE-INDEX.md)

## 1. 摘要

Audio Fix 处理 Minecraft 1.7.10 Forge 音频启动中的一种竞争。第二次初始化可能在首个 OpenAL Context 仍活动时进入 LWJGL，随后被拒绝。修复保护初始化、延迟重叠重载，并串行协调清理和重启。历史记录包含失败现场，后续插桩运行观察到延迟重载完成。结论适用于 Forge 1614 和已测试环境。[E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md)

## 2. 故障发现

调查聚焦偶发的启动音频故障。本文保留的最早直接失败证据来自 AUDIO-02.2 的受控启动，当时尚未进入世界或播放测试。第二次 AL.create 进入时 created=true，抛出 [E01](evidence/01-original-error/error.txt) 中的原始异常。第一次创建已成功返回。现有材料无法确认最初用户遇到故障的具体操作和复现步骤。每次启动并不一定触发。独立的 JVM 和 Windows 故障见 [E14](evidence/01-original-error/other-crashes.md)、[E16](evidence/05-endurance-test/acceptance.md)，原因仍未知。

## 3. 调查过程

AUDIO-01 建立采集能力，部分运行观察到音频生命周期，也保留了无关测试失败。AUDIO-02.2 从 Paulscode 和 LWJGL 追踪被拒绝的调用，发现加载任务重叠。02.3R 静态核对管理器、监听器和资源管理器。02.4、02.5 补充上游观测，看到注册回调及后续资源通知。该触发链在插桩运行中得到确认，历史失败的完整上游仍有缺口。02.7/02.7R 检查 Coremod 入口及目标类。02.8 至 02.8U 修正状态发布、过期任务和锁范围。02.9 结果不确定，02.9R 观察到目标交错。02.10 和发布阶段补充持续运行及分发检查。[E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E13](evidence/04-fix-validation/inconclusive.md), [E14](evidence/01-original-error/other-crashes.md), [E15](evidence/02-static-analysis/fix-review.md), [E16](evidence/05-endurance-test/acceptance.md)

## 4. 原始音频系统架构

Minecraft 的 SoundHandler 接收资源通知并请求 SoundManager 重载。SoundManager 启动加载线程，构造 SoundSystem 启动对象。Paulscode 通过命令线程初始化 LWJGL OpenAL 库。LWJGL 的 AL/ALC 包装层连接 Native OpenAL 的设备和上下文接口。Sound Library Loader 与 Paulscode 命令线程是不同线程。Forge 在所测环境中参与资源加载通知。[E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl)

**图 1** · [Mermaid](figures/01-audio-architecture.zh-CN.mmd)

```mermaid
flowchart TD
  MC[Minecraft 客户端] --> SH[SoundHandler]
  FR[Forge 资源重载] --> RM[资源管理器]
  RM --> SH
  SH --> SM[SoundManager]
  SM --> TL[Sound Library Loader]
  TL --> PS[Paulscode SoundSystem]
  PS --> CT[CommandThread / LWJGL library]
  CT --> LW[LWJGL 2 AL / ALC]
  LW --> AL[原生 OpenAL]
```

## 5. 根因分析

原始 private synchronized 加载方法检查 loaded 后启动 Thread。方法返回时释放监视器，新 Runnable 独立继续执行。审计输入中，启动对象构造返回后才写 loaded，随后设置音量并写日志。loaded=false 时原始卸载直接返回。于是首次初始化尚未完成时，重载可能再次请求加载。LWJGL 2 在已有 Context 时通过 created 守卫拒绝第二次 AL.create。审计输入的原字段没有 volatile。加载方法的同步范围没有覆盖工作线程的整个生命周期。[E03](evidence/02-static-analysis/method-map.md), [E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl)

历史 Forge 修补后的输入中 SoundManager 对应 btj，匿名 Runnable 对应 btk。loadSoundSystem / func_148608_i / btj.i，reloadSoundSystem / func_148596_a / btj.a，unloadSoundSystem / func_148613_b / btj.b，描述符均为 ()V。Runnable.run 也是 ()V。loaded 对应 btj.f（boolean），sndSystem 对应 btj.e。历史反汇编中 load 在偏移 1 读取 f，在 24 启动线程。run 在 18 调用构造，在 30 通过 access$102 发布状态，在 54 设置音量。unload 在 1 检查 f，在 15 清理，在 20 清零。reload 在 1 调用 unload，在 5 调用 load，在 19 发布 Forge 事件。偏移属于历史补丁输入。[E03](evidence/02-static-analysis/method-map.md)

资源管理器注册监听器后会立即回调。另一次观测中，FMLClientHandler.finishMinecraftLoading 经资源刷新通知 SoundHandler，继而调用 reload 和 load。该路径在 [E04](evidence/03-race-observation/upstream.jsonl) 的独立运行中得到确认。

异步发布窗口存在于所审查的 Minecraft 设计中。所测环境的 Forge 启动资源通知能够触发该窗口。现有证据无法将 Forge、Paulscode、LWJGL 或驱动认定为唯一责任方。[E04](evidence/03-race-observation/upstream.jsonl)

**图 2** · [Mermaid](figures/02-original-race.zh-CN.mmd)

```mermaid
sequenceDiagram
  participant C as 客户端线程
  participant L as 加载线程 1
  participant L2 as 加载线程 2
  participant A as LWJGL / OpenAL
  C->>C: load 检查 loaded=false
  C->>L: 启动 Runnable 1
  L->>A: 创建 Context
  Note over L,C: loaded 尚未发布
  C->>C: reload，unload 看到 false（推导）
  C->>L2: 启动 Runnable 2（可能）
  L2->>A: created=true 时执行 create
  A-->>L2: IllegalStateException
  Note over L,L2: E02 显示重叠，E04 为独立上游记录
```

## 6. 竞争条件证据

[E02](evidence/03-race-observation/pre-fix.jsonl) 记录两个 Runnable 身份（3、46）和两个 SoundSystem 身份（4、47）。两个构造参数均指向管理器身份 1，身份值仅在该次运行内有效。加载线程 35、38 的事件发生重叠。第一次 AL 创建已返回，第二次在 Thread-9 失败。第二个加载线程进入时，第一个构造尚未返回。该历史运行缺少 load/reload 入口、loaded 快照及完整上游栈。图 2 的卸载分支属于静态推导。[E04](evidence/03-race-observation/upstream.jsonl) 在另一次运行中记录了监听器注册回调及后续通知，经 SoundHandler 到 reload 和 load，不能补填 [E02](evidence/03-race-observation/pre-fix.jsonl) 的缺失事件。跨线程事件顺序也无法单独证明完整的 happens-before 关系。

## 7. 修复方案

客户端 Coremod 转换 SoundManager 和 SoundManager$1。转换器核对方法形状，输入未知时返回原始字节。initializing 防止重复启动，reloadPending 记录重叠请求，generation 排除过期任务。Runnable 的原有尾部操作成功后才发布 loaded。失败时 finish(false) 清除就绪并阻止自动重建。辅助类在启动前及清理后检查 AL.isCreated，这属于 LWJGL 的 Java 层状态。

延迟任务通过 Minecraft 的 func_152344_a(Runnable) 调度，检查 Future 返回类型。执行权覆盖 unload 和 load。管理器监视器保护状态和执行权判断，外部调用对在释放锁后执行。原始 load 仍为 synchronized。操作期间的新请求更新 pending/generation，完成后继续处理。原 Forge 声音事件保留在重载路径中。清理无法确认时阻止新加载。[最终辅助类](../src/main/java/audiofix/Lifecycle.java)、[转换器](../src/main/java/audiofix/SoundManagerTransformer.java)、[E15](evidence/02-static-analysis/fix-review.md)。

独立 Coremod 保持游戏和音频库文件不变，无需替换音频引擎，可放入 Forge 的 mods 目录。未知类结构可能导致修复不生效，应检查 AudioFix 拒绝转换的日志。

**图 3** · [Mermaid](figures/03-fixed-lifecycle.zh-CN.mmd)

```mermaid
sequenceDiagram
  participant C as 客户端线程
  participant L as 加载线程
  participant A as LWJGL / OpenAL
  C->>C: begin, initializing=true
  C->>L: 启动原有 Runnable
  L->>A: create
  C->>C: reload, defer=true, pending=true
  L->>L: 成功后发布 loaded
  L->>C: 提交延迟任务
  C->>C: 检查 generation 并取得执行权
  C->>A: unload / destroy
  C->>L: 启动下次初始化
  L->>A: create
  Note over C,A: E05 在插桩运行中观测到此路径
```

### 02.9R 实际事件

| 毫秒 | 线程 | 事件 / 代际 |
|---:|---|---|
| 76.609 | Client thread | `begin` RETURN, generation=1 |
| 127.449 | Sound Library Loader | `run` ENTER, generation=1 |
| 367.829 | Thread-7 | `create` ENTER |
| 479.015 | Thread-7 | `create` RETURN |
| 654.273 | Client thread | `defer` RETURN, generation=2, pending=true |
| 746.912 | Sound Library Loader | `finish` ENTER, generation=2, loaded=true |
| 747.065 | Sound Library Loader | `submit` ENTER, generation=2 |
| 754.065 | Sound Library Loader | `submit` RETURN, generation=2 |
| 754.130 | Sound Library Loader | `finish` RETURN, generation=2, loaded=true |
| 754.154 | Sound Library Loader | `run` RETURN, generation=2 |
| 889.363 | Client thread | `run` ENTER |
| 1090.580 | Client thread | `destroy` ENTER |
| 1101.051 | Client thread | `destroy` RETURN |
| 1101.962 | Client thread | `begin` RETURN, generation=2 |
| 1102.226 | Sound Library Loader | `run` ENTER, generation=2 |
| 1303.615 | Thread-9 | `create` ENTER |
| 1325.964 | Thread-9 | `create` RETURN |
| 1704.018 | Sound Library Loader | `finish` ENTER, generation=2, loaded=true |
| 1704.075 | Sound Library Loader | `finish` RETURN, generation=2, loaded=true |
| 1704.090 | Sound Library Loader | `run` RETURN, generation=2 |
| 5443.505 | Client thread | `destroy` ENTER |
| 5458.395 | Client thread | `destroy` RETURN |

时间相对首条探针事件。ENTER 与 RETURN 分开记录，finish 进入不代表 Runnable 已完成。此处 Context 销毁仅指 Java 调用返回。管理器身份 5 和代际 1→2 属于本次运行，AL 事件未携带管理器身份。[E05](evidence/04-fix-validation/lifecycle.jsonl)。

**图 4** · [Mermaid](figures/04-lifecycle-state.zh-CN.mmd)

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Initializing: begin / 检查
  Initializing --> Initializing: reload 设置 pending，推进 generation
  Initializing --> Ready: 尾部成功，loaded=true
  Initializing --> Failed: 异常 / 隔离
  Ready --> Reloading: 取得执行权或有效排队代际
  Reloading --> Initializing: 确认清理后 load
  Reloading --> Failed: 清理或加载失败
  Ready --> Ready: pending 调度客户端任务
  Failed --> Failed: 阻止自动重试
  note right of Ready
    概念状态，pending 和执行权
    独立于 loaded 标志。
  end note
```

## 8. 修复方案演进

早期原型在音量和日志操作完成前发布 loaded。02.8R 发现该失败窗口及过期重载任务。02.8S 将发布移至成功尾部并加入代际检查。02.8T 发现持管理器锁清理可能带来锁顺序风险。02.8U 将外部 unload/load 移到该锁外，执行权仍覆盖两次调用。客户端队列仍可能先于管理器锁，原始清理也可能等待 Paulscode。尚无实际死锁证据，其他 Mod 的任意锁路径也未获证明。[E15](evidence/02-static-analysis/fix-review.md)



## 9. 修复验证

离线测试覆盖生命周期转换、并发请求、代际、失败路径及转换字节码。公开测试 27 项通过，使用两个合法外部类文件的 fullRegression 共 35 项通过，其中 8 项依赖这些文件。转换类使用 ASM CheckClassAdapter 和 BasicVerifier 检查。替身音频测试无法验证 Native 清理。[E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml)

02.7R 验证 Coremod 发现和目标识别，当时尚未修改字节码。02.9 转换两类并到达主菜单，未观察到目标竞争，退出超时后被强制终止，结果不确定。02.9R 使用不带 JDI/JDWP 的观测器，观察到 defer、清理、重启和正常退出。最外层创建和销毁各两次，观测到的最大初始化并发数为一。这是一次插桩执行，无法证明所有交错。[E05](evidence/04-fix-validation/lifecycle.jsonl), [E13](evidence/04-fix-validation/inconclusive.md)

02.10 复测从进入世界至退出请求为 62.98 分钟，包含暂停和世界切换。两轮关闭与打开世界成功。最外层 AL.create 和 AL.destroy 各七次，嵌套重载不重复计数。报告记录目标 OpenAL 错误为零、退出码为 0。从启动意图到退出记录约 64.20 分钟，实际活跃游玩时长未知。SoundManager 重载入口记录 7 次，包含启动阶段；脚本另记录 4 个重载测试阶段结束。进程采样与阶段标记见图 5。[E18](evidence/05-endurance-test/runtime-intervals.json) 首次运行发生 Windows 0xA 蓝屏，与音频或修复的关系未知。[E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E16](evidence/05-endurance-test/acceptance.md)

### 图 5 · 持续运行采样

![Process samples](figures/05-endurance.zh-CN.svg)

[绘图脚本](figures/render-endurance.py)

记录了播放调用和系统混音活动。用户报告基本听感与唱片机交互验收通过。完整曲目听感、全部空间和音量测试、所有重载条件尚未确认。REL-01 最小 Forge 启动无需测试 Mod 或 Java Agent，到达菜单、初始化音频并以 0 退出。REL-02 通过独立公开依赖构建，确认生产 JAR 条目与冻结产物一致。[E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E16](evidence/05-endurance-test/acceptance.md)

## 10. 结果与限制

结构性窗口和观测到的重复创建拒绝有证据支持。02.2 失败的精确上游原因仅获部分支持，02.5 和 02.9R 属于独立观测。修复在所观察交错和启动中有效，持续运行证据规模有限。GTNH、其他 Forge 版本及任意 Mod 组合尚未验证。其他 OpenAL 故障不在范围内。Java created=false 和调用次数配对无法证明 Native 无泄漏。进程内存与线程数仅为粗粒度采样。Windows 蓝屏与独立 JVM 崩溃均未确定原因。探针可能影响时序。[E01](evidence/01-original-error/error.txt), [E02](evidence/03-race-observation/pre-fix.jsonl), [E03](evidence/02-static-analysis/method-map.md), [E04](evidence/03-race-observation/upstream.jsonl), [E05](evidence/04-fix-validation/lifecycle.jsonl), [E06](evidence/05-endurance-test/process-samples.csv), [E07](evidence/05-endurance-test/al-events.csv), [E08](evidence/05-endurance-test/stages.jsonl), [E09](evidence/04-fix-validation/fullRegression.xml), [E10](evidence/04-fix-validation/test.xml), [E11](evidence/06-release-validation/artifact-comparison.json), [E12](evidence/06-release-validation/smoke-summary.md), [E13](evidence/04-fix-validation/inconclusive.md), [E14](evidence/01-original-error/other-crashes.md), [E15](evidence/02-static-analysis/fix-review.md), [E16](evidence/05-endurance-test/acceptance.md)

## 11. 复核与复现说明

从 [Beta 发布页](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta) 下载文件，核对 JAR SHA-256 为 3969d5709c2fd2be9d3b1b4c671d141b072330f6d356bec5160c272c7b574289。使用 Java 8 和 Gradle 8.7 Wrapper，运行 ./gradlew clean test jar（Windows 使用 gradlew.bat）。27 项公开测试不需要私有文件。完整 35 项测试按 [TEST-FIXTURES](../TEST-FIXTURES.md) 准备文件，再运行 ./gradlew fullRegression -PaudioFixFixtureRoot=<私有目录>。缺失文件会使任务失败。

审查上文链接的最终 Transformer 和 Lifecycle，比较 [E03](evidence/02-static-analysis/method-map.md) 方法表、[E02](evidence/03-race-observation/pre-fix.jsonl) 修复前事件与 [E05](evidence/04-fix-validation/lifecycle.jsonl) 修复后事件。时间相对各次运行的第一条探针事件。仅通过合法本地开发环境检查原始类，禁止再分发。初始化期间的资源重载可能暴露原始窗口，具体时序变化，尚无必现步骤。本文未执行新实验。

## 12. 结论

现有证据将 Java 异步初始化窗口与第二次 OpenAL 创建被拒绝联系起来。Audio Fix 保护该窗口，协调清理后延迟重载。离线、插桩和最小发布验证在所测范围内支持此设计。参见[项目](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix)、[发布页](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta)与[源码](../src/main/java/audiofix/)。

---

[证据目录](evidence/EVIDENCE-INDEX.md)

历史事件保留当时的 Legacy Audio Fix 类名。发布时仅更改命名。最小发布运行日志片段见 [E17](evidence/06-release-validation/smoke-log.txt)。
