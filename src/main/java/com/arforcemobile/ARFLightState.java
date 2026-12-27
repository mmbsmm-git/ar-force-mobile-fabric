package com.arforcemobile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * I1 光照档状态（Fabric 精简版）。
 *
 * 上游通过 Flywheel 的 NeoForgeFlwConfig / LightSmoothness / PipelineCompiler 在启动期
 * 把 lightSmoothness 降到 tri_linear。本 Fabric 移植面向的整合包不含 Flywheel，
 * 因此不触碰任何 Flywheel 类，仅保留 /arforce light 的状态与回显；配置键
 * flywheel_light_smoothness 仍可读写，但在没有 Flywheel 时是 no-op。
 */
public final class ARFLightState {

    private static final Logger LOGGER = LoggerFactory.getLogger("arforcemobile");

    private static volatile String appliedName;
    private static volatile String sessionOverride;
    private static volatile String lastError;
    private static boolean startupApplied;

    private ARFLightState() {
    }

    /** 客户端首帧调用一次；无 Flywheel 时直接返回。 */
    public static void applyAtStartup() {
        if (startupApplied) return;
        startupApplied = true;
        if (!ARForceEnvironment.isMobile()) return;
        String want = ARForceConfig.flywheelLightSmoothness();
        if ("off".equals(want)) return;
        LOGGER.info("[ARForceMobile] lightSmoothness '{}' requested but Flywheel is unavailable "
                + "in this Fabric build (no-op)", want);
        lastError = "flywheel not available";
    }

    public static boolean setRuntime(String mode) {
        String want = "tri_linear".equals(mode) ? "tri_linear" : "off";
        sessionOverride = "off".equals(want) ? null : want;
        appliedName = "off".equals(want) ? null : want;
        LOGGER.info("[ARForceMobile] lightSmoothness runtime switch -> {} (no-op: Flywheel unavailable)", want);
        return false;
    }

    public static String readback() {
        return "unavailable";
    }

    public static String statusLine() {
        return "light = unavailable (Flywheel path not present in this Fabric build)"
                + " | applied=" + (appliedName == null ? "none" : appliedName)
                + " | toml=" + ARForceConfig.flywheelLightSmoothness()
                + " | sessionOverride=" + (sessionOverride == null ? "none" : sessionOverride)
                + (lastError == null ? "" : " | lastError=" + lastError);
    }
}
