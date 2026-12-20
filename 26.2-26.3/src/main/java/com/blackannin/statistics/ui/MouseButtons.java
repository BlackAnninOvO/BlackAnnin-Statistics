package com.blackannin.statistics.ui;

import java.lang.reflect.Field;

/**
 * 鼠标按键码跨版本适配。
 *
 * <p>26.3 改用 SDL 后端后 {@code InputConstants.MOUSE_BUTTON_*} 的数值发生变化：
 * 26.2 左键=0/右键=1，26.3 左键=1/右键=3。这些常量是 {@code static final int}，
 * 直接引用会被 javac <b>内联为字面量</b>，导致用 26.2 编译的 jar 在 26.3 上按键判断全错
 * （右键置顶变成左键置顶）。</p>
 *
 * <p>本类用反射读取字段值（反射不做常量内联），取得运行版本的真实按键码并缓存。
 * 两版 {@code InputConstants} 的类路径相同（{@code com.mojang.blaze3d.platform}），仅数值不同。</p>
 */
final class MouseButtons {
    /** 左键按键码（26.2=0 / 26.3=1）。 */
    static final int LEFT = read("MOUSE_BUTTON_LEFT", 0);
    /** 右键按键码（26.2=1 / 26.3=3）。 */
    static final int RIGHT = read("MOUSE_BUTTON_RIGHT", 1);

    private MouseButtons() {}

    private static int read(String name, int fallback) {
        try {
            Class<?> cls = Class.forName("com.mojang.blaze3d.platform.InputConstants");
            Field field = cls.getField(name);
            return field.getInt(null);
        } catch (Throwable e) {
            return fallback;
        }
    }
}
