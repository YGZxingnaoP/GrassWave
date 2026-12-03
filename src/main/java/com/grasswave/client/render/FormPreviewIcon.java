package com.grasswave.client.render;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;

/**
 * 表单项列表里那一格图标（风球 / 风箱共用）。
 *
 * 走的是 FormCellRenderer → FormUtilsClient.renderPreview → FormRenderer.renderInUI，
 * **不是** Form.getIcon()（那个只用在状态栏之类的地方），所以不画这里就是空白。
 * icon.textureW/H 必须是 16：Icon 的 5 参数构造器默认 256，UV 会只取到左上 1 像素 → 全透明。
 */
public final class FormPreviewIcon {
    /** 16×16 用 GL_NEAREST 放大到整格是一块糊色块，所以居中 + 留白（上限 40）。 */
    private static final int PADDING = 6;
    private static final int MAX_SIZE = 40;
    private static final int MIN_SIZE = 12;

    private FormPreviewIcon() {}

    public static void draw(UIContext context, Icon icon, int x1, int y1, int x2, int y2) {
        if (context == null || icon == null) {
            return;
        }

        int cw = x2 - x1;
        int ch = y2 - y1;

        if (cw <= 0 || ch <= 0) {
            return;
        }

        Texture texture = BBSModClient.getTextures().getTexture(icon.texture);

        if (texture == null) {
            return;
        }

        int size = Math.min(Math.min(cw, ch) - PADDING, MAX_SIZE);

        if (size < MIN_SIZE) {
            size = Math.min(cw, ch);
        }

        if (size <= 0) {
            return;
        }

        float ix = x1 + (cw - size) / 2.0F;
        float iy = y1 + (ch - size) / 2.0F;

        context.batcher.texturedBox(
            texture, 0xFFFFFFFF, ix, iy, size, size,
            icon.x, icon.y, icon.x + icon.w, icon.y + icon.h, icon.textureW, icon.textureH
        );
    }
}
