package io.qihai.role;

import com.habitrain.core.api.role.v2.definition.RoleSpawnProfile;
import io.qihai.role.oldertrapper.OlderTrapperRole;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies QiHai roles' natural-spawn contracts against upstream {@code SRERole.getRoundMaxCount}:
 * locked/modifier-driven roles must pass {@code defaultMax(0)} (never {@code -1}, which bypasses
 * {@code enableChance} and skips {@code ROLE_MAX} zeroing), and naturally spawning roles must
 * return {@code 1} for normal match sizes.
 */
class QihaiRoleSpawnContractTest {

    @Test
    void lockedAndModifierOnlyRoleConstructorsSetDefaultMaxZeroNotMinusOne() throws Exception {
        assertDefaultMaxZeroInConstructor("io/qihai/role/goc/GocAgentRole.class");
        assertDefaultMaxZeroInConstructor("io/qihai/role/merchant/ElevenMerchantRole.class");
        assertDefaultMaxZeroInConstructor("io/qihai/role/lasthope/LastHopeRole.class");
    }

    @Test
    void providerNeverPassesNegativeDefaultMaxAndSetsUnboundedPlayerWindow() throws Exception {
        ClassNode cn = readClass("io/qihai/role/QihaiRoleExtensionProvider.class");
        int defaultMaxCalls = 0;
        int maxPlayerCountMinusOneCalls = 0;
        for (MethodNode method : cn.methods) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call
                        && "com/habitrain/core/api/role/v2/definition/RoleSpawnProfile$Builder".equals(call.owner)) {
                    AbstractInsnNode prev = previousRealInsn(insn);
                    if ("defaultMax".equals(call.name)) {
                        defaultMaxCalls++;
                        assertNotNull(prev, "defaultMax call must have preceding int argument in " + method.name);
                        assertTrue(prev.getOpcode() != Opcodes.ICONST_M1,
                                "QihaiRoleExtensionProvider." + method.name
                                        + " must not pass defaultMax(-1); use defaultMax(0) to disable natural spawn");
                    } else if ("maxPlayerCount".equals(call.name)
                            && prev != null && prev.getOpcode() == Opcodes.ICONST_M1) {
                        maxPlayerCountMinusOneCalls++;
                    }
                }
            }
        }
        assertTrue(defaultMaxCalls >= 6, "Expected at least 6 defaultMax calls in QihaiRoleExtensionProvider");
        assertTrue(maxPlayerCountMinusOneCalls >= 5,
                "Expected explicit maxPlayerCount(-1) on QiHai natural/locked role definitions");
    }

    @Test
    void olderTrapperAllowsNormalMatchSizes() {
        List<ServerPlayer> twelvePlayers = Collections.nCopies(12, null);
        OlderTrapperRole olderTrapper = new OlderTrapperRole(
                QihaiRoleExtensionProvider.OLDER_TRAPPER.location());
        assertEquals(1, olderTrapper.getRoundMaxCount(null, null, twelvePlayers, "train"));
    }

    private static void assertDefaultMaxZeroInConstructor(String classResource) throws Exception {
        ClassNode cn = readClass(classResource);
        boolean foundSetDefaultMax = false;
        for (MethodNode method : cn.methods) {
            if (!"<init>".equals(method.name)) {
                continue;
            }
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call && "setDefaultMax".equals(call.name)) {
                    foundSetDefaultMax = true;
                    AbstractInsnNode prev = previousRealInsn(insn);
                    assertTrue(prev instanceof InsnNode && prev.getOpcode() == Opcodes.ICONST_0,
                            classResource + " constructor must call setDefaultMax(0), found opcode "
                                    + (prev == null ? "null" : prev.getOpcode()));
                }
            }
        }
        assertTrue(foundSetDefaultMax, classResource + " constructor must call setDefaultMax(0)");
    }

    private static AbstractInsnNode previousRealInsn(AbstractInsnNode insn) {
        AbstractInsnNode cur = insn.getPrevious();
        while (cur != null && cur.getOpcode() < 0) {
            cur = cur.getPrevious();
        }
        return cur;
    }

    private static ClassNode readClass(String resource) throws Exception {
        try (InputStream in = QihaiRoleSpawnContractTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(in, "Missing class resource: " + resource);
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            return cn;
        }
    }
}
