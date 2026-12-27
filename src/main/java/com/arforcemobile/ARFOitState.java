package com.arforcemobile;

/**
 * OIT bypass 状态（Fabric 精简版）。
 *
 * 上游读取 Flywheel 的 Material / Transparency / WriteMask 判断 OIT 分组，用于
 * /arforce oit 与 InstancedDraw 的重分区。Fabric 精简版无 Flywheel，保留命令契约即可。
 */
public final class ARFOitState {

    private static volatile Boolean sessionOverride;

    private ARFOitState() {
    }

    public static void setSessionOverride(boolean enabled) {
        sessionOverride = enabled;
    }

    public static boolean flywheelOitBypass() {
        Boolean o = sessionOverride;
        if (o != null) return o;
        try {
            return ARForceConfig.flywheelOitBypass();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String diagnoseLine() {
        return "OIT counters unavailable (Flywheel path not present in this Fabric build)";
    }

    public static String statusLine() {
        return "OIT bypass = " + (flywheelOitBypass() ? "ON" : "OFF")
                + " (no-op: Flywheel unavailable)";
    }
}
