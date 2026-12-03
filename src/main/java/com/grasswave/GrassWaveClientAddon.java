package com.grasswave;

import com.grasswave.client.ui.UIWindRegionForm;
import com.grasswave.client.ui.UIWindSphereForm;
import com.grasswave.client.ui.WindSphereFormSection;
import com.grasswave.client.wave.FilmWindCollector;
import com.grasswave.form.WindRegionForm;
import com.grasswave.form.WindSphereForm;
import com.grasswave.l10n.GrassWaveL10n;
import mchorse.bbs_mod.api.BBSAddonMod;
import mchorse.bbs_mod.api.Subscribe;
import mchorse.bbs_mod.api.client.events.FilmEvents;
import mchorse.bbs_mod.api.client.events.RegisterFormEditorsEvent;
import mchorse.bbs_mod.api.client.events.RegisterFormSectionsEvent;
import mchorse.bbs_mod.api.client.events.RegisterL10nEvent;

/**
 * BBS 客户端插件入口（bbs-client-addon），只用官方 API：L10n / 表单分类 / 编辑面板 / FilmEvents。
 * FilmEvents.RENDER_AFTER 每帧收集风球 + 风箱（收集按 key 幂等，重复注册无害，所以不设静态开关）。
 */
public class GrassWaveClientAddon implements BBSAddonMod {
    public GrassWaveClientAddon() {
        System.out.println(GrassWaveClient.LOG + "bbs-client-addon loaded");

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
        event.register(WindRegionForm.class, UIWindRegionForm::new);
    }
}
