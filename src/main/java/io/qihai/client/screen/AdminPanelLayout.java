package io.qihai.client.screen;

/**
 * Pure geometry helpers for {@link AdminPanelScreen}, kept free of Minecraft/LWJGL types
 * so layout bounds and non-overlap invariants can be verified directly in unit tests.
 */
final class AdminPanelLayout {

    static final int TAB_BAR_H = 22;
    static final int PANEL_PAD = 10;
    static final int BANNER_H = 28;
    static final int SCROLL_W = 5;
    static final int GAP = 8;
    static final int AUDIT_MAX_W = 168;
    static final int AUDIT_MIN_W = 96;
    static final int AUDIT_FULL_PANEL_W = 620;
    static final int TOP_CHROME_H = 46;
    static final int BOTTOM_MARGIN = 6;

    private AdminPanelLayout() {
    }

    record PanelGeometry(
            int panelX,
            int panelY,
            int panelW,
            int panelH,
            int tabBarY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int auditX,
            int auditW
    ) {
    }

    static PanelGeometry computePanelGeometry(int screenW, int screenH, boolean infoTab,
                                              boolean auditVisible, boolean auditCollapsed) {
        boolean showAudit = auditVisible && !auditCollapsed;
        int baseW = infoTab ? 820 : 760;
        if (showAudit) {
            baseW += AUDIT_MAX_W + GAP;
        }
        int panelW = Math.min(baseW, Math.max(200, (int) (screenW * 0.96F)));
        int maxPanelH = Math.max(150, screenH - TOP_CHROME_H - BOTTOM_MARGIN);
        int desiredH = clamp((int) (screenH * 0.78F), 160, infoTab ? 380 : 360);
        int panelH = Math.min(desiredH, maxPanelH);
        int panelX = Math.max(2, (screenW - panelW) / 2);
        int panelY = Math.max(TOP_CHROME_H, (screenH - panelH) / 2 + 12);
        if (panelY + panelH + BOTTOM_MARGIN > screenH) {
            panelY = Math.max(TOP_CHROME_H, screenH - panelH - BOTTOM_MARGIN);
        }
        int tabBarY = panelY - TAB_BAR_H - 4;
        int contentX = panelX + PANEL_PAD;
        int contentY = panelY + BANNER_H + PANEL_PAD;
        int contentH = Math.max(60, panelH - BANNER_H - PANEL_PAD * 2);

        int auditW = 0;
        int auditX = 0;
        int contentW;
        if (showAudit) {
            if (panelW >= AUDIT_FULL_PANEL_W) {
                auditW = AUDIT_MAX_W;
            } else {
                auditW = clamp((int) (panelW * 0.25F), AUDIT_MIN_W, AUDIT_MAX_W);
            }
            auditX = panelX + panelW - PANEL_PAD - auditW;
            contentW = Math.max(120, auditX - GAP - contentX - SCROLL_W - 2);
        } else {
            contentW = Math.max(120, panelW - PANEL_PAD * 2 - SCROLL_W - 4);
        }
        return new PanelGeometry(panelX, panelY, panelW, panelH, tabBarY,
                contentX, contentY, contentW, contentH, auditX, auditW);
    }

    /**
     * Distributes horizontal widths for a row of items (tabs, faction filters, or action buttons).
     *
     * @param availableW  total horizontal space available
     * @param gap         gap between consecutive items
     * @param idealWidths preferred width of each item (length >= 1)
     * @param fillToFull  when true, expands/shrinks items proportionally so the row spans exactly {@code availableW};
     *                    when false, preserves {@code idealWidths} whenever they already fit inside {@code availableW}
     * @return computed width for each item; sum + gaps never exceeds {@code availableW} when {@code availableW >= n}
     */
    static int[] distributeWidths(int availableW, int gap, int[] idealWidths, boolean fillToFull) {
        int n = idealWidths.length;
        int[] out = new int[n];
        if (n == 0) {
            return out;
        }
        int effectiveGap = Math.max(0, gap);
        int totalGap = effectiveGap * (n - 1);
        int usable = Math.max(n, availableW - totalGap);

        int idealSum = 0;
        for (int i = 0; i < n; i++) {
            int w = Math.max(1, idealWidths[i]);
            out[i] = w;
            idealSum += w;
        }
        if (!fillToFull && idealSum <= usable) {
            return out;
        }

        // Proportional allocation with largest-remainder distribution so sum(out) == usable exactly.
        double[] exact = new double[n];
        int allocated = 0;
        for (int i = 0; i < n; i++) {
            exact[i] = (double) out[i] * usable / idealSum;
            out[i] = Math.max(1, (int) Math.floor(exact[i]));
            allocated += out[i];
        }

        while (allocated < usable) {
            int bestIdx = 0;
            double bestRem = -1.0;
            for (int i = 0; i < n; i++) {
                double rem = exact[i] - out[i];
                if (rem > bestRem) {
                    bestRem = rem;
                    bestIdx = i;
                }
            }
            out[bestIdx]++;
            allocated++;
        }

        while (allocated > usable) {
            int widestIdx = -1;
            int widest = 1;
            for (int i = 0; i < n; i++) {
                if (out[i] > widest) {
                    widest = out[i];
                    widestIdx = i;
                }
            }
            if (widestIdx < 0) {
                break;
            }
            out[widestIdx]--;
            allocated--;
        }
        return out;
    }

    static int tabGapFor(int panelW, int[] idealWidths, int normalGap) {
        int sum = 0;
        for (int w : idealWidths) {
            sum += w;
        }
        return sum + normalGap * Math.max(0, idealWidths.length - 1) <= panelW ? normalGap : Math.min(2, normalGap);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
