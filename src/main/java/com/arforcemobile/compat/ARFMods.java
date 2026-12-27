package com.arforcemobile.compat;

import net.fabricmc.loader.api.FabricLoader;

/** 替代 NeoForge 的 ModList / ModLoadingContext。 */
public final class ARFMods {

    private ARFMods() {
    }

    public static boolean isLoaded(String modId) {
        try {
            return FabricLoader.getInstance().isModLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean allModsReady() {
        try {
            return FabricLoader.getInstance().getAllMods() != null
                    && !FabricLoader.getInstance().getAllMods().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String[] sodiumLike() {
        return new String[]{"sodium", "embeddium", "rubidium"};
    }
}
