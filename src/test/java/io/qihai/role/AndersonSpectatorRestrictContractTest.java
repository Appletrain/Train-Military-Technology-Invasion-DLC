package io.qihai.role;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AndersonSpectatorRestrictContractTest {

    private static List<String> calls(Class<?> type, String method) throws IOException {
        var owner = new ClassNode();
        try (var stream = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(owner, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        List<String> calls = new ArrayList<>();
        for (var candidate : owner.methods) {
            if (!candidate.name.equals(method) && !candidate.name.startsWith("lambda$" + method + "$")) continue;
            for (var insn : candidate.instructions) {
                if (insn instanceof MethodInsnNode call) {
                    calls.add(call.owner.substring(call.owner.lastIndexOf('/') + 1) + "." + call.name);
                }
            }
        }
        assertFalse(calls.isEmpty(), method);
        return calls;
    }

    @Test
    void registerHooksMidGameJoinAfterDefaultPhase() throws IOException {
        List<String> registerCalls = calls(AndersonSpectatorIdentityRestrict.class, "register");
        assertTrue(registerCalls.contains("Event.addPhaseOrdering"),
                "Anderson spectator restriction must order JOIN after default join phase");
        assertTrue(registerCalls.contains("AndersonSpectatorIdentityRestrict.onPlayerJoin"),
                "Anderson spectator restriction must handle mid-game player joins");

        List<String> joinCalls = calls(AndersonSpectatorIdentityRestrict.class, "onPlayerJoin");
        assertTrue(joinCalls.contains("AndersonSpectatorIdentityRestrict.isActive"),
                "Mid-game join handler must check whether Anderson restriction is active");
        assertTrue(joinCalls.contains("GameUtils.isPlayerSpectator"),
                "Mid-game join handler must only restrict spectators");
        assertTrue(joinCalls.contains("AndersonSpectatorIdentityRestrict.applyToSpectator"),
                "Mid-game join handler must reuse applyToSpectator");
    }

    @Test
    void penaltyMessagesClarifyHiddenInvisibleTargetsAcrossLocales() throws IOException {
        String prop = System.getProperty("qihai.projectDir");
        Path root = prop != null ? Path.of(prop) : Path.of("").toAbsolutePath();
        Path langDir = root.resolve("src/main/resources/assets/qihai/lang");
        String zhCn = Files.readString(langDir.resolve("zh_cn.json"), StandardCharsets.UTF_8);
        String zhTw = Files.readString(langDir.resolve("zh_tw.json"), StandardCharsets.UTF_8);
        String enUs = Files.readString(langDir.resolve("en_us.json"), StandardCharsets.UTF_8);
        assertTrue(zhCn.contains("隐身目标"), "zh_cn Anderson penalty message should clarify hidden invisible targets");
        assertTrue(zhTw.contains("隱身目標"), "zh_tw Anderson penalty message should clarify hidden invisible targets");
        assertTrue(enUs.contains("invisible targets"), "en_us Anderson penalty message should clarify hidden invisible targets");
    }
}
