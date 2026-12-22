package com.grasswave.form;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import org.joml.Vector3f;

/**
 * 风箱：框一块方盒 / 椭球，箱内按极坐标 (windYaw, windPitch, windStrength) 吹风（上限 4 个）。
 * 位置 / 旋转 / 缩放交给 form.transform（实际半长 = BASE_HALF × scale）。
 * 支持沿风向阻尼行进阵风波浪 (gust 幅度 / gustFreq 频率)，gust 默认 0 = 关闭。
 */
public class WindRegionForm extends Form {
    public static final Link BOX_TEXTURE = new Link("grasswave", "textures/icons/wind_region_box.png");
    public static final Link SPHERE_TEXTURE = new Link("grasswave", "textures/icons/wind_region_sphere.png");
    public static final Icon BOX_ICON = new Icon(BOX_TEXTURE, "wind_region_box", 0, 0, 16, 16, 16, 16);
    public static final Icon SPHERE_ICON = new Icon(SPHERE_TEXTURE, "wind_region_sphere", 0, 0, 16, 16, 16, 16);

    /** 基准半长（格）：实际半长 = 它 × transform.scale（scale 1 → 6 格见方）。 */
    public static final float BASE_HALF = 3.0F;

    private static final float DEG = (float) (Math.PI / 180.0);

    public final ValueBoolean box = new ValueBoolean("box", true);
    /** 水平风向角（度，MC 惯例：0 = +Z 南，90 = -X 西，180 = -Z 北，-90 = +X 东）。 */
    public final ValueFloat windYaw = new ValueFloat("windYaw", 0.0F, -360.0F, 360.0F);
    /** 垂直倾角（度，正 = 抬起，负 = 下压）。 */
    public final ValueFloat windPitch = new ValueFloat("windPitch", 0.0F, -90.0F, 90.0F);
    /** 风力强度（-10 ~ 10，0 = 关；负值反向）。 */
    public final ValueFloat windStrength = new ValueFloat("windStrength", 0.0F, -10.0F, 10.0F);
    /** 开 = 风向绑定在风箱局部坐标系、随箱体旋转；关 = 固定世界坐标方向。 */
    public final ValueBoolean localDir = new ValueBoolean("localDir", true);
    public final ValueBoolean fill = new ValueBoolean("fill", true);
    public final ValueBoolean replace = new ValueBoolean("replace", false);
    public final ValueFloat shell = new ValueFloat("shell", 0.30F, 0.02F, 1.0F);
    public final ValueFloat falloff = new ValueFloat("falloff", 1.5F, 0.1F, 8.0F);
    public final ValueFloat spread = new ValueFloat("spread", 0.0F, -8.0F, 8.0F);
    /** 沿风向阻尼阵风幅度（0 = 关闭，无效果）。 */
    public final ValueFloat gust = new ValueFloat("gust", 0.0F, 0.0F, 2.0F);
    /** 阵风波浪频率（1.0 = 舒缓自然草浪，越大越快越密）。 */
    public final ValueFloat gustFreq = new ValueFloat("gustFreq", 1.0F, 0.1F, 5.0F);
    /** 离开风箱干涉后的恢复缓冲时长（秒，0 = 关闭动态尾流与关闭淡出）。 */
    public final ValueFloat exitFade = new ValueFloat("exitFade", 0.5F, 0.0F, 3.0F);
    /** 离开风箱恢复时的欠阻尼弹簧回弹幅度（0 = 关闭，纯平滑单调归位）。 */
    public final ValueFloat exitRebound = new ValueFloat("exitRebound", 0.0F, 0.0F, 1.0F);

    public WindRegionForm() {
        super();

        this.add(this.box);
        this.add(this.windYaw);
        this.add(this.windPitch);
        this.add(this.windStrength);
        this.add(this.localDir);
        this.add(this.fill);
        this.add(this.replace);
        this.add(this.shell);
        this.add(this.falloff);
        this.add(this.spread);
        this.add(this.gust);
        this.add(this.gustFreq);
        this.add(this.exitFade);
        this.add(this.exitRebound);
    }

    /** 按当前极坐标参数还原三维风向量（localDir=true 时为局部空间，否则为世界空间）。 */
    public Vector3f windVector(Vector3f out) {
        float s = this.windStrength.get();

        if (Math.abs(s) < 1.0E-5F) {
            return out.set(0.0F, 0.0F, 0.0F);
        }

        float yr = this.windYaw.get() * DEG;
        float pr = this.windPitch.get() * DEG;
        float cp = (float) Math.cos(pr);

        return out.set((float) (-Math.sin(yr) * cp) * s, (float) Math.sin(pr) * s, (float) (Math.cos(yr) * cp) * s);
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
