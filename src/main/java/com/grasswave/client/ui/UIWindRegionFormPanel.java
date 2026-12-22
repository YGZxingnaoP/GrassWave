package com.grasswave.client.ui;

import com.grasswave.form.WindRegionForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.values.UIValues;

/**
 * 风箱参数面板。尺寸由 form 的「变换 → 缩放」控制（半长 = 3 格 × scale）。
 * 风向采用极坐标（水平角 / 倾角 / 强度）+ 随箱旋转开关，支持阻尼行进阵风（幅度 / 频率）。
 */
public class UIWindRegionFormPanel extends UIFormPanel<WindRegionForm> {
    public UITrackpad windYaw;
    public UITrackpad windPitch;
    public UITrackpad windStrength;
    public UITrackpad shell;
    public UITrackpad falloff;
    public UITrackpad spread;
    public UITrackpad gust;
    public UITrackpad gustFreq;
    public UITrackpad exitFade;
    public UITrackpad exitRebound;

    public UIWindRegionFormPanel(UIForm<WindRegionForm> editor) {
        super(editor);

        this.windYaw = UIValues.trackpad(() -> this.form.windYaw).limit(-360.0, 360.0);
        this.windPitch = UIValues.trackpad(() -> this.form.windPitch).limit(-90.0, 90.0);
        this.windStrength = UIValues.trackpad(() -> this.form.windStrength).limit(-10.0, 10.0);
        this.shell = UIValues.trackpad(() -> this.form.shell).limit(0.02, 1.0);
        this.falloff = UIValues.trackpad(() -> this.form.falloff).limit(0.1, 8.0);
        this.spread = UIValues.trackpad(() -> this.form.spread).limit(-8.0, 8.0);
        this.gust = UIValues.trackpad(() -> this.form.gust).limit(0.0, 2.0);
        this.gustFreq = UIValues.trackpad(() -> this.form.gustFreq).limit(0.1, 5.0);
        this.exitFade = UIValues.trackpad(() -> this.form.exitFade).limit(0.0, 3.0);
        this.exitRebound = UIValues.trackpad(() -> this.form.exitRebound).limit(0.0, 1.0);

        this.options.add(
            UI.labelRow(IKey.constant("形状"), UIValues.toggle(IKey.constant("方状"), () -> this.form.box)),
            UI.labelRow(IKey.constant("水平角"), this.windYaw),
            UI.labelRow(IKey.constant("倾角"), this.windPitch),
            UI.labelRow(IKey.constant("强度"), this.windStrength),
            UI.labelRow(IKey.constant("随箱旋转"), UIValues.toggle(IKey.constant("局部风向"), () -> this.form.localDir)),
            UI.labelRow(IKey.constant("局部替换"), UIValues.toggle(IKey.constant("开"), () -> this.form.replace)),
            UI.labelRow(IKey.constant("箱内"), UIValues.toggle(IKey.constant("填充"), () -> this.form.fill)),
            UI.labelRow(IKey.constant("软边"), this.shell),
            UI.labelRow(IKey.constant("锐度"), this.falloff),
            UI.labelRow(IKey.constant("扩散"), this.spread),
            UI.labelRow(IKey.constant("阵风幅度"), this.gust),
            UI.labelRow(IKey.constant("阵风频率"), this.gustFreq),
            UI.labelRow(IKey.constant("离箱渐退"), this.exitFade),
            UI.labelRow(IKey.constant("离箱回弹"), this.exitRebound),
            UI.row(
                this.presetButton("+X", -90.0F, 0.0F),
                this.presetButton("-X", 90.0F, 0.0F),
                this.presetButton("+Z", 0.0F, 0.0F),
                this.presetButton("-Z", 180.0F, 0.0F),
                this.presetButton("+Y", 0.0F, 90.0F),
                this.presetButton("-Y", 0.0F, -90.0F),
                new UIButton(IKey.constant("归零"), b -> this.zero())
            )
        );
    }

    private UIButton presetButton(String label, float targetYaw, float targetPitch) {
        return new UIButton(IKey.constant(label), b -> this.applyPreset(targetYaw, targetPitch));
    }

    private void applyPreset(float targetYaw, float targetPitch) {
        if (this.form == null) {
            return;
        }

        this.form.windYaw.setNumber(targetYaw);
        this.form.windPitch.setNumber(targetPitch);

        if (Math.abs(this.form.windStrength.get()) <= 0.001F) {
            this.form.windStrength.setNumber(1.0);
        }
    }

    private void zero() {
        if (this.form == null) {
            return;
        }

        this.form.windStrength.setNumber(0.0);
    }
}
