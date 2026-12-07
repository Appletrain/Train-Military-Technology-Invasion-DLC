package io.qihai.client;

import io.qihai.modifier.LastHopeQuestionDeathHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * 「最后的希望？」死亡倒计时：剩余 ≤30 秒时在屏幕中央以 COD 字幕风格显示三行提示。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeCountdownHud {

    private static final int PANEL_TOP = 0xC0101218;
    private static final int PANEL_BOTTOM = 0xA006080D;
    private static final int PANEL_BORDER = 0x55FFFFFF;
    private static final int PADDING_X = 30;
    private static final int PADDING_Y = 12;
    private static final float LINE_GAP = 6f;
    private static final float MAIN_SCALE = 1.35f;
    private static final float SUB_SCALE = 1.0f;

    private static long endGameTime;

    private LastHopeCountdownHud() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, deltaTracker) -> render(graphics));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void apply(long end) {
        endGameTime = Math.max(0L, end);
    }

    public static void clear() {
        endGameTime = 0L;
    }

    private static void render(GuiGraphics graphics) {
        if (endGameTime <= 0L) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) {
            return;
        }
        Level level = mc.level;
        long remainingTicks = endGameTime - level.getGameTime();
        if (remainingTicks <= 0L || remainingTicks > LastHopeQuestionDeathHandler.DISPLAY_REMAINING_TICKS) {
            return;
        }
        int seconds = (int) ((remainingTicks + 19L) / 20L);
        if (seconds <= 0) {
            return;
        }

        Font font = mc.font;
        Component line1 = buildOwnLine();
        Component line2 = buildReviveLine(seconds);
        Component line3 = buildTipLine();

        int w1 = (int) (font.width(line1) * MAIN_SCALE);
        int w2 = (int) (font.width(line2) * SUB_SCALE);
        int w3 = (int) (font.width(line3) * SUB_SCALE);
        int maxWidth = Math.max(w1, Math.max(w2, w3));

        float h1 = 9f * MAIN_SCALE;
        float h2 = 9f * SUB_SCALE;
        float h3 = 9f * SUB_SCALE;
        float totalHeight = h1 + LINE_GAP + h2 + LINE_GAP + h3;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float centerX = screenWidth / 2f;
        float baseY = screenHeight * 0.44f - totalHeight / 2f;

        int bgW = Math.max(36, maxWidth + PADDING_X * 2);
        int bgH = Math.max(18, Mth.ceil(totalHeight + PADDING_Y * 2));

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, baseY, 0);

        int bgX = -bgW / 2;
        int bgY = -PADDING_Y;
        graphics.fill(bgX + 2, bgY + 3, bgX + bgW + 2, bgY + bgH + 3, 0x48000000);
        graphics.fillGradient(bgX, bgY, bgX + bgW, bgY + bgH, PANEL_TOP, PANEL_BOTTOM);
        graphics.renderOutline(bgX, bgY, bgW, bgH, PANEL_BORDER);
        graphics.fill(bgX + 2, bgY + 1, bgX + bgW - 2, bgY + 2, 0x55FFFFFF);
        graphics.fill(bgX + 12, bgY + bgH - 2, bgX + bgW - 12, bgY + bgH - 1, 0x88FFAA00);

        drawCentered(graphics, font, line1, 0f, MAIN_SCALE);
        drawCentered(graphics, font, line2, h1 + LINE_GAP, SUB_SCALE);
        drawCentered(graphics, font, line3, h1 + LINE_GAP + h2 + LINE_GAP, SUB_SCALE);

        pose.popPose();
    }

    private static void drawCentered(GuiGraphics graphics, Font font, Component text, float y, float scale) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, y, 0);
        pose.scale(scale, scale, 1f);
        pose.translate(-font.width(text) / 2f, 0f, 0f);
        graphics.drawString(font, text, 0, 0, 0xFFFFFFFF, true);
        pose.popPose();
    }

    private static Component buildOwnLine() {
        // 橙色「你拥有」+ 绿色修饰符名 + 橙色「修饰符」——对齐难民截图配色
        MutableComponent own = Component.translatable("hud.qihai.last_hope_question.own")
                .withStyle(style -> style.withColor(0xFFAA00));
        MutableComponent name = Component.translatable("announcement.star.modifier.last_hope_question")
                .withStyle(ChatFormatting.GREEN);
        MutableComponent suffix = Component.translatable("hud.qihai.last_hope_question.modifier_suffix")
                .withStyle(style -> style.withColor(0xFFAA00));
        return own.append(Component.literal(" ")).append(name).append(Component.literal(" ")).append(suffix);
    }

    private static Component buildReviveLine(int seconds) {
        MutableComponent prefix = Component.translatable("hud.qihai.last_hope_question.revive_prefix")
                .withStyle(ChatFormatting.YELLOW);
        MutableComponent time = Component.literal(seconds + "s").withStyle(ChatFormatting.RED);
        MutableComponent suffix = Component.translatable("hud.qihai.last_hope_question.revive_suffix")
                .withStyle(ChatFormatting.YELLOW);
        return prefix.append(Component.literal(" ")).append(time).append(Component.literal(" ")).append(suffix);
    }

    private static Component buildTipLine() {
        MutableComponent tip = Component.translatable(
                        "hud.qihai.last_hope_question.tip",
                        Component.keybind("key.noellesroles.role_intro").withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.GREEN);
        return tip;
    }
}
