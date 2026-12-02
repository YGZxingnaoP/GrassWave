package com.grasswave.client.ui;

import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.values.UIValues;

/**
 * 风球的参数面板。
 *
 * 半径      球面半径（空心球的壳在这个半径上）
 * 强度      正 = 向外推，负 = 向内吸
 * 壳体锐度  越小越接近实心球，越大越只有薄薄一层壳
 * 壳层厚度  影响范围相对半径的厚度（form.shell → uniform wave{i}T）
 *
 * ★ 「壳层厚度」原来漏了这一行：{@link WindSphereForm#shell} 一直存在、一直进 shader
 *   （WaveRegistry 把它塞进 wave{i}T、补丁里是 {@code shell = (t > 0.001) ? t : GW_SHELL}），
 *   但编辑器面板只加了 3 行 → 游戏里根本调不到。v1.0.1 补上，文案与其它三行一致（中文）。
 */
public class UIWindSphereFormPanel extends UIFormPanel<WindSphereForm> {
    public UITrackpad radius;
    public UITrackpad strength;
    public UITrackpad falloff;
    public UITrackpad shell;

    public UIWindSphereFormPanel(UIForm<WindSphereForm> editor) {
        super(editor);

        this.radius = UIValues.trackpad(() -> this.form.radius).limit(0.25, 64.0);
        this.strength = UIValues.trackpad(() -> this.form.strength).limit(-8.0, 8.0);
        this.falloff = UIValues.trackpad(() -> this.form.falloff).limit(0.1, 8.0);
        this.shell = UIValues.trackpad(() -> this.form.shell).limit(0.02, 1.0);

        this.options.add(
            UI.labelRow(IKey.constant("半径"), this.radius),
            UI.labelRow(IKey.constant("强度"), this.strength),
            UI.labelRow(IKey.constant("壳体锐度"), this.falloff),
            UI.labelRow(IKey.constant("壳层厚度"), this.shell)
        );
    }
}
