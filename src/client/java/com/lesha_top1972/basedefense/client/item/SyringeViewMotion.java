package com.lesha_top1972.basedefense.client.item;

import org.joml.Vector3f;

/**
 * First-person choreography in view space. Full-size 4 x 12 x 4 (or 3 x 12 x 4)
 * Minecraft arms, translated away from the optical centre rather than thinned.
 * The hand is the distal end of the arm; its grip and the barrel move together.
 */
final class SyringeViewMotion {
    static final float SCALE = .64f;
    static final float PIXEL = 1f / 16;
    static final float LENGTH = 12 * PIXEL;
    static final float LENGTH_PIXEL = PIXEL;
    static final float NEEDLE = 7 * SCALE / 16;
    static final float SLEEVE = .25f;
    private SyringeViewMotion() {}

    record ArmFrame(Vector3f origin, Vector3f across, Vector3f direction, Vector3f normal) {
        Vector3f point(float x, float y, float z) {
            return new Vector3f(origin).fma(x * PIXEL, across)
                    .fma(y * PIXEL, direction).fma(z * PIXEL, normal);
        }
    }
    record Pose(ArmFrame main, ArmFrame support, Vector3f grip, Vector3f axis, Vector3f contact) {}

    private static Vector3f v(float x, float y, float z) { return new Vector3f(x, y, z); }
    private static Vector3f mirror(Vector3f p, float sign) { return p.mul(sign, 1, 1); }

    private static ArmFrame arm(Vector3f origin, Vector3f direction, Vector3f facing) {
        Vector3f y = new Vector3f(direction).normalize();
        Vector3f z = new Vector3f(facing).fma(-facing.dot(y), y).normalize();
        Vector3f x = new Vector3f(y).cross(z).normalize();
        return new ArmFrame(origin, x, y, z);
    }

    static Pose sample(float time, boolean right) {
        final float sign = right ? 1 : -1;
        float lift = SyringeMotion.lift(time);
        float approach = SyringeMotion.ease(time,14,26) * (1 - SyringeMotion.ease(time,65,71));
        float press = SyringeMotion.press(time);
        float recoil = SyringeMotion.recoil(time);
        // The open support forearm sweeps across the lower edge first, with its hand
        // beyond the contact. The two arms do not form a pair of upright crossed sticks.
        float supportLift = SyringeMotion.ease(time, 3, 21) * (1 - SyringeMotion.ease(time, 66, 79));
        Vector3f supportEnd = v(-.46f, -1.198f, -1.19f)
                .lerp(v(.15f, -.788f, -1.25f), supportLift);
        supportEnd.add(.012f * approach, -.022f * recoil - .016f * press * approach, 0);
        Vector3f supportDir = v(.43f, .73f, -.53f)
                .lerp(v(.94f, .12f, -.28f), supportLift).normalize();
        mirror(supportEnd, sign);
        mirror(supportDir, sign);
        ArmFrame support = arm(new Vector3f(supportEnd).fma(-LENGTH, supportDir), supportDir, v(0, 1, 0));
        Vector3f contact = support.point(0, 10.3f, 2.04f);

        // Original grip positions and timing: prepare forward, pause above the sleeve,
        // a short deliberate downward action, hold the contact, then withdraw along the same axis.
        Vector3f readyAxis = v(.28f, .95f, .08f).normalize()
                .lerp(v(.40f, .91f, .11f).normalize(), lift).normalize();
        Vector3f injectAxis = v(.90f, .55f, .17f).normalize();
        Vector3f axis = mirror(readyAxis.lerp(injectAxis, approach).normalize(), sign);
        Vector3f present = mirror(v(.69f, -.628f, -1.14f)
                .lerp(v(.69f, -.648f, -1.24f), lift), sign);
        float hover = .038f * SyringeMotion.ease(time,18,23) * (1 - SyringeMotion.ease(time,27,32));
        float extract = .060f * SyringeMotion.ease(time,62,65) * (1 - SyringeMotion.ease(time,65,71));
        Vector3f grip = present.lerp(new Vector3f(contact).fma(NEEDLE + hover + extract, axis), approach);

        // Arm and fist share one cubic skin mesh. The barrel is set into the front of
        // the fist, leaving the coloured window and both ends visible instead of floating on the skin.
        Vector3f mainDir = mirror(v(-.50f, .46f, -.73f)
                .lerp(v(-.52f, .40f, -.75f), lift)
                .lerp(v(-.80f, .25f, -.45f), approach).normalize(), sign);
        ArmFrame basis = arm(v(0, 0, 0), mainDir, v(0, .12f, 1));
        Vector3f mainOrigin = new Vector3f(grip).fma(-1.98f * PIXEL, basis.normal())
                .fma(-10.4f * PIXEL, basis.direction());
        ArmFrame main = new ArmFrame(mainOrigin, basis.across(), basis.direction(), basis.normal());
        return new Pose(main, support, grip, axis, contact);
    }
}
