package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/** Compare the swing broad phase with vanilla clipped box hits, including grazing rays. */
public final class MeleeRayCheck {
    public static void main(String[] args) {
        Random random = new Random(1972);
        int skipped = 0, contacts = 0;
        for (int i = 0; i < 500_000; i++) {
            double border = switch (i % 3) { case 0 -> 29_999_980; case 1 -> -29_999_980; default -> 0; };
            Vec3d eye = new Vec3d(border, 64, -border);
            Vec3d end = eye.add(Vec3d.fromPolar(random.nextFloat()*180-90, random.nextFloat()*360)
                    .normalize().multiply(4.5));
            Vec3d stop = eye.lerp(end, random.nextDouble());
            Vec3d at = switch (i % 4) {
                case 0 -> eye.lerp(stop, random.nextDouble()).add(5e-8, -5e-8, 0);
                case 1 -> eye.add(-.3, -1.6, -.3);
                default -> eye.add(random.nextDouble()*9-4.5, random.nextDouble()*5-3, random.nextDouble()*9-4.5);
            };
            Box box = new Box(at, at.add(.6, 1.8, .6));
            boolean hit = box.contains(eye) || box.raycast(eye, stop).isPresent();
            boolean possible = MeleeRay.mayHit(eye, end, box);
            if (hit && !possible) throw new AssertionError("Lost contact " + i);
            if (hit) contacts++;
            if (!possible) skipped++;
        }
        if (skipped == 0 || contacts == 0) throw new AssertionError("Missing coverage");
        System.out.println("500000 cases, retained " + contacts + " contacts, rejected " + skipped + " misses");
    }
}
