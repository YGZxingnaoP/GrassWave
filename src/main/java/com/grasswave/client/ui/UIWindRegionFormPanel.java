package com.grasswave.client.ui;

import com.grasswave.form.WindRegionForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.values.UIValues;

/**
 * 风箱参数面板（全中文）。尺寸不在这里 —— 直接拉 form 的「变换 → 缩放」即可（半长 = 3 格 × scale）。
 * 风向一行 X/Y/Z 走 UIValues.trackpad（与值双向绑定），最后一行按钮按 0.1 步进微调、归零把三分量清 0。
 */
public class UIWindRegionFormPanel extends UIFormPanel<WindRegionForm> {
    private static final float NUDGE = 0.1F;

    public UITrackpad dirX;
    public UITrackpad dirY;
    public UITrackpad dirZ;
    public UITrackpad shell;
    public UITrackpad falloff;
    public UITrackpad spread;

    public UIWindRegionFormPanel(UIForm<WindRegionForm> editor) {
        super(editor);

        this.dirX = UIValues.trackpad(() -> this.form.dirX).limit(-8.0, 8.0);
        this.dirY = UIValues.trackpad(() -> this.form.dirY).limit(-8.0, 8.0);
        this.dirZ = UIValues.trackpad(() -> this.form.dirZ).limit(-8.0, 8.0);
        this.shell = UIValues.trackpad(() -> this.form.shell).limit(0.02, 1.0);
        this.falloff = UIValues.trackpad(() -> this.form.falloff).limit(0.1, 8.0);
        this.spread = UIValues.trackpad(() -> this.form.spread).limit(-8.0, 8.0);

        this.options.add(
            UI.labelRow(IKey.constant("形状"), UIValues.toggle(IKey.constant("方状"), () -> this.form.box)),
            UI.labelRow(IKey.constant("风向"), UI.row(this.dirX, this.dirY, this.dirZ)),
            UI.labelRow(IKey.constant("局部替换"), UIValues.toggle(IKey.constant("开"), () -> this.form.replace)),
            UI.labelRow(IKey.constant("箱内"), UIValues.toggle(IKey.constant("填充"), () -> this.form.fill)),
            UI.labelRow(IKey.constant("软边"), this.shell),
            UI.labelRow(IKey.constant("锐度"), this.falloff),
            UI.labelRow(IKey.constant("扩散"), this.spread),
            UI.row(
                this.nudgeButton("+X", 0, NUDGE),
                this.nudgeButton("-X", 0, -NUDGE),
                this.nudgeButton("+Y", 1, NUDGE),
                this.nudgeButton("-Y", 1, -NUDGE),
                this.nudgeButton("+Z", 2, NUDGE),
                this.nudgeButton("-Z", 2, -NUDGE),
                new UIButton(IKey.constant("归零"), b -> this.zero())
            )
        );
    }

    private UIButton nudgeButton(String label, int axis, float delta) {
        return new UIButton(IKey.constant(label), b -> this.nudge(axis, delta));
    }

    private void nudge(int axis, float delta) {
        ValueFloat value = this.dir(axis);

        if (value != null) {
            value.setNumber(value.get() + delta);
        }
    }

    private void zero() {
        for (int i = 0; i < 3; i++) {
            ValueFloat value = this.dir(i);

            if (value != null) {
                value.setNumber(0.0);
            }
        }
    }

    private ValueFloat dir(int axis) {
        if (this.form == null) {
            return null;
        }

        return axis == 0 ? this.form.dirX : axis == 1 ? this.form.dirY : this.form.dirZ;
    }
}
