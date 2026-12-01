package com.grasswave;

import com.grasswave.client.ui.UIWindSphereForm;
import com.grasswave.client.ui.WindSphereFormSection;
import com.grasswave.client.wave.FilmWindCollector;
import com.grasswave.form.WindSphereForm;
import com.grasswave.l10n.GrassWaveL10n;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.client.events.FilmEvents;
import mchorse.bbs_mod.api.client.events.RegisterFormEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormSectionsEvent;
import mchorse.bbs_mod.api.client.events.RegisterL10nEvent;

/**
 * BBS 客户端插件入口（bbs-client-addon）。
 *
 * 只有客户端总线上的事件会到这里。全部用官方 API，不用注入 BBS 内部方法：
 * - {@link RegisterL10nEvent}         设置页/面板的中文文案（替代 L10nMixin）
 * - {@link RegisterFormSectionsEvent} 表单列表里的「风球」分类（替代 ExtraFormSectionMixin）
 * - {@link RegisterFormEditorsEvent}  风球的编辑面板（替代 UIFormEditorMixin）
 * - {@link FilmEvents#RENDER_AFTER}   每帧收集风球（替代 FormUtilsClientMixin）
 */
public class GrassWaveClientAddon implements BBSAddonMod {
    public GrassWaveClientAddon() {
        System.out.println(GrassWaveClient.LOG + "bbs-client-addon loaded");

        /* Fabric 事件：即使被重复注册也无害（收集按 key 幂等，一帧内重复收集结果相同），
           所以不设"只注册一次"的静态开关 —— 那种开关正是 v11 uniform 注入失效的根源。 */
        FilmEvents.RENDER_AFTER.register(FilmWindCollector::onFilmRender);
    }

    @Subscribe
    public void onRegisterL10n(RegisterL10nEvent event) {
        GrassWaveL10n.register(event.l10n);
    }

    @Subscribe
    public void onRegisterFormSections(RegisterFormSectionsEvent event) {
        event.register(WindSphereFormSection::new);
    }

    @Subscribe
    public void onRegisterFormEditors(RegisterFormEditorsEvent event) {
        event.register(WindSphereForm.class, UIWindSphereForm::new);
    }
}
