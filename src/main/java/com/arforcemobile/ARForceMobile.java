package com.arforcemobile;

import com.arforcemobile.compat.ARFEvents;
import com.arforcemobile.compat.ARFMods;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * AR Force Mobile —— Fabric 1.21.1 移植版入口。
 *
 * 与 NeoForge 版的差别仅在装配层：
 *  - @Mod / ModLoadingContext.registerConfig → ClientModInitializer + ARFConfigSpec.load()
 *  - ModList → FabricLoader（ARFMods）
 *  - NeoForge.EVENT_BUS → Fabric API 事件（ARFEvents）
 * 所有渲染补丁（mixin）、环境判定、配置键与 /arforce 命令语义保持不变。
 */
public class ARForceMobile implements ClientModInitializer {

    public static final String MODID = "arforcemobile";

    private static final Logger LOGGER = LoggerFactory.getLogger("arforcemobile");

    /** true/false = 已能判定 Accelerated Rendering 是否加载；null = 此刻无法判定。 */
    private static Boolean isAcceleratedRenderingLoaded() {
        if (!ARFMods.allModsReady()) {
            return null;
        }
        return ARFMods.isLoaded("acceleratedrendering");
    }

    @Override
    public void onInitializeClient() {
        // 1) 配置：同名同键的 config/arforcemobile-client.toml，旧配置可直接沿用
        try {
            Path configDir = FabricLoader.getInstance().getConfigDir();
            ARForceConfig.SPEC.load(configDir.resolve("arforcemobile-client.toml"));
        } catch (Throwable t) {
            LOGGER.warn("[ARForceMobile] config bootstrap failed, using defaults: {}", t.toString());
        }

        // 2) 常开诊断（与上游一致）
        Boolean arLoaded = isAcceleratedRenderingLoaded();
        LOGGER.info("[ARForceMobile] JVM report: {} | AcceleratedRendering loaded: {}", ARSimArgs.jvmReport(),
                arLoaded == null ? "unknown" : arLoaded.toString());
        String sim = ARSimArgs.summary();
        if (sim != null) {
            LOGGER.info("[ARForceMobile] Sim/override state: {}", sim);
        }
        if (Boolean.FALSE.equals(arLoaded) && sim != null) {
            LOGGER.warn("[ARForceMobile] Accelerated Rendering is NOT loaded in this instance: every -Darforcemobile.* "
                    + "simulation argument has NO effect (all AR-side mixins were skipped). Put "
                    + "acceleratedrendering-*.jar back into mods/ before running tier/sim tests.");
        } else if (Boolean.FALSE.equals(arLoaded)) {
            LOGGER.info("[ARForceMobile] Accelerated Rendering not detected -> no AR-side patches active.");
        }

        // 3) /arforce 命令（内部有 isMobile 闸门，桌面执行会提示 mobile-only）
        ARFEvents.registerClientCommands(ARFClientCommands::register);

        // 3b) 1.3.30：进世界时一次性输出可定性诊断（默认只打几行日志，零运行期开销）
        ARFDiagnostics.init();

        // 4) 可选装配（均默认零开销，与上游一致）
        ARFIfLeakAutoRunner.init();
        ARFAutoEnter.init();
        if (ARBench.enabled()) {
            ARBench.init();
        }
        ARFProfilerBootstrap.init();
        ARFLightStartupListener.register();
    }
}
