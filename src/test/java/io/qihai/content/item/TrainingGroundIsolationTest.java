package io.qihai.content.item;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrainingGroundIsolationTest {
    @AfterEach
    void clear() {
        TrainingGroundIsolation.clearCurrentThread();
    }

    @Test
    void inactivePlayerQueriesDoNotCreateActorDeques() throws ReflectiveOperationException {
        var field = TrainingGroundIsolation.class.getDeclaredField("ACTOR_STACK");
        field.setAccessible(true);
        var local = (ThreadLocal<?>) field.get(null);
        TrainingGroundIsolation.clearCurrentThread();
        for (int i = 0; i < 40; i++) {
            assertNull(TrainingGroundIsolation.currentActor());
            assertFalse(TrainingGroundIsolation.shouldFilterTargets());
            assertTrue(TrainingGroundIsolation.canCurrentActorAffect(null));
            assertNull(local.get());
        }
        TrainingGroundIsolation.pushActor(null);
        TrainingGroundIsolation.popActor(null);
        assertNull(local.get());
    }
}
