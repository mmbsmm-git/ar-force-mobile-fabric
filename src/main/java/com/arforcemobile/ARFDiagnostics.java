package com.arforcemobile;

import com.arforcemobile.compat.ARFEvents;
import com.arforcemobile.compat.ARFMods;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.3.30：进世界时打印一次「一眼定性」报告。
 *
 * 之前的问题是静默失效：mixin 配置 required=false + defaultRequire=0，注入点找不到时不报错；
 * 门禁又可能被 probe 主动关掉。用户只看到 AR 那句「正运行在不受支持的环境内」，
 * 无法判断卡在哪一环。这里把关键事实集中成一行日志。
 */
public final class ARFDiagnostics {

    private static final Logger LOGGER = LoggerFactory.getLogger("arforcemobile");
    private static boolean done;

    private ARFDiagnostics() {}

    public static void init() {
        ARFEvents.onJoin(ARFDiagnostics::report);
    }

    private static void report() {
        if (done) return;
        done = true;

        String renderer = "<unavailable>";
        try {
            String r = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER);
            if (r != null) renderer = r.trim();
        } catch (Throwable ignored) {}

        boolean mobile = ARForceEnvironment.isMobile();
        boolean android = ARForceEnvironment.isAndroidRuntime();
        boolean autoEnable = ARForceConfig.mobileAutoEnable();
        boolean force = ARForceConfig.forceEnable();
        boolean plain = ARMapProbe.plainMapWorks();
        boolean persistent = ARMapProbe.persistentMapWorks();

        String arLoaded;
        try {
            arLoaded = String.valueOf(ARFMods.isLoaded("acceleratedrendering"));
        } catch (Throwable t) {
            arLoaded = "unknown";
        }

        String isAvailable;
        try {
            Class<?> cls = Class.forName("com.github.argon4w.acceleratedrendering.core.utils.AvailabilityUtils");
            isAvailable = String.valueOf(cls.getMethod("isAvailable").invoke(null));
        } catch (Throwable t) {
            isAvailable = "ERR:" + t.getClass().getSimpleName() + ":" + t.getMessage();
        }

        LOGGER.info("[ARForceMobile] ===== DIAG (on JOIN) =====");
        LOGGER.info("[ARForceMobile] renderer='{}' | mobile={} | androidRuntime={} | ARloaded={}",
                renderer, mobile, android, arLoaded);
        LOGGER.info("[ARForceMobile] mobile_auto_enable={} | force_enable={} | mapMode={}",
                autoEnable, force, ARMapMode.mode());
        LOGGER.info("[ARForceMobile] probes: plainMap={} persistentMap={} | AvailabilityUtils.isAvailable()={}",
                plain, persistent, isAvailable);
        LOGGER.info("[ARForceMobile] non-deterministic probe failures (throttled in log): "
                        + "glCreateBuffers=0 x{}, call-exception x{}",
                ARMapProbe.zeroBufferFailures(), ARMapProbe.probeCallFailures());

        if (!mobile) {
            LOGGER.warn("[ARForceMobile] >>> VERDICT: not detected as mobile. All patches are inert. "
                    + "Fix: -Darforcemobile.forceMobile=true (or check the renderer string above).");
        } else if (!autoEnable && !force) {
            LOGGER.warn("[ARForceMobile] >>> VERDICT: mobile_auto_enable=false. "
                    + "Fix: set true in config/arforcemobile-client.toml or -Darforcemobile.mobileAutoEnable=true.");
        } else if (!plain && !persistent && !ARMapMode.isForceClient() && !force) {
            int zero = ARMapProbe.zeroBufferFailures();
            int calls = ARMapProbe.probeCallFailures();
            if (zero > 0 || calls > 0) {
                LOGGER.warn("[ARForceMobile] >>> VERDICT: probes never got a deterministic result "
                        + "(glCreateBuffers=0 x{}, call-exception x{}) -> GL context / function pointers "
                        + "not ready; the safety gate keeps AR off. This is NOT 'driver rejected mapping'. "
                        + "Check whether the GL context exists at JOIN, then retry; "
                        + "-Darforcemobile.mapMode=client or -Darforcemobile.forceEnable=true for A/B.", zero, calls);
            } else {
                LOGGER.warn("[ARForceMobile] >>> VERDICT: both map probes reported no usable mapping "
                        + "-> this mod itself disabled AR (safety gate against SIGSEGV). "
                        + "Fix: -Darforcemobile.mapMode=client (tier-2) or "
                        + "-Darforcemobile.forceEnable=true (unconditional, risky).");
            }
        } else if (!"true".equals(isAvailable)) {
            LOGGER.warn("[ARForceMobile] >>> VERDICT: isAvailable() still false although the gate should allow AR. "
                    + "If the '[ARForceMobile] AvailabilityUtils mixin applied (gate reachable)' line is MISSING, "
                    + "the mixin was never applied (check mod load order / mixin config / AR jar version).");
        } else {
            LOGGER.info("[ARForceMobile] >>> VERDICT: AR gate reports available. "
                    + "If the 'not_available' chat message still appears, paste latest.log for the JOIN sequence.");
        }
        LOGGER.info("[ARForceMobile] ===== END DIAG =====");
    }
}
