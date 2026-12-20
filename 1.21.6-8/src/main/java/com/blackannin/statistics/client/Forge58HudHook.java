package com.blackannin.statistics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

import com.blackannin.statistics.BlackAnninsStatistics;

/**
 * Forge 58+（MC 1.21.8+）HUD 层注册钩子。
 *
 * <p>必须是独立顶层类：Forge 56/57（MC 1.21.6/1.21.7）**没有** AddGuiOverlayLayersEvent。
 * 该引用若留在会被 @Mod.EventBusSubscriber 注解扫描的类（SessionHud）里，EventBus 扫描
 * getDeclaredMethods 时解析合成 lambda 的参数类型就会 NoClassDefFoundError，
 * 导致整个 mod 加载失败（1.21.6 实机崩溃）。本类只在 Class.forName 检测通过后才被加载。</p>
 */
public final class Forge58HudHook {

    private Forge58HudHook() {}

    public static void register(BusGroup modBus) {
        AddGuiOverlayLayersEvent.getBus(modBus).addListener(event ->
                event.getLayeredDraw().add(
                        ResourceLocation.fromNamespaceAndPath(BlackAnninsStatistics.MODID, "session_hud"),
                        (g, deltaTracker) -> {
                            if (Minecraft.getInstance().screen == null) {
                                SessionHud.render(g, true);
                            }
                        }));
    }
}
