package com.blackannin.statistics.mixin.client;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 访问器：暴露 Screen#addRenderableWidget（protected），供标题屏入口按钮使用。
 * 目标方法擦除后的签名为 (GuiEventListener)GuiEventListener。
 */
@Mixin(Screen.class)
public interface ScreenAccessor {

    @Invoker("addRenderableWidget")
    GuiEventListener bas$addRenderableWidget(GuiEventListener widget);
}
