package io.qihai.role.lasthope;

import io.qihai.register.QihaiRoles;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LastHopeGuardTest {
    @Test void denyDifferentRoleAndRemovalOnlyWhileAlive() {
        var other = ResourceLocation.parse("test:other");
        assertTrue(LastHopeRoleChangeGuard.shouldBlock(true, other));
        assertTrue(LastHopeRoleChangeGuard.shouldBlock(true, null));
        assertFalse(LastHopeRoleChangeGuard.shouldBlock(true, QihaiRoles.LAST_HOPE_ID));
        assertFalse(LastHopeRoleChangeGuard.shouldBlock(false, other));
        assertFalse(LastHopeRoleChangeGuard.shouldBlock(false, null));
    }

    @Test void exceptionRestoresProtectionEvenAfterNestedAuthorization() {
        assertThrows(IllegalStateException.class, () -> LastHopeRoleChangeGuard.runAllowed(() -> {
            LastHopeRoleChangeGuard.runAllowed(() -> assertFalse(LastHopeRoleChangeGuard.shouldBlock(true, null)));
            assertFalse(LastHopeRoleChangeGuard.shouldBlock(true, null));
            throw new IllegalStateException("admin action failed");
        }));
        assertTrue(LastHopeRoleChangeGuard.shouldBlock(true, null));
    }
}
