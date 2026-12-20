package com.blackannin.statistics.ui;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import com.blackannin.statistics.BlackAnninsStatistics;

/**
 * 列表图标（26.x）。
 *
 * <p>26.x 起注册表条目的默认数据组件不再于注册时绑定，而由 {@code DataComponentInitializers}
 * 在资源重载/进世界阶段回填。因此标题屏阶段调用 {@code Holder.Reference.components()} 会抛
 * {@code NullPointerException: Components not bound yet}（{@code new ItemStack(item)} 即触发）。</p>
 *
 * <p>注意 {@code Holder.isBound()} 只表示"条目已注册"，不能用它判断组件是否可用，必须用
 * {@code areComponentsBound()}。未绑定阶段本类用直通 Holder 携带默认 ITEM_MODEL 构造图标：
 * 26.x 中物品的默认模型 id 恒等于其注册 id（原版 Items 与 NeoForge 注册路径均如此），
 * 故标题屏也能显示正确图标，且不改动任何全局注册表状态（进世界后由原版正常绑定覆盖）。</p>
 */
public final class ItemIcons {
    /** 构造失败的物品：不再重试，避免每次刷新重复抛异常。 */
    private static final Set<Item> UNSUPPORTED = Collections.newSetFromMap(new IdentityHashMap<>());

    private ItemIcons() {}

    /** 物品图标；无法构造时返回 null（该行退化为纯文字，不影响名称与数值）。 */
    @Nullable
    public static ItemStack ofItem(Item item) {
        if (item == null || item == Items.AIR || UNSUPPORTED.contains(item)) {
            return null;
        }
        try {
            Holder<Item> holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
            if (holder.areComponentsBound()) {
                return new ItemStack(holder, 1);
            }
            // 未绑定阶段：绕开 holder.components()，直接给出渲染所需的最小组件集
            var id = BuiltInRegistries.ITEM.getKey(item);
            return new ItemStack(Holder.direct(item, DataComponentMap.builder()
                    .set(DataComponents.ITEM_MODEL, id)
                    .set(DataComponents.ITEM_NAME, net.minecraft.network.chat.Component.translatable(item.getDescriptionId()))
                    .build()), 1);
        } catch (RuntimeException e) {
            UNSUPPORTED.add(item);
            BlackAnninsStatistics.LOGGER.warn("[BAS] 物品图标不可用: {}",
                    BuiltInRegistries.ITEM.getKey(item), e);
            return null;
        }
    }

    /** 方块的物品形态图标；方块没有物品形态（火/传送门等）时返回 null。 */
    @Nullable
    public static ItemStack ofBlock(Block block) {
        Item item = block.asItem();
        return item == Items.AIR ? null : ofItem(item);
    }

    /** 无物品形态的方块没有可渲染的物品模型：在槽位内以方块地图色色块近似外观。 */
    public static void drawBlockIcon(GuiGraphicsExtractor g, Block block, int x, int y, int size) {
        int color = 0xFF000000 | (block.defaultMapColor().col & 0xFFFFFF);
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, color);
    }
}
