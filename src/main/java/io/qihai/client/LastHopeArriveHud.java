package io.qihai.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 「最后的希望」登场 / 死亡字幕：字号与亡命徒原版 Title/Subtitle 一致（主标题 4、副标题 2），无底衬。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeArriveHud {

    public enum Kind {
        ARRIVE("hud.qihai.last_hope.arrive.title", "hud.qihai.last_hope.arrive.subtitle"),
        DIED("hud.qihai.last_hope.died.title", "hud.qihai.last_hope.died.subtitle");

        final String titleKey;
        final String subtitleKey;

        Kind(String titleKey, String subtitleKey) {
            this.titleKey = titleKey;
            this.subtitleKey = subtitleKey;
        }
    }

    /** 与亡命徒 {@code SRENetworkMessageUtils.sendTitle/sendSubtitle} 原版 Gui 字号一致 */
    private static final float MAIN_SCALE = 4.0f;
    private static final float SUB_SCALE = 2.0f;
    private static final float LINE_GAP = 8f;

    private static final int FADE_IN_TICKS = 12;
    private static final int HOLD_TICKS = 100;
    private static final int FADE_OUT_TICKS = 18;
    private static final int TOTAL_TICKS = FADE_IN_TICKS + HOLD_TICKS + FADE_OUT_TICKS;
    private static final int MIN_TEXT_ALPHA = 4;
    private static final int TEXT_SECONDARY = 0xFFC9D2DD;

    private static boolean active;
    private static int tick;
    private static int color;
    private static Kind kind = Kind.ARRIVE;

    private LastHopeArriveHud() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, deltaTracker) ->
                render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false)));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!active || client.isPaused()) {
                return;
            }
            tick++;
            if (tick >= TOTAL_TICKS) {
                clear();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void show(int roleColor) {
        show(roleColor, Kind.ARRIVE);
    }

    public static void showDied(int roleColor) {
        show(roleColor, Kind.DIED);
    }

    public static void show(int roleColor, Kind showKind) {
        active = true;
        tick = 0;
        color = roleColor;
        kind = showKind != null ? showKind : Kind.ARRIVE;
    }

    public static void clear() {
        active = false;
        tick = 0;
        color = 0;
        kind = Kind.ARRIVE;
    }

    private static void render(GuiGraphics graphics, float partialTicks) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }

        float age = Math.min(tick + Mth.clamp(partialTicks, 0f, 1f), TOTAL_TICKS);
        float intro = easeOutCubic(Mth.clamp(age / FADE_IN_TICKS, 0f, 1f));
        float exitProgress = Mth.clamp(
                (age - FADE_IN_TICKS - HOLD_TICKS) / (float) FADE_OUT_TICKS, 0f, 1f);
        float outro = 1f - easeInOutCubic(exitProgress);
        float alpha = intro * outro;
        if (alpha * 255f < MIN_TEXT_ALPHA) {
            return;
        }

        Font font = mc.font;
        Kind current = kind != null ? kind : Kind.ARRIVE;
        Component main = Component.translatable(current.titleKey);
        Component sub = Component.translatable(current.subtitleKey);
        boolean hasMain = !main.getString().isEmpty();
        boolean hasSub = !sub.getString().isEmpty();
        if (!hasMain && !hasSub) {
            return;
        }

        int textColor = normalizeColor(color != 0 ? color : 0xFFFFFFFF);
        int mainColor = applyAlpha(textColor, alpha);
        int subColor = color != 0
                ? applyAlpha(mixColor(textColor, TEXT_SECONDARY, 0.42f), alpha * 0.86f)
                : applyAlpha(TEXT_SECONDARY, alpha * 0.9f);

        float mainHeight = hasMain ? 9f * MAIN_SCALE : 0f;
        float subHeight = hasSub ? 9f * SUB_SCALE : 0f;
        float gap = hasMain && hasSub ? LINE_GAP : 0f;
        float totalHeight = mainHeight + gap + subHeight;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float centerX = screenWidth / 2f;
        float baseY = screenHeight * 0.44f - totalHeight / 2f;
        float slide = (1f - intro) * 10f + (1f - outro) * -8f;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, baseY + slide, 0f);

        float y = 0f;
        if (hasMain) {
            pose.pushPose();
            pose.translate(0f, y, 0f);
            pose.scale(MAIN_SCALE, MAIN_SCALE, 1f);
            pose.translate(-font.width(main) / 2f, 0f, 0f);
            graphics.drawString(font, main, 0, 0, mainColor, false);
            pose.popPose();
            y += mainHeight + gap;
        }
        if (hasSub) {
            pose.pushPose();
            pose.translate(0f, y, 0f);
            pose.scale(SUB_SCALE, SUB_SCALE, 1f);
            pose.translate(-font.width(sub) / 2f, 0f, 0f);
            graphics.drawString(font, sub, 0, 0, subColor, false);
            pose.popPose();
        }
        pose.popPose();
    }

    private static int normalizeColor(int c) {
        if ((c & 0xFF000000) == 0) {
            return c | 0xFF000000;
        }
        return c;
    }

    private static int applyAlpha(int argb, float a) {
        int alpha = Mth.clamp((int) (((argb >>> 24) & 0xFF) * a), 0, 255);
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    private static int mixColor(int a, int b, float t) {
        t = Mth.clamp(t, 0f, 1f);
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        if (t < 0.5f) {
            return 4f * t * t * t;
        }
        float inv = -2f * t + 2f;
        return 1f - (inv * inv * inv) / 2f;
    }
}
