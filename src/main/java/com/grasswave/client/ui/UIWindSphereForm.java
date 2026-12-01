package com.grasswave.client.ui;

import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/** 风球的编辑页：一个参数面板 + BBS 的通用面板（变换等）。 */
public class UIWindSphereForm extends UIForm<WindSphereForm> {
    public UIWindSphereForm() {
        super();

        this.defaultPanel = new UIWindSphereFormPanel(this);
        this.registerPanel(this.defaultPanel, IKey.constant("风球"), Icons.SPHERE);
        this.registerDefaultPanels();
    }
}
