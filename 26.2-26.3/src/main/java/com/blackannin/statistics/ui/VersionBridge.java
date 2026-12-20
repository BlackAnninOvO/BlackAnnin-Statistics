package com.blackannin.statistics.ui;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import javax.annotation.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import com.blackannin.statistics.BlackAnninsStatistics;

/**
 * 26.2 / 26.3 共用的渲染桥。
 *
 * <p>26.3 把 {@code RenderPipeline} 从 {@code com.mojang.blaze3d.pipeline} 迁移到了
 * {@code com.mojang.renderpearl.api.pipeline}。{@code RenderPipelines.GUI_TEXTURED} 字段名不变、
 * 但描述符（类型）改变，因此用 26.2 编译的字节码在 26.3 上会抛
 * {@code NoSuchFieldError: RenderPipelines.GUI_TEXTURED}；反之亦然。</p>
 *
 * <p>本类在运行期按字段的<b>实际类型</b>解析 {@code blitSprite} 并缓存为 {@link MethodHandle}，
 * 从而让同一个 jar 在 26.2 / 26.3 上都能工作，且源码中不再出现 {@code RenderPipelines} 的类型引用。
 * 解析只在首次使用时发生一次，后续调用经 JIT 可内联，无每帧反射开销。</p>
 */
final class VersionBridge {
    /** {@code RenderPipelines.GUI_TEXTURED} 的运行时值（类型随版本不同，故用 Object 承载）。 */
    private static final Object GUI_TEXTURED;
    /** {@code blitSprite(RenderPipeline, Identifier, int, int, int, int)} 的句柄。 */
    private static final MethodHandle BLIT_SPRITE;
    /** 解析失败时的原因（仅用于日志；失败时退化为不画槽位背景，不影响文字与图标本体）。 */
    @Nullable
    private static final String FAILURE;
    /** 绘制异常只记录一次，避免每帧刷屏。 */
    private static boolean reportedFailure;

    static {
        Object pipeline = null;
        MethodHandle handle = null;
        String failure = null;
        try {
            Class<?> pipelines = Class.forName("net.minecraft.client.renderer.RenderPipelines");
            java.lang.reflect.Field field = pipelines.getField("GUI_TEXTURED");
            pipeline = field.get(null);
            Class<?> pipelineType = field.getType();
            handle = MethodHandles.publicLookup().findVirtual(
                    GuiGraphicsExtractor.class,
                    "blitSprite",
                    MethodType.methodType(void.class, pipelineType, Identifier.class,
                            int.class, int.class, int.class, int.class));
        } catch (Throwable e) {
            failure = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        GUI_TEXTURED = pipeline;
        BLIT_SPRITE = handle;
        FAILURE = failure;
        if (failure != null) {
            BlackAnninsStatistics.LOGGER.warn("[BAS] 图标槽位绘制不可用（已降级为仅显示图标本体）: {}", failure);
        }
    }

    private VersionBridge() {}

    /** 画一个物品槽位背景（container/slot 精灵）。失败时静默跳过，不影响图标与文字。 */
    static void blitSlot(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int size) {
        if (BLIT_SPRITE == null) {
            return;
        }
        try {
            // 必须用 invoke 而非 invokeExact：GUI_TEXTURED 声明为 Object，
            // invokeExact 要求静态类型与 MethodType 精确匹配，会因 Object≠RenderPipeline 抛 WrongMethodTypeException。
            BLIT_SPRITE.invoke(g, GUI_TEXTURED, sprite, x, y, size, size);
        } catch (Throwable e) {
            // 单帧绘制失败不应中断整个列表渲染；仅首次记录 WARN 避免刷屏
            if (!reportedFailure) {
                reportedFailure = true;
                BlackAnninsStatistics.LOGGER.warn("[BAS] 槽位绘制失败（图标本体不受影响）", e);
            }
        }
    }
}
