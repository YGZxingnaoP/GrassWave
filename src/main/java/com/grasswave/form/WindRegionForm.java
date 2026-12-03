package com.grasswave.form;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icon;

/**
 * 风箱：框一块方盒 / 椭球，箱内按 dir 吹风（与风球的径向力并存，上限 4 个）。
 * **位置 / 旋转 / 缩放全部交给 form.transform**：实际半长 = {@link #BASE_HALF} × scale，
 * 所以 scale 1/1/1 = 6×6×6 的箱子，旋转也跟着 form 一起转。
 * dir 的长度就是强度，默认 0 = 关；replace 开 = 把箱内的全局风向换成 dir 的方向（力度不变）。
 */
public class WindRegionForm extends Form {
    /* 图标必须传满 8 个参数：Icon 的 5 参数构造器把 textureW/H 默认成 256，
       UV 只会取到 16×16 贴图的左上 1/16（几乎全透明 = "没有图标"）。 */
    public static final Link BOX_TEXTURE = new Link("grasswave", "textures/icons/wind_region_box.png");
    public static final Link SPHERE_TEXTURE = new Link("grasswave", "textures/icons/wind_region_sphere.png");
    public static final Icon BOX_ICON = new Icon(BOX_TEXTURE, "wind_region_box", 0, 0, 16, 16, 16, 16);
    public static final Icon SPHERE_ICON = new Icon(SPHERE_TEXTURE, "wind_region_sphere", 0, 0, 16, 16, 16, 16);

    /** 基准半长（格）：实际半长 = 它 × transform.scale（scale 1 → 3 格半长 = 6 格见方的箱子）。 */
    public static final float BASE_HALF = 3.0F;

    public final ValueBoolean box = new ValueBoolean("box", true);
    public final ValueFloat dirX = new ValueFloat("dirX", 0.0F, -8.0F, 8.0F);
    public final ValueFloat dirY = new ValueFloat("dirY", 0.0F, -8.0F, 8.0F);
    public final ValueFloat dirZ = new ValueFloat("dirZ", 0.0F, -8.0F, 8.0F);
    public final ValueBoolean fill = new ValueBoolean("fill", true);
    public final ValueBoolean replace = new ValueBoolean("replace", false);
    public final ValueFloat shell = new ValueFloat("shell", 0.30F, 0.02F, 1.0F);
    public final ValueFloat falloff = new ValueFloat("falloff", 1.5F, 0.1F, 8.0F);
    public final ValueFloat spread = new ValueFloat("spread", 0.0F, -8.0F, 8.0F);

    public WindRegionForm() {
        super();

        this.add(this.box);
        this.add(this.dirX);
        this.add(this.dirY);
        this.add(this.dirZ);
        this.add(this.fill);
        this.add(this.replace);
        this.add(this.shell);
        this.add(this.falloff);
        this.add(this.spread);
    }

    @Override
    public Icon getIcon() {
        return this.box.get() ? BOX_ICON : SPHERE_ICON;
    }

    @Override
    protected String getDefaultDisplayName() {
        return "风箱";
    }
}
