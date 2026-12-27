# AR Force Mobile — Fabric 1.21.1 适配版

把 [`DreamRealm-Dev/ar-force-mobile`](https://github.com/DreamRealm-Dev/ar-force-mobile)（**NeoForge 1.21.1 / client-side / MIT**）移植到 Fabric 1.21.1，用于解决
「加速渲染正运行在不受支持的环境中，加速渲染将不会生效」这条聊天提示。

上游版本：`1.3.29`（`build/libs/ar-force-mobile-1.3.29.jar` 同版）。
目标整合包：MC 1.21.1 + Fabric Loader 0.20.1 + `acceleratedrendering-1.0.11-1.21.1-alpha-fabric.1.jar`。

---

## 为什么在 Fabric 上能生效

上游 53 个 mixin 中，**20 个的目标是 `com.github.argon4w.acceleratedrendering.*`**。
逐个与包内 `acceleratedrendering-1.0.11-1.21.1-alpha-fabric.1.jar` 的类表比对，**20/20 全部命中**：
reFabricated（Fabric 移植版）与原版共用同一套包名/类名，只是装配层不同。因此核心补丁原样可用。

| 补丁 | 作用 |
|---|---|
| `AvailabilityUtilsMixin` | 绕过 `GL_RENDERER` 对 MobileGlues / gl4es / LTW 的黑名单 |
| `ForceBaseVertexMixin` | 强制 BASEVERTEX 绘制 + SSBO 原子重写 |
| `CoreFeatureMixin` | 手机端热注入 `force_translucent_acceleration=DISABLED`、`debug_context=DISABLED` |
| `ImmutableBuffer*`/`MappedBuffer*`/`MutableBuffer*` | GLES 上缓冲映射与存储标志的兼容处理 |
| `ComputeShader*`/`Gl*`/`BaseVertex*` | compute shader 加载、GL 句柄与合批路径修补 |
| `Accelerated*FeatureMixin` | 实体/物品/文本加速分项开关 |
| `If*Mixin` | AR × ImmediatelyFast 泄漏修复 |

## 装配层改了什么

新增 `com.arforcemobile.compat` 三个类，把 NeoForge API 换成等价实现：

| 上游 | Fabric 版 |
|---|---|
| `ModList` / `ModLoadingContext` | `ARFMods` → `FabricLoader` |
| `ModConfigSpec` | `ARFConfigSpec`：同名同键的极简 TOML 层，`config/arforcemobile-client.toml` 旧文件直接沿用 |
| `NeoForge.EVENT_BUS` / `@SubscribeEvent` | `ARFEvents` → `ClientCommandRegistrationCallback`、`ClientTickEvents`、`ClientPlayConnectionEvents` |
| `@Mod` | `ClientModInitializer` |
| `neoforge.mods.toml` | `fabric.mod.json` |

事件对应关系：`RegisterClientCommandsEvent` → `ClientCommandRegistrationCallback`；
`ClientTickEvent.Post` → `ClientTickEvents.END_CLIENT_TICK`；
`ClientPlayerNetworkEvent.LoggingOut` → `ClientPlayConnectionEvents.DISCONNECT`；
`RenderFrameEvent.Pre/Post` → `ClientTickEvents.START/END_CLIENT_TICK`（**近似，见下方限制**）；
`RenderFrameEvent.Pre` 的一次性启动监听 → `ARFEvents.onFirstFrame`（内部自注销）。

## 裁掉了什么

上游有 20 个 mixin 深度绑定 **Flywheel 1.0.6 / Create**（`dev.engine_room.flywheel.*`、`com.simibubi.create.*`），
以及 4 个支撑类（`ARFDivisorState`、`ARFLightState`、`ARFOitState`、`ARFMemCompare`）。
本整合包不含 Flywheel / Create，故把这部分整体裁掉，改为 3 个轻量同名桩类保留 `/arforce` 命令契约。

原 `arforcemobile.mixins.json` 的 49 项 → 保留 **30 项**，另加 `arforcemobile.immediatelyfast.mixins.json` 的 3 项。
两个配置都是 `required:false` / `defaultRequire:0`，目标类缺失时静默跳过，不会因缺 mod 而崩。

## 构建

需要 JDK 21（Gradle 9.4.0 / Fabric Loom 1.16.3）。`libs/` 下已放好三个与目标整合包版本一致的编译期 jar。

```bash
./gradlew build
# 产物：build/libs/ar-force-mobile-fabric-1.3.29+fabric-1.21.1.jar  (145,632 bytes)
```

**已在 GitHub Actions 实跑通过**（`Build & report`，每次构建把完整日志贴到本仓库 issue #1，便于 API 读取）。
可直接下载编译好的 jar：
https://github.com/mmbsmm-git/ar-force-mobile-fabric/releases/tag/v1.3.29-fabric

把产物丢进 `mods/`，与 `acceleratedrendering` 一起装，用 MobileGlues 启动。
`fabric.mod.json` 里 `depends` 只要求 `fabric-api`，对 `acceleratedrendering` 是 `suggests`，
与上游「可选依赖，未装时静默跳过」一致。

## 命令与配置

`/arforce status`、`s5 on|off|status`、`ubo on|off`、`light tri_linear|off`、
`oit on|off`、`ifleak status|fix on|off|reset`、`gui|text|modernui|translucent on|off|status`
全部保留。桌面环境执行会回 `mobile-only`。

配置文件 `config/arforcemobile-client.toml`，键名与上游完全一致（25 个键，含
`mobile_auto_enable`、`draw_method`、`disable_translucent_acceleration` 等）。
`-Darforcemobile.*` 模拟/诊断参数不变。

## 已知限制

1. **已通过真实 Gradle 构建，但未做手机端实机启动验证**：本适配在 GitHub Actions 上完成编译、
   access widener 校验与 remapJar，产出可用 jar。首次使用建议先看 `latest.log` 里
   `[ARForceMobile] Renderer = ... -> mobile=true` 与 AR 的 `NATIVE_BATCHED` 一类日志。
   构建期有几个 `Cannot remap ...` 提示，来自整合包现有 mod 的 mixin 重映射检查，不影响本 jar。
2. **帧事件是 tick 近似**：Fabric API 没有 `RenderFrameEvent` 的帧头/帧尾钩子，
   `ARBench`（默认关）与 `ARFProfilerBootstrap`（默认关）的帧周期采样改挂在客户端 tick 上。
   这两个诊断模块的数值口径与上游不同，**不要拿来做 A/B 对比**；核心渲染补丁不受影响。
3. **Flywheel/Create 路径缺失**：`/arforce s5`、`light`、`oit` 在无 Flywheel 时是 no-op
   （命令仍可调用并回显状态）。要恢复需连同上游那 20 个 mixin 一起移植。
4. **实验性质不变**：上游自己标注性能数据方差约 ±10%、部分功能为设计稿，本移植照单全收。
5. 上游 AR 官方立场是「需要 OpenGL 4.6、移动设备不受支持」，本 mod 属于社区绕过方案，
   出问题不要向 AR 作者反馈。

## 构建期适配要点（供维护）

从 NeoForge 1.21.1 迁到 Fabric 1.21.1 时踩过并已修掉的坑：

| 问题 | 处理 |
|---|---|
| `gradlew` 是 CRLF（`/bin/sh^M: bad interpreter`） | 统一转 LF |
| `CommandSourceStack` vs `FabricClientCommandSource` | 改用 `ClientCommandManager.literal` + `source.sendFeedback/sendError` |
| Mixin AP 报 "Unable to locate obfuscation mapping"（第三方目标） | 第三方目标 mixin 加 `@Mixin(remap = false)`；禁用 Mixin AP，由 Loom `remapJar` 处理 MC 描述符 |
| `Cannot access class_1921` / `class_293` | 编译期 jar 从 `compileOnly` 改为 `modCompileOnly`，让 Loom 重映射到 named |
| `sortOnUpload has private access in RenderType` | 加 `arforcemobile.accesswidener`，`accessible field ... sortOnUpload Z` |
| Loom 报 "Mod was built with a newer version of Loom" | 统一 Loom 1.16.3 + Gradle 9.4.0；把 ImmediatelyFast 编译期 jar 的 `Fabric-Loom-Version` 元数据规范化到 1.16.3（仅编译期 jar，不影响运行时） |

## 许可

MIT，与上游一致（见 `LICENSE`）。

## 1.3.30：「装了没用」怎么定性

进一次世界，看 `logs/latest.log` 里 `[ARForceMobile] ===== DIAG (on JOIN) =====` 这一段。它把
renderer、mobile 判定、两个 map probe、`AvailabilityUtils.isAvailable()` 的真实返回值和
`>>> VERDICT` 结论集中打印，用来区分下面四种完全不同的"没用"：

| 现象 | 真因 | 处理 |
|---|---|---|
| 完全没有 `[ARForceMobile]` 任何日志 | mod 没加载 / 不是客户端 | 确认 jar 在 `mods/`、`environment=client` |
| 有 JVM report 但无 `AvailabilityUtils mixin applied (gate reachable)` | mixin 未应用（配置 `required:false`+`defaultRequire:0` 会静默跳过注入点） | 核对 AR jar 版本 `1.0.11-1.21.1-alpha-fabric.1`；贴日志 |
| `mobile=false` | `GL_RENDERER` 不含 `MobileGlues/gl4es/LTW/Adreno/Mali` 等关键字 | 1.3.30 已加 Android 运行时兜底；仍失败用 `-Darforcemobile.forceMobile=true` |
| 两个 probe 都 false | **本 mod 自己**把 AR 关了（防 SIGSEGV 安全闸） | `-Darforcemobile.mapMode=client` 走 tier-2，或 `-Darforcemobile.forceEnable=true` 无条件放行（有崩溃风险） |

关键背景：AR 那句 `加速渲染正运行在不受支持的环境中` 由 `AvailabilityUtils.isAvailable()` 决定。
绕过黑名单（旧版思路）只解决一半——上游 1.3.x 改成**分级门禁**：probe 全失败时会主动
`setReturnValue(false)`，于是提示照旧出现，看起来像"修复没用"。1.3.30 新增的
`force_enable`（配置或 `-Darforcemobile.forceEnable=true`）就是用来跳过这道门禁做一次 A/B 的。

> 强制放行不等于安全：GLES 上若 `glMapNamedBufferRange(0xC2)` 真的返回 NULL，
> AR 首次实体渲染会 `memPutFloat(0)` → SIGSEGV。先用 `-Darforcemobile.mapMode=client`
> （tier-2 客户端内存 + INDIRECT 安全闸），确认能进世界再考虑强制放行。

## 1.3.31：日志刷屏修复

旧版会在 `glCreateBuffers returned 0`（GL 上下文/函数指针未就绪）或探针调用抛异常时，
**每次重试都打一条 WARN**（异常路径带整段堆栈）。由于这两类属于 B3 定义的
「非确定性失败」、按设计必须不缓存并下次重试，`isAvailable()` 一旦被高频调用就会刷屏。

1.3.31 只限流日志、**不改判定语义**：首次打一条完整 WARN，之后每 60 秒最多一条
`xN since first failure (throttled summary)`；`glCreateBuffers=0` 与 `call-exception`
各有独立计数与时间闸。DIAG 段会额外打印真实失败次数，并据此区分两种完全不同结论：

- 计数 > 0 → 探针**根本没测成**（GL 环境未就绪），不是"驱动不支持映射"
- 计数 = 0 → 驱动确实返回了不可用结果，安全闸主动关 AR

所以旧日志刷屏本身就是一条线索：它说明探针一直卡在"上下文没就绪"，
而不是 AR 被黑名单拦下，也不是设备不支持映射。
