package com.grasswave.form;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icon;

/**
 * 球状风：BBS 里的一个 Form（可摆放、可打关键帧）。
 *
 * radius    球面半径（方块）。球是**空心**的：只有靠近球面这一层壳会推草，
 *           球心附近几乎不受影响（这就是"重物落地"那圈往外炸的风）。
 * strength  强度：正 = 从球心向外推，负 = 向内吸。
 *           量与 IRLights 的 WIND_DIR 同量纲：1.0 ≈ test 包里 WIND_DIR 长度 1 的倒伏量。
 * falloff   壳体锐度：0.1 ≈ 接近实心球，越大越只有薄薄一层壳
 *           （shader 里就是 band^falloff，band = 到球面的距离剖面）。
 * shell     壳层厚度（相对半径）：只有 |距离/半径 - 1| < shell 的那一层会推草。
 *           0.30 = 只有贴着球面的 ±0.3R 薄层起作用，离球面 0.3R 以外完全原样。
 *           这就是"掠过之后在远小于半径的距离内恢复原样"的旋钮。
 */
public class WindSphereForm extends Form {
    /** 由 Python 生成的 16x16 像素球（assets/grasswave/textures/icons/wind_sphere.png）。 */
    public static final Link ICON_TEXTURE = new Link("grasswave", "textures/icons/wind_sphere.png");

    /**
     * ★ 必须传满 8 个参数（textureW / textureH）。
     *
     * Icon 的 5 参数构造器把 textureW / textureH 默认成 **256**（BBS 图标图集的大小），
     * 而 Batcher2D 画图标时用的是
     * {@code u = x / textureW, v = y / textureH, u2 = (x+w) / textureW, ...}。
     * 于是 5 参数版本会去取一张 16×16 贴图里 0..16/256 的**左上角 1/16**，
     * 也就是几乎全透明的几像素 —— 表现就是「风球在伪装/表单列表里没有图标」。
     * 传 textureW = textureH = 16 之后 UV 正好是整张贴图。
     */
    public static final Icon ICON = new Icon(ICON_TEXTURE, "wind_sphere", 0, 0, 16, 16, 16, 16);

    public final ValueFloat radius = new ValueFloat("radius", 3.0F, 0.25F, 64.0F);
    public final ValueFloat strength = new ValueFloat("strength", 1.0F, -8.0F, 8.0F);
    public final ValueFloat falloff = new ValueFloat("falloff", 1.5F, 0.1F, 8.0F);
    public final ValueFloat shell = new ValueFloat("shell", 0.30F, 0.02F, 1.0F);

    public WindSphereForm() {
        super();

        this.add(this.radius);
        this.add(this.strength);
        this.add(this.falloff);
        this.add(this.shell);
    }

    @Override
    public Icon getIcon() {
        return ICON;
    }

    @Override
    protected String getDefaultDisplayName() {
        return "风球";
    }
}
