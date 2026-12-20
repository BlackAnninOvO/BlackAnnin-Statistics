package com.blackannin.statistics.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import com.blackannin.statistics.BlackAnninsStatistics;
import com.blackannin.statistics.config.BasClientConfig;
import com.blackannin.statistics.session.SessionStats;
import com.blackannin.statistics.session.SessionTracker;
import com.blackannin.statistics.stat.StatSnapshot;
import com.blackannin.statistics.ui.UiFormat;

import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * "本次游玩"小窗：显示当前会话的实时增量统计（时长、放置、破坏、拾取、合成、死亡、击杀）。
 * 26.x：GUI 渲染进入"提取"模型（GuiGraphicsExtractor），绘字用 text()；
 * 按键分类为 KeyMapping.Category(Identifier)，显示名取语言键 key.category.<模组id>.hud；
 * 游戏画面路径走 HUD 层注册。
 *
 * <p>跨 26.2/26.3 兼容：① 用 {@code KeyMapping(String, int, Category)} 三参构造，不引用
 * {@code InputConstants.Type} 枚举（26.3 把 KEYSYM 改名 KEYBOARD）；② F9 键码用
 * {@code InputConstants.getKey("key.keyboard.f9").getValue()} 按名字解析——KEY_F9 是编译期常量
 * （26.2=298 GLFW / 26.3=66 SDL），直接引用会被内联，导致其中一个版本按键失效。</p>
 */
public final class SessionHud {
    private static final KeyMapping TOGGLE_KEY = new KeyMapping(
            "key.blackannins_statistics.toggle_session_hud",
            InputConstants.getKey("key.keyboard.f9").getValue(),
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BlackAnninsStatistics.MODID, "hud")));

    /** 是否额外显示在游戏画面上（F9 切换，默认关闭：仅界面打开时显示）。 */
    private static boolean showInGame = false;

    private SessionHud() {}

    static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_KEY);
    }

    /** 诊断：配置加载/重载（本类挂在 MOD 总线，可正确收到 FML 配置事件）。 */
    static void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getModId().equals(BlackAnninsStatistics.MODID)) {
            BlackAnninsStatistics.LOGGER.info("[BAS] 配置已加载");
        }
    }

    static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getModId().equals(BlackAnninsStatistics.MODID)) {
            BlackAnninsStatistics.LOGGER.info("[BAS] 配置已重载（修改应立即生效）");
        }
    }

    /** 游戏画面渲染路径：AddGuiOverlayLayersEvent 静态 BUS 监听（26.x 模型）。 */
    public static void onAddGuiOverlayLayers(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(
                Identifier.fromNamespaceAndPath(BlackAnninsStatistics.MODID, "session_hud"),
                (g, deltaTracker) -> {
                    if (Minecraft.getInstance().gui.screen() == null) {
                        render(g, true);
                    }
                });
    }

    /** 26.x 注册模型：键位/配置事件在构造器期经静态 BUS / getBus(modBus) 监听（见入口类）。 */
    public static void registerModBusListeners(net.minecraftforge.eventbus.api.bus.BusGroup modBus) {
        net.minecraftforge.client.event.RegisterKeyMappingsEvent.BUS.addListener(SessionHud::onRegisterKeys);
        net.minecraftforge.fml.event.config.ModConfigEvent.Loading.getBus(modBus).addListener(SessionHud::onConfigLoading);
        net.minecraftforge.fml.event.config.ModConfigEvent.Reloading.getBus(modBus).addListener(SessionHud::onConfigReloading);
    }

    /** 消费切换按键（由 ClientTick 驱动）：开启后小窗也会显示在游戏画面上。 */
    public static void consumeToggle() {
        while (TOGGLE_KEY.consumeClick()) {
            showInGame = !showInGame;
        }
    }

    /** F9 开关状态（游戏画面常显，默认关闭：仅界面打开时显示）。 */
    static boolean showInGame() {
        return showInGame;
    }

    static void render(GuiGraphicsExtractor g, boolean inGame) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden()) {
            return;
        }
        if (inGame && !showInGame) {
            return;
        }
        if (!BasClientConfig.SESSION_HUD_ENABLED.get()) {
            return;
        }
        SessionStats stats = SessionTracker.get().sessionStats();
        if (!stats.isActive()) {
            return;
        }
        long now2 = System.currentTimeMillis();
        StatSnapshot delta = stats.vanillaDelta();
        long placed = SessionTracker.get().sessionPlacedTotal();
        // 破坏 = 原版统计增量（生存/冒险） + 创造模式客户端确认增量（生存下后者恒为 0）
        long mined = stats.vanillaDeltaSum("minecraft:mined") + SessionTracker.get().sessionMinedTotal();
        long pickedUp = stats.vanillaDeltaSum("minecraft:picked_up");
        long crafted = stats.vanillaDeltaSum("minecraft:crafted");
        long deaths = delta.get("minecraft:custom", "minecraft:deaths");
        long mobKills = delta.get("minecraft:custom", "minecraft:mob_kills");

        var font = mc.font;
        String realTime = UiFormat.durationMillis(stats.realMillis(now2));
        String gameTime = UiFormat.time(delta.get("minecraft:custom", "minecraft:play_time"));
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        if (BasClientConfig.SESSION_HUD_SHOW_REAL_TIME.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.real").getString(), realTime});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_GAME_TIME.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.game").getString(), gameTime});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_PLACED.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.placed").getString(), String.valueOf(placed)});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_MINED.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.mined").getString(), String.valueOf(mined)});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_PICKED_UP.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.picked_up").getString(), String.valueOf(pickedUp)});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_CRAFTED.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.crafted").getString(), String.valueOf(crafted)});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_DEATHS.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.deaths").getString(), String.valueOf(deaths)});
        }
        if (BasClientConfig.SESSION_HUD_SHOW_MOB_KILLS.get()) {
            rows.add(new String[]{Component.translatable("gui.bas.session.mob_kills").getString(), String.valueOf(mobKills)});
        }
        String title = Component.translatable("gui.bas.session.title").getString();

        int lineH = 9;
        int pad = 3;
        int leftW = 0;
        for (String[] row : rows) {
            leftW = Math.max(leftW, font.width(row[0]));
        }
        int rightW = 0;
        for (String[] row : rows) {
            rightW = Math.max(rightW, font.width(row[1]));
        }
        int width = Math.max(font.width(title) + 4, pad * 3 + leftW + 8 + rightW);
        int height = pad * 2 + lineH * (rows.size() + 1);

        var corner = BasClientConfig.SESSION_HUD_CORNER.get();
        boolean right = corner == BasClientConfig.HudCorner.TOP_RIGHT || corner == BasClientConfig.HudCorner.BOTTOM_RIGHT;
        boolean bottom = corner == BasClientConfig.HudCorner.BOTTOM_LEFT || corner == BasClientConfig.HudCorner.BOTTOM_RIGHT;
        int x = right ? g.guiWidth() - width - 4 : 4;
        int y = bottom ? g.guiHeight() - height - 4 : 4;
        int opacity = java.lang.Math.floorMod(BasClientConfig.SESSION_HUD_BACKGROUND_OPACITY.get(), 101);
        if (opacity > 0) {
            int alpha = (int) (opacity / 100.0 * 255) << 24;
            g.fill(x, y, x + width, y + height, alpha);
        }
        g.text(font, title, x + pad, y + pad, 0xFFFFFF55);
        int rowY = y + pad + lineH;
        for (int i = 0; i < rows.size(); i++) {
            String[] row = rows.get(i);
            g.text(font, row[0], x + pad, rowY, 0xFFE0E0E0);
            g.text(font, row[1], x + width - pad - font.width(row[1]), rowY, 0xFFFFFFFF);
            rowY += lineH;
            if (i == 1) {
                int sepY = rowY - 2;
                g.fill(x + 2, sepY, x + width - 2, sepY + 1, 0x60AAAAAA);
            }
        }
    }
}
