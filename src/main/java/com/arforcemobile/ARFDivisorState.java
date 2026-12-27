package com.arforcemobile;

/**
 * S5 divisor 状态（Fabric 精简版）。
 *
 * 上游本类深度绑定 Flywheel 1.0.6 的 GlVertexArray / PipelineCompiler / ShaderResult，
 * 用于把 instance 数据的 TBO 采样改成 GLES 原生 instanced vertex attribute。
 * 本 Fabric 移植面向的整合包不含 Flywheel / Create，故把该路径整体裁掉，
 * 仅保留 /arforce s5 与 /arforce ubo 的状态与回显，避免命令树缺失导致编译失败。
 *
 * 若以后要在带 Flywheel 的 Fabric 整合包里恢复此能力，需把上游
 * DivisorShaderPatchMixin / InstancedDrawDivisorMixin / InstancedDrawManagerMixin
 * 一并移植并替换这里的桩实现。
 */
public final class ARFDivisorState {

    private static volatile Boolean runtimeEnabled;
    private static volatile Boolean uboOverride;

    private ARFDivisorState() {
    }

    public static void setRuntimeEnabled(boolean enabled) {
        runtimeEnabled = enabled;
    }

    public static void setUboRuntimeOverride(boolean enabled) {
        uboOverride = enabled;
    }

    public static boolean effectiveEnabled() {
        Boolean r = runtimeEnabled;
        if (r != null) return r;
        try {
            return ARForceConfig.FLYWHEEL_TBO_DIVISOR.get();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String statusLine() {
        return "S5 divisor = " + (effectiveEnabled() ? "ON" : "OFF")
                + " | UBO dedup = " + (uboOverride == null
                        ? String.valueOf(safeUboDefault()) : uboOverride.toString())
                + " (Flywheel path unavailable in this Fabric build)";
    }

    private static boolean safeUboDefault() {
        try {
            return ARForceConfig.FLYWHEEL_UBO_DEDUP.get();
        } catch (Throwable ignored) {
            return true;
        }
    }
}
