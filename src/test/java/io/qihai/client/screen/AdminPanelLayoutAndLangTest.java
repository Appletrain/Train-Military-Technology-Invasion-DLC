package io.qihai.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class AdminPanelLayoutAndLangTest {

    private static Path projectDir() {
        String prop = System.getProperty("qihai.projectDir");
        return prop != null ? Path.of(prop) : Path.of("").toAbsolutePath();
    }

    @Test
    void allLangFilesMatchZhCnKeySet() throws Exception {
        Path assetsRoot = projectDir().resolve("src/main/resources/assets");
        for (String namespace : List.of("qihai", "item_intro", "role_modifier_intro")) {
            Path langDir = assetsRoot.resolve(namespace).resolve("lang");
            JsonObject zhCn = parseLang(langDir.resolve("zh_cn.json"));
            Set<String> expectedKeys = new TreeSet<>(zhCn.keySet());
            assertFalse(expectedKeys.isEmpty(), namespace + "/zh_cn.json must not be empty");

            for (String locale : List.of("en_us", "zh_tw")) {
                JsonObject localized = parseLang(langDir.resolve(locale + ".json"));
                Set<String> actualKeys = new TreeSet<>(localized.keySet());

                Set<String> missing = new TreeSet<>(expectedKeys);
                missing.removeAll(actualKeys);
                Set<String> extra = new TreeSet<>(actualKeys);
                extra.removeAll(expectedKeys);

                assertTrue(missing.isEmpty(),
                        namespace + "/" + locale + ".json missing keys: " + missing);
                assertTrue(extra.isEmpty(),
                        namespace + "/" + locale + ".json has unexpected extra keys: " + extra);

                for (Map.Entry<String, JsonElement> entry : localized.entrySet()) {
                    assertTrue(entry.getValue().isJsonPrimitive(),
                            namespace + "/" + locale + ".json key must be string: " + entry.getKey());
                    if (!"hud.qihai.last_hope_question.revive_suffix".equals(entry.getKey())) {
                        assertFalse(entry.getValue().getAsString().isBlank(),
                                namespace + "/" + locale + ".json key must not be blank: " + entry.getKey());
                    }
                }
            }
        }
    }

    @Test
    void narrowAndWidePanelGeometryStaysInsideViewport() {
        int[][] viewports = {
                {427, 240},
                {480, 270},
                {640, 360},
                {960, 540}
        };
        for (int[] vp : viewports) {
            int w = vp[0];
            int h = vp[1];
            for (boolean infoTab : new boolean[]{false, true}) {
                for (boolean auditVisible : new boolean[]{false, true}) {
                    for (boolean auditCollapsed : new boolean[]{false, true}) {
                        AdminPanelLayout.PanelGeometry g = AdminPanelLayout.computePanelGeometry(
                                w, h, infoTab, auditVisible, auditCollapsed);
                        assertTrue(g.panelX() >= 0, "panelX >= 0 for " + w + "x" + h);
                        assertTrue(g.panelX() + g.panelW() <= w,
                                "panel fits horizontally for " + w + "x" + h);
                        assertTrue(g.tabBarY() >= 14,
                                "tabBarY leaves room for title at " + w + "x" + h + " got " + g.tabBarY());
                        assertTrue(g.panelY() + g.panelH() <= h,
                                "panel fits vertically for " + w + "x" + h);
                        assertTrue(g.contentW() >= 120,
                                "contentW >= 120 for " + w + "x" + h);
                        if (auditVisible && !auditCollapsed) {
                            assertTrue(g.auditW() >= AdminPanelLayout.AUDIT_MIN_W
                                            && g.auditW() <= AdminPanelLayout.AUDIT_MAX_W,
                                    "auditW clamped for " + w + "x" + h + " got " + g.auditW());
                            assertTrue(g.auditX() + g.auditW() <= g.panelX() + g.panelW(),
                                    "audit column stays inside panel");
                            if (g.panelW() >= AdminPanelLayout.AUDIT_FULL_PANEL_W) {
                                assertEquals(AdminPanelLayout.AUDIT_MAX_W, g.auditW(),
                                        "wide panel keeps full 168px audit width");
                            } else {
                                assertTrue(g.auditW() < AdminPanelLayout.AUDIT_MAX_W,
                                        "narrow panel shrinks audit width proportionally");
                            }
                        } else {
                            assertEquals(0, g.auditW(), "audit collapsed/hidden sets auditW=0");
                        }
                    }
                }
            }
        }
    }

    @Test
    void distributeWidthsNeverOverflowsTabsFactionsOrActionBar() {
        // 7 English top tabs inside narrow 409px panel
        int[] englishTabs = {88, 72, 80, 100, 84, 72, 96};
        int tabGap = AdminPanelLayout.tabGapFor(409, englishTabs, 3);
        int[] fittedTabs = AdminPanelLayout.distributeWidths(409, tabGap, englishTabs, false);
        assertEquals(7, fittedTabs.length);
        int totalTabW = tabGap * 6;
        for (int tw : fittedTabs) {
            assertTrue(tw > 0);
            totalTabW += tw;
        }
        assertEquals(409, totalTabW, "cramped tabs must fit exactly within panelW");

        // 7 tabs inside wide 760px panel keep natural widths
        int wideGap = AdminPanelLayout.tabGapFor(760, englishTabs, 3);
        int[] wideTabs = AdminPanelLayout.distributeWidths(760, wideGap, englishTabs, false);
        assertArrayEquals(englishTabs, wideTabs);

        // 5 English faction buttons inside 150px role column
        int[] factions = {52, 52, 36, 51, 46};
        int[] fittedFactions = AdminPanelLayout.distributeWidths(150, 2, factions, true);
        int totalFactionW = 2 * 4;
        for (int fw : fittedFactions) {
            assertTrue(fw > 0);
            totalFactionW += fw;
        }
        assertEquals(150, totalFactionW, "faction bar must fill exact column width");

        // 4 Prebook English action buttons inside narrow 240px contentW
        int[] prebookButtons = {48, 86, 76, 86};
        int[] fittedButtons = AdminPanelLayout.distributeWidths(240, 4, prebookButtons, false);
        int totalBtnW = 4 * 3;
        for (int bw : fittedButtons) {
            assertTrue(bw > 0);
            totalBtnW += bw;
        }
        assertTrue(totalBtnW <= 240, "action buttons must not overflow contentW");
    }

    private static JsonObject parseLang(Path file) throws Exception {
        assertTrue(Files.isRegularFile(file), "Missing lang file: " + file);
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
