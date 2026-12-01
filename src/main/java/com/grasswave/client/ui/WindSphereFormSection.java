package com.grasswave.client.ui;

import com.grasswave.form.WindSphereForm;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.sections.FormSection;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.Collections;
import java.util.List;

/**
 * 表单列表里的「风球」分类。
 *
 * 走官方 RegisterFormSectionsEvent 注册，不再往 ExtraFormSection.initiate() 里注入
 * （那个 mixin 依赖 BBS 私有字段名，BBS 一升级就崩）。
 */
public class WindSphereFormSection extends FormSection {
    private static final String PREF_KEY = "grasswave_wind_sphere";

    private FormCategory category;

    public WindSphereFormSection(FormCategories parent) {
        super(parent);
    }

    @Override
    public void initiate() {
        this.category = new FormCategory(IKey.constant("风球"), this.parent.preferences.visible(PREF_KEY))
            .icon(Icons.SPHERE);
        this.category.addForm(new WindSphereForm());
    }

    @Override
    public List<FormCategory> getCategories() {
        return this.category == null ? Collections.emptyList() : Collections.singletonList(this.category);
    }
}
