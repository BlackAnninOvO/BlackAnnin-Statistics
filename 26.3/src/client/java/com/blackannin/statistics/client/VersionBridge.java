package com.blackannin.statistics.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import com.blackannin.statistics.BlackAnninsStatistics;

/**
 * Minecraft 26.x 小版本间的 API 差异桥：每条差异只在本类出现一次，
 * 其余源码在各 26.x 项目间保持一致（适配新版本时只需改这一个文件）。本文件对应 26.2–26.3。
 */
public final class VersionBridge {
    private VersionBridge() {}
    /**
     * 绘制槽位背景精灵（跨 26.2/26.3 的渲染管线 ABI 差异）。
     * 26.2 的 RenderPipeline 在 com.mojang.blaze3d.pipeline，
     * 26.3 迁到 com.mojang.renderpearl.api.pipeline，字段描述符不同，
     * 直接引用 RenderPipelines.GUI_TEXTURED 会在另一版本抛 NoSuchFieldError。
     * 本方法在运行时按当前版本取字段与方法，只缓存一次。
     */
    private static Method blitSlotMethod;
    private static Object guiTexturedPipeline;

    public static void blitSlotSprite(net.minecraft.client.gui.GuiGraphicsExtractor g,
                                      net.minecraft.resources.Identifier sprite,
                                      int x, int y, int width, int height) {
        try {
            if (blitSlotMethod == null) {
                Field field = net.minecraft.client.renderer.RenderPipelines.class.getField("GUI_TEXTURED");
                guiTexturedPipeline = field.get(null);
                Class<?> pipelineType = field.getType();
                // 找 blitSprite(RenderPipeline, Identifier, int, int, int, int)
                for (Method m : net.minecraft.client.gui.GuiGraphicsExtractor.class.getMethods()) {
                    if (m.getName().equals("blitSprite")
                            && m.getParameterCount() == 6
                            && m.getParameterTypes()[0] == pipelineType
                            && m.getParameterTypes()[1] == net.minecraft.resources.Identifier.class
                            && m.getParameterTypes()[2] == int.class) {
                        m.setAccessible(true);
                        blitSlotMethod = m;
                        break;
                    }
                }
                if (blitSlotMethod == null) {
                    throw new IllegalStateException("blitSprite 方法未找到");
                }
            }
            blitSlotMethod.invoke(g, guiTexturedPipeline, sprite, x, y, width, height);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // 渲染管线不可用时静默跳过：仅缺一个槽位背景框，不影响物品图标与统计显示
            if (blitSlotFailedLogged.compareAndSet(false, true)) {
                BlackAnninsStatistics.LOGGER.warn("[BAS] 槽位背景绘制不可用（不影响图标）", e);
            }
        }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean blitSlotFailedLogged =
            new java.util.concurrent.atomic.AtomicBoolean(false);



    /**
     * 左键/右键判断（跨 26.2/26.3 的鼠标按键编号差异）。
     * 26.3 起输入栈由 GLFW 迁移到 SDL，鼠标按键编号整体变化
     * （26.2：左=0 右=1 中=2；26.3：左=1 中=2 右=3）。
     * InputConstants.MOUSE_BUTTON_* 是编译期内联常量，不能直接引用，故运行时读取本版本的真实编号。
     */
    private static final int MOUSE_BUTTON_LEFT_CODE =
            mouseButtonCode("MOUSE_BUTTON_LEFT", InputConstants.MOUSE_BUTTON_LEFT);
    private static final int MOUSE_BUTTON_RIGHT_CODE =
            mouseButtonCode("MOUSE_BUTTON_RIGHT", InputConstants.MOUSE_BUTTON_RIGHT);

    private static int mouseButtonCode(String fieldName, int fallback) {
        try {
            return InputConstants.class.getField(fieldName).getInt(null);
        } catch (ReflectiveOperationException e) {
            return fallback;
        }
    }

    /** 是否左键点击。 */
    public static boolean isLeftClick(net.minecraft.client.input.MouseButtonEvent event) {
        return event.button() == MOUSE_BUTTON_LEFT_CODE;
    }

    /** 是否右键点击。 */
    public static boolean isRightClick(net.minecraft.client.input.MouseButtonEvent event) {
        return event.button() == MOUSE_BUTTON_RIGHT_CODE;
    }

    /** 当前显示的界面；无界面时为 null。 */
    public static Screen currentScreen(Minecraft mc) {
        return mc.gui.screen();
    }

    /** 打开界面（须在渲染线程调用）。 */
    public static void showScreen(Minecraft mc, Screen screen) {
        mc.setScreenAndShow(screen);
    }

    /** HUD 是否被隐藏（F1）。 */
    public static boolean hudHidden(Minecraft mc) {
        return mc.gui.hud.isHidden();
    }

    /** 翻译键是否存在于当前语言。 */
    public static boolean hasTranslation(String key) {
        return Language.getInstance().has(key);
    }

    /**
     * 客户端命令根节点。26.2 起 Fabric API 提供 attended 要求：
     * 命令只在玩家于本机确认执行时可用，服务器无法通过聊天点击事件诱导执行客户端命令。
     */
    public static LiteralArgumentBuilder<FabricClientCommandSource> clientRoot(String name) {
        return ClientCommands.literal(name).requires(FabricClientCommandSource::attended);
    }

    /**
     * 统计小窗切换键（F9，可在控件设置中修改）。
     * 26.2 与 26.3 的键码空间不同（GLFW → SDL）：InputConstants.Type 的枚举成员名不同，
     * 且 KEY_F9 是会被编译期内联的常量（26.2=300 / 26.3=66），单源码不能直接引用。
     * 三参构造器由各版本自行选择按键类型；键码在运行时从本版本的 InputConstants 读取。
     */
    public static KeyMapping toggleKey(KeyMapping.Category category) {
        return new KeyMapping("key.blackannins_statistics.toggle_session_hud", f9KeyCode(), category);
    }

    private static int f9KeyCode() {
        try {
            return InputConstants.class.getField("KEY_F9").getInt(null);
        } catch (ReflectiveOperationException e) {
            return InputConstants.KEY_F9; // 26.3 SDL 键码兜底（正常路径不可达：两版本均存在该常量）
        }
    }
}
