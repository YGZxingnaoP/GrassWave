package com.grasswave.client.ui;

import com.grasswave.form.WindRegionForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/** 风箱的编辑页：一个参数面板 + BBS 的通用面板（变换等）。 */
public class UIWindRegionForm extends UIForm<WindRegionForm> {
    public UIWindRegionForm() {
        super();

        this.defaultPanel = new UIWindRegionFormPanel(this);
        this.registerPanel(this.defaultPanel, IKey.constant("风箱"), Icons.SPHERE);
        this.registerDefaultPanels();
    }
}
