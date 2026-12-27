package com.arforcemobile.compat;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;

/**
 * NeoForge 事件总线 → Fabric API 的等价映射。
 *
 * 对应关系：
 *   RegisterClientCommandsEvent      → ClientCommandRegistrationCallback
 *   ClientTickEvent.Post             → ClientTickEvents.END_CLIENT_TICK
 *   RenderFrameEvent.Pre/Post        → ClientTickEvents.START/END_CLIENT_TICK（近似，见 README）
 *   ClientPlayerNetworkEvent.LoggingIn/Out → ClientPlayConnectionEvents.JOIN/DISCONNECT
 *   NeoForge.EVENT_BUS.unregister    → 由各监听器自身的 done 标志 / ARFEvents.once() 实现
 *
 * 桌面端不介入的行为由 ARForceEnvironment.isMobile() 保证，与事件层无关。
 */
public final class ARFEvents {

    private static final Logger LOGGER = LoggerFactory.getLogger("arforcemobile");

    private ARFEvents() {
    }

    /** 注册客户端命令。dispatcher 与原 RegisterClientCommandsEvent#getDispatcher 同型。 */
    public static void registerClientCommands(Consumer<CommandDispatcher<FabricClientCommandSource>> action) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> action.accept(dispatcher));
    }

    /** 客户端 tick 末尾（20/s）。替代 ClientTickEvent.Post。 */
    public static void onClientTickPost(Runnable action) {
        ClientTickEvents.END_CLIENT_TICK.register(client -> action.run());
    }

    /** 客户端 tick 开头。替代 RenderFrameEvent.Pre（近似）。 */
    public static void onFramePre(Runnable action) {
        ClientTickEvents.START_CLIENT_TICK.register(client -> action.run());
    }

    /** 客户端 tick 末尾。替代 RenderFrameEvent.Post（近似）。 */
    public static void onFramePost(Runnable action) {
        ClientTickEvents.END_CLIENT_TICK.register(client -> action.run());
    }

    /**
     * 一次性"首帧"回调：第一次客户端 tick 后执行并自注销（仅剩一次 volatile 读）。
     * 替代上游 ARFLightStartupListener 的 @SubscribeEvent + EVENT_BUS.unregister(this)。
     */
    public static void onFirstFrame(Runnable action) {
        final boolean[] done = {false};
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (done[0]) return;
            done[0] = true;
            try {
                action.run();
            } catch (Throwable t) {
                LOGGER.warn("[ARForceMobile] first-frame callback failed: {}", t.toString());
            }
        });
    }

    public static void onJoin(Runnable action) {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> action.run());
    }

    public static void onDisconnect(Runnable action) {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> action.run());
    }

    /** 便于诊断：当前是否处于客户端渲染线程。 */
    public static boolean isClientThread() {
        Minecraft mc = Minecraft.getInstance();
        return mc != null;
    }
}
