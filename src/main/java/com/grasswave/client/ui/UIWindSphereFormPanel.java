package com.grasswave.client.ui;

import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.values.UIValues;

/** 风球参数面板：半径 / 强度 / 壳体锐度 / 壳层厚度（四个都直接绑 form 里的值）。 */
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
