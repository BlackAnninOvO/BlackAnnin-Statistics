package com.blackannin.statistics;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

import com.blackannin.statistics.config.BasClientConfig;

/**
 * 通用入口（Forge 1.21.6+：构造器注入 FMLJavaModLoadingContext，ModLoadingContext.get() 已废弃）。
 * 本模组全部功能都在客户端实现（见 {@link BlackAnninsStatisticsClient}）：
 * 装在专用服务器上时不会有任何行为——不监听、不采集、不保存玩家数据。
 * 仅注册 CLIENT 配置（专用服务器上 CLIENT 类型配置本就不会加载）。
 */
@Mod(BlackAnninsStatistics.MODID)
public class BlackAnninsStatistics {
    public static final String MODID = "blackannins_statistics";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BlackAnninsStatistics(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.CLIENT, BasClientConfig.SPEC);
        // 1.21.6+：配置界面统一经 MinecraftForge.registerConfigScreen 注册（内部走扩展点，
        // 需在模组构造器内调用以获得活跃的 ModLoadingContext；dist 守卫保证专用服务器不触碰客户端类）。
        if (FMLEnvironment.dist == Dist.CLIENT) {
            // 客户端初始化：生命周期事件经 FMLClientSetupEvent.getBus(modBus) 显式监听
            // （EventBus 7 下 @Mod.EventBusSubscriber 注解扫描对 setup 事件不生效）。
            var modBus = context.getModBusGroup();
            net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent.getBus(modBus).addListener(event ->
                    BlackAnninsStatisticsClient.onClientSetup(event, modBus));
            // HUD 层：构造期注册（Gui 在 Minecraft 构造器内构建，其构造器末尾 post 该事件——
            // 放到 client setup 里注册永远收不到）。Forge 56/57 无此事件类，守护跳过（仅界面显示）。
            try {
                Class.forName("net.minecraftforge.client.event.AddGuiOverlayLayersEvent", false,
                        BlackAnninsStatistics.class.getClassLoader());
                com.blackannin.statistics.client.Forge58HudHook.register(modBus);
            } catch (ClassNotFoundException ignored) {
                LOGGER.info("此 Forge 版本无 AddGuiOverlayLayersEvent（MC 1.21.6/1.21.7），小窗仅在界面打开时显示");
            }
            MinecraftForge.registerConfigScreen(com.blackannin.statistics.ui.BasConfigScreen::new);
        }
    }
}
