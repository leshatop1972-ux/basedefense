package com.lesha_top1972.basedefense.client.item;

import org.joml.Vector3f;

/**
 * Authored camera-space poses, not a world-space shoulder IK chain.
 * Each visible arm is a rigid Minecraft cuboid. Its proximal end stays below the view;
 * the distal end and the local skin axes move together, with no interpolated twist.
 */
final class SyringeViewMotion {
    static final float SCALE = .35f;
    static final float PIXEL = .041f;
    static final float LENGTH = .67f;
    static final float LENGTH_PIXEL = LENGTH / 12;
    static final float NEEDLE = 7 * SCALE / 16;
    static final float SLEEVE = .25f;
    private SyringeViewMotion() {}

    record ArmFrame(Vector3f origin, Vector3f across, Vector3f direction, Vector3f normal) {
        // Coordinates in the vanilla arm's 4 x 12 x 4 pixel box.
        Vector3f point(float x, float y, float z) {
            return new Vector3f(origin).fma(x * PIXEL, across)
                    .fma(y * LENGTH_PIXEL, direction).fma(z * PIXEL, normal);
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
        float approach = SyringeMotion.ease(time,14,29) * (1 - SyringeMotion.ease(time,65,70));
        float press = SyringeMotion.press(time);
        float recoil = SyringeMotion.recoil(time);
        // A separate, slightly delayed support-arm lift and early release.
        float supportLift = SyringeMotion.ease(time, 3, 20) * (1 - SyringeMotion.ease(time, 65, 77));
        Vector3f supportEnd = v(-.40f, -1.04f, -1.06f)
                .lerp(v(.35f, -.551f, -1.14f), supportLift);
        supportEnd.add(.012f * approach, -.016f * recoil - .010f * press * approach, 0);
        Vector3f supportDir = v(.44f, .76f, -.48f)
                .lerp(v(.72f, .28f, -.63f), supportLift).normalize();
        mirror(supportEnd, sign);
        mirror(supportDir, sign);
        ArmFrame support = arm(new Vector3f(supportEnd).fma(-LENGTH, supportDir), supportDir, v(0, 1, 0));
        // Same physical point in both skin variants. The needle follows it through the small settling motion.
        Vector3f contact = support.point(0, 7.5f, 2.03f);

        Vector3f readyAxis = v(.50f, .86f, .08f).normalize()
                .lerp(v(.43f, .89f, .10f).normalize(), lift).normalize();
        Vector3f injectAxis = v(.20f, .97f, .10f).normalize();
        Vector3f axis = mirror(readyAxis.lerp(injectAxis, approach).normalize(), sign);
        Vector3f present = mirror(v(.57f, -.55f, -1.02f)
                .lerp(v(.48f, -.47f, -1.12f), lift), sign);
        float hover = .018f * SyringeMotion.ease(time,19,24) * (1 - SyringeMotion.ease(time,27,32));
        float extract = .040f * SyringeMotion.ease(time,62,65) * (1 - SyringeMotion.ease(time,65,70));
        Vector3f grip = present.lerp(new Vector3f(contact).fma(NEEDLE + hover + extract, axis), approach);

        // Place the barrel against the camera-facing side of the closed hand, not inside its center.
        // The plunger and needle remain visible on opposite sides; the arm stays a solid block.
        Vector3f mainDir = mirror(v(-.40f, .59f, -.65f)
                .lerp(v(-.55f, .52f, -.65f), lift)
                .lerp(v(-.69f, .39f, -.61f), approach).normalize(), sign);
        ArmFrame basis = arm(v(0, 0, 0), mainDir, v(0, 0, 1));
        Vector3f mainOrigin = new Vector3f(grip).fma(-2.05f * PIXEL, basis.normal())
                .fma(-10.55f * LENGTH_PIXEL, basis.direction());
        ArmFrame main = new ArmFrame(mainOrigin, basis.across(), basis.direction(), basis.normal());
        return new Pose(main, support, grip, axis, contact);
    }
}
