package io.qihai.content.combat;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WeaponHitboxTest {

    @Test
    void headArmOverlapPrioritizesHeadZone() {
        Vec3 feet = new Vec3(10.0, 64.0, 20.0);
        // Local (-0.23, 1.46, 0.0) lies inside both HEAD.inflate(0.08) and LIMBS.inflate(0.08);
        // zoneAt must return HEAD immediately rather than letting later LIMBS entries overwrite it.
        Vec3 overlapWorld = feet.add(0.23, 1.46, 0.0);
        assertEquals(
                WeaponHitZone.HEAD,
                WeaponHitbox.zoneAt(feet, WeaponHitbox.STANDING_HEIGHT, 0.0f, 0.0f, overlapWorld));
    }

    @Test
    void headFrameRotatesIndependentlyOfBodyYaw() {
        Vec3 feet = Vec3.ZERO;
        // Body yaw 0 deg faces +Z (arms extend along X axis to +/-0.72).
        // Head yaw 90 deg faces -X.
        WeaponHitbox.PartHit armRay = WeaponHitbox.clipRay(
                feet,
                WeaponHitbox.STANDING_HEIGHT,
                0.0f,
                90.0f,
                new Vec3(-0.50, 1.10, -2.0),
                new Vec3(-0.50, 1.10, 2.0));
        assertNotNull(armRay, "Extended arm along body X axis must be hit when bodyYaw=0");
        assertEquals(WeaponHitZone.LIMBS, armRay.zone());

        // If torso had erroneously used headYaw=90, (-0.50, 1.10, z=0) would be forward of torso and miss;
        // along Z=0.50 (which is lateral in headYaw=90 but empty in bodyYaw=0), torso/arms must miss.
        WeaponHitbox.PartHit emptyAheadOfTorso = WeaponHitbox.clipRay(
                feet,
                WeaponHitbox.STANDING_HEIGHT,
                0.0f,
                90.0f,
                new Vec3(-2.0, 1.10, 0.55),
                new Vec3(2.0, 1.10, 0.55));
        assertNull(emptyAheadOfTorso, "Arms must follow bodyYaw rather than headYaw");

        WeaponHitbox.PartHit headRay = WeaponHitbox.clipRay(
                feet,
                WeaponHitbox.STANDING_HEIGHT,
                0.0f,
                90.0f,
                new Vec3(-2.0, 1.65, 0.0),
                new Vec3(2.0, 1.65, 0.0));
        assertNotNull(headRay, "Head ray must hit rotated head box");
        assertEquals(WeaponHitZone.HEAD, headRay.zone());
    }

    @Test
    void crouchingScalesHitboxHeightProportionally() {
        Vec3 feet = Vec3.ZERO;
        double crouchHeight = 1.5;

        // Standing head top (y = 1.85) must miss when crouching at height 1.5 (scaled max ~1.625).
        assertNull(WeaponHitbox.zoneAt(feet, crouchHeight, 0.0f, 0.0f, new Vec3(0.0, 1.85, 0.0)));

        // Scaled head center (1.68 * (1.5 / 1.8) = 1.40) must register as HEAD.
        assertEquals(
                WeaponHitZone.HEAD,
                WeaponHitbox.zoneAt(feet, crouchHeight, 0.0f, 0.0f, new Vec3(0.0, 1.40, 0.0)));
    }

    @Test
    void authoritativeHitZoneDefaultsSafelyAndHeightRatioBoundariesHold() {
        assertEquals(WeaponHitZone.BODY, WeaponHitZone.resolveAuthoritative(null, null, 64.0));
        assertEquals(WeaponHitZone.HEAD, WeaponHitZone.fromHeightRatio(0.90f));
        assertEquals(WeaponHitZone.BODY, WeaponHitZone.fromHeightRatio(0.60f));
        assertEquals(WeaponHitZone.LIMBS, WeaponHitZone.fromHeightRatio(0.20f));
    }
}
