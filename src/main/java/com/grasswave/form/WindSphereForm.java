package com.grasswave.form;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icon;

/**
 * 球状风（可摆放、可打关键帧）：半径是球面，球空心 —— 只有靠近球面的一层壳推草。
 * radius 球面半径；strength 正 = 向外推 / 负 = 向内吸；falloff 壳体锐度；shell 壳层厚度（相对半径）。
 */
public class WindSphereForm extends Form {
    public static final Link ICON_TEXTURE = new Link("grasswave", "textures/icons/wind_sphere.png");

    /** 必须传满 8 个参数，否则 5 参数构造器默认 256 图集大小导致 16x16 贴图 UV 错位。 */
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
