package com.blackannin.statistics.client;

import com.blackannin.statistics.BlackAnninsStatistics;
import java.lang.reflect.Field;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.LayeredDraw;

/**
 * Forge 51（MC 1.21.0）专用 HUD 挂点：该版本没有 AddGuiOverlayLayersEvent（事件空窗），
 * 直接把我们的层注入 vanilla {@link Gui#layers}（LayeredDraw.add 为 public；
 * 反射仅读取字段值，不做 final 写入）。与 Forge 52+ 的事件路径互斥，注入一次幂等。
 */
public final class VanillaHudLayerInjector {

    private static boolean injected;
    private static boolean tried;

    private VanillaHudLayerInjector() {}

    /** 每客户端 tick 调用；mc.gui 就绪后注入一次。已注入时为空操作。 */
    public static void injectIfNeeded() {
        if (injected || tried) {
            return;
        }
        // Forge 51/52 统一走注入：Forge 52 的 AddGuiOverlayLayersEvent 在 Gui 构造器
        // （Minecraft 构造）里就 post，早于 mod 的任何注册时机——事件路径永远收不到。
        // 直接把层挂进 vanilla layers 实例，行为与事件等价且无时序竞态。
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) {
            return;
        }
        tried = true;
        try {
            // 1) Gui.layers → 层容器实例（Forge 52 上实际是 ForgeLayeredDraw）
            Field guiField = null;
            for (Field f : Gui.class.getDeclaredFields()) {
                if (f.getType() == LayeredDraw.class) {
                    guiField = f;
                    break;
                }
            }
            if (guiField == null) {
                BlackAnninsStatistics.LOGGER.warn("未找到 Gui 的 LayeredDraw 字段，F9 常显降级为仅界面显示");
                return;
            }
            guiField.setAccessible(true);
            Object layersObj = guiField.get(mc.gui);

            // 2) Forge 52 的 ForgeLayeredDraw.add(Layer) 覆写会把层放进 Forge 的 order 表，
            //    而 resolveLayers 同步只在 Gui 构造器运行一次 → 后注入的层永不被渲染。
            //    因此直接写入父类 LayeredDraw 的内部渲染列表（Gui.render 遍历它，必生效）。
            Field listField = null;
            for (Field f : LayeredDraw.class.getDeclaredFields()) {
                if (f.getType() == java.util.List.class) {
                    listField = f;
                    break;
                }
            }
            if (listField == null) {
                BlackAnninsStatistics.LOGGER.warn("未找到 LayeredDraw 内部列表，F9 常显降级为仅界面显示");
                return;
            }
            listField.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.List<LayeredDraw.Layer> renderList =
                    (java.util.List<LayeredDraw.Layer>) listField.get(layersObj);
            renderList.add((graphics, deltaTracker) -> {
                if (Minecraft.getInstance().screen == null) {
                    SessionHud.render(graphics, true);
                }
            });
            injected = true;
            BlackAnninsStatistics.LOGGER.info("已注入 vanilla HUD 渲染列表，F9 常显可用");
        } catch (Throwable t) {
            BlackAnninsStatistics.LOGGER.warn("vanilla HUD 层注入失败，F9 常显降级为仅界面显示", t);
        }
    }
}
