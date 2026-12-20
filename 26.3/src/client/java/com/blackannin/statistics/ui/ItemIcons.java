package com.blackannin.statistics.ui;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import com.blackannin.statistics.BlackAnninsStatistics;

/**
 * 列表图标（26.x）。
 * 26.x 起物品组件要等世界加载后才绑定，在那之前构造 ItemStack 会抛异常；组件初始化器还会
 * 查询动态注册表里的标签（如防火组件读取 damage_type/is_fire），而动态注册表同样到世界加载时才存在。
 * 图标只依赖物品模型与名称，与这些组件无关，因此标题屏首次需要图标时，本类提前绑定一次：
 * 先按原版流程用初始化器构建真实组件，若仍依赖尚未加载的动态注册表（如 trim_material），
 * 则退化为空组件绑定。进世界后原版会按存档数据重新绑定组件，覆盖这里的近似值。
 */
public final class ItemIcons {
    /** 构造失败的物品（组件初始化器依赖世界数据的模组物品）：不再重试，避免每次刷新重复抛异常。 */
    private static final Set<Item> UNSUPPORTED = Collections.newSetFromMap(new IdentityHashMap<>());

    /** 提前绑定只尝试一次：失败后世界外暂不显示图标，进世界后由原版绑定即恢复。 */
    private static boolean earlyBindFailed;

    private ItemIcons() {}

    /** 物品图标；组件不可用时返回 null（行退化为纯文字）。 */
    @Nullable
    public static ItemStack ofItem(Item item) {
        if (UNSUPPORTED.contains(item) || !ensureComponentsBound(item)) {
            return null;
        }
        try {
            return new ItemStack(item);
        } catch (RuntimeException e) {
            UNSUPPORTED.add(item);
            BlackAnninsStatistics.LOGGER.warn("[BAS] 物品图标不可用: {}", BuiltInRegistries.ITEM.getKey(item), e);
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
        int color = 0xFF000000 | block.defaultMapColor().col;
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, color);
    }

    private static boolean ensureComponentsBound(Item item) {
        if (BuiltInRegistries.ITEM.wrapAsHolder(item).areComponentsBound()) {
            return true;
        }
        bindComponentsEarly();
        return BuiltInRegistries.ITEM.wrapAsHolder(item).areComponentsBound();
    }

    /** 渲染线程执行；与原版 RegistryDataCollector#updateComponents 同一流程。 */
    private static void bindComponentsEarly() {
        if (earlyBindFailed) {
            return;
        }
        long start = System.nanoTime();
        boolean exact;
        try {
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                    .build(new TolerantRegistries())
                    .forEach(DataComponentInitializers.PendingComponents::apply);
            exact = true;
        } catch (RuntimeException e) {
            // 初始化器仍依赖尚未加载的动态注册表：退化为空组件，仅保证图标与名称可用
            exact = false;
            bindMinimalComponents();
        }
        BlackAnninsStatistics.LOGGER.debug("[BAS] 物品组件已提前绑定（世界外图标可用，精确={}），耗时 {} ms",
                exact, (System.nanoTime() - start) / 1_000_000);
    }

    /**
     * 兜底：按"名称 + 默认模型"绑定最小组件集（其余行为类组件以进世界后原版绑定为准）。
     * 图标依赖 ITEM_MODEL、显示名依赖 ITEM_NAME，两者都可由注册 id 直接得出。
     */
    private static void bindMinimalComponents() {
        BuiltInRegistries.ITEM.listElements().forEach(holder -> {
            if (holder.areComponentsBound()) {
                return;
            }
            Item item = holder.value();
            holder.bindComponents(DataComponentMap.builder()
                    .set(DataComponents.ITEM_NAME, Component.translatable(item.getDescriptionId()))
                    .set(DataComponents.ITEM_MODEL, BuiltInRegistries.ITEM.getKey(item))
                    .build());
        });
    }

    /**
     * 静态注册表的访问视图：查询缺失标签时返回空集合而不是抛异常。
     * 物品组件初始化器里的标签只影响行为（防火/附魔适用性等），与图标和名称无关。
     */
    private static final class TolerantRegistries implements HolderLookup.Provider {
        private final List<HolderLookup.RegistryLookup<?>> lookups;

        @SuppressWarnings({"unchecked", "rawtypes"})
        TolerantRegistries() {
            // Registry 自身即 RegistryLookup，包一层只改标签查询行为
            this.lookups = BuiltInRegistries.REGISTRY.stream()
                    .<HolderLookup.RegistryLookup<?>>map(registry ->
                            new TolerantLookup((HolderLookup.RegistryLookup<?>) registry))
                    .toList();
        }

        @Override
        public Stream<ResourceKey<? extends Registry<?>>> listRegistryKeys() {
            return lookups.stream().map(HolderLookup.RegistryLookup::key);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
            Optional<HolderLookup.RegistryLookup<T>> found = lookups.stream()
                    .filter(lookup -> lookup.key().equals(key))
                    .map(lookup -> (HolderLookup.RegistryLookup<T>) lookup)
                    .findFirst();
            // 动态注册表（damage_type 等）此时尚未加载：给出空视图，使标签查询得到空集合
            return found.isPresent() ? found : Optional.of(new EmptyLookup<>(key));
        }
    }

    /** 尚未加载的注册表：没有任何元素与标签。 */
    private record EmptyLookup<T>(ResourceKey<? extends Registry<? extends T>> key)
            implements HolderLookup.RegistryLookup<T> {

        @Override
        public com.mojang.serialization.Lifecycle registryLifecycle() {
            return com.mojang.serialization.Lifecycle.experimental();
        }

        @Override
        public Stream<Holder.Reference<T>> listElements() {
            return Stream.empty();
        }

        @Override
        public Stream<HolderSet.Named<T>> listTags() {
            return Stream.empty();
        }

        @Override
        public Optional<Holder.Reference<T>> get(ResourceKey<T> elementKey) {
            return Optional.empty();
        }

        @Override
        public Optional<HolderSet.Named<T>> get(TagKey<T> tagKey) {
            return Optional.of(HolderSet.emptyNamed(this, tagKey));
        }
    }

    /** 单个注册表的视图：元素照常查询，缺失的标签按空集合返回。 */
    private record TolerantLookup<T>(HolderLookup.RegistryLookup<T> delegate)
            implements HolderLookup.RegistryLookup<T> {

        @Override
        public ResourceKey<? extends Registry<? extends T>> key() {
            return delegate.key();
        }

        @Override
        public com.mojang.serialization.Lifecycle registryLifecycle() {
            return delegate.registryLifecycle();
        }

        @Override
        public Stream<Holder.Reference<T>> listElements() {
            return delegate.listElements();
        }

        @Override
        public Stream<HolderSet.Named<T>> listTags() {
            return delegate.listTags();
        }

        @Override
        public Optional<Holder.Reference<T>> get(ResourceKey<T> key) {
            return delegate.get(key);
        }

        @Override
        public Optional<HolderSet.Named<T>> get(TagKey<T> key) {
            Optional<HolderSet.Named<T>> found = delegate.get(key);
            return found.isPresent() ? found : Optional.of(HolderSet.emptyNamed(delegate, key));
        }
    }
}
