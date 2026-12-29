package com.lesha_top1972.basedefense.skill;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Server-authoritative strides ending before contact. */
final class CounterStep {
    private CounterStep() {}

    record Run(Vec3d start,Vec3d delta,int first,int length) {}

    private static void advance(ServerPlayerEntity player, Skills.Active cast,int age) {
        Run r=cast.run;
        int index=age-r.first;
        if (index>=r.length) { cast.run=null; return; }
        Vec3d here=player.getPos();
        Vec3d next=r.start.add(r.delta.multiply(TestSequence.progress(index,r.length)));
        Vec3d step=new Vec3d(next.x-here.x,0,next.z-here.z);
        if (step.length()>1.5 || Math.abs(here.y-r.start.y)>1.05) { cast.run=null; return; }
        Vec3d safe=sweep(player.getServerWorld(),player,new Vec3d(here.x,r.start.y,here.z),step);
        if (safe.squaredDistanceTo(next)>.001 || index+1==r.length) cast.run=null;
        player.move(net.minecraft.entity.MovementType.SELF,safe.subtract(here));
        StrengthTest.syncStride(player);
    }

    static void tick(ServerPlayerEntity player, Skills.Active cast, int age) {
        int hit = SkillTimeline.COUNTER.hit(0);
        boolean back = age >= 8 && age <= hit-8 && !cast.steppedBack;
        boolean forward = age >= hit-4 && age <= hit-3 && !cast.lunged;
        if (age>=hit) { cast.run=null; return; }
        if (!back && !forward && cast.run==null) return;
        ServerWorld world = player.getServerWorld();
        if (player.hasVehicle() || player.hasPassengers() || player.isFallFlying() || player.isSleeping()
                || player.getAbilities().flying || player.isSwimming() || player.isTouchingWater()
                || player.isInLava()) return;
        // Vanilla knockback often leaves the defender above the ground during the load.
        // Only finish the descent over the original floor, never bridge a drop.
        double rise = player.isOnGround() ? 0 : player.getY() - cast.counterFloor;
        if (!player.isOnGround() && !(rise >= 0 && rise <= 1.05)) return;
        if (!(world.getEntity(cast.counterTarget) instanceof LivingEntity enemy)
                || !enemy.isAlive() || enemy.isSpectator() || !player.canSee(enemy)
                || player.squaredDistanceTo(enemy) > BlockTremorSkill.HIT_REACH * BlockTremorSkill.HIT_REACH) return;

        if (cast.run!=null) {
            advance(player,cast,age);
            return;
        }
        Vec3d start = player.getPos().subtract(0,rise,0);
        Vec3d delta = enemy.getPos().subtract(start);
        double distance = delta.horizontalLength();
        if (distance < .01 || Math.abs(delta.y) > 1.5) return;
        Vec3d axis = new Vec3d(delta.x / distance, 0, delta.z / distance);
        double gap = .55 + (player.getWidth() + enemy.getWidth()) * .5;
        // Count incoming knockback toward the windup. Close opponents need more runway.
        double length = back ? Math.min(2.35, Math.min(gap + 2.55 - distance,
                BlockTremorSkill.HIT_REACH - player.distanceTo(enemy) - .1))
                             : Math.min(4.2, distance - gap);
        if (length < .12) return;
        Vec3d step = axis.multiply((back ? -1 : 1) * length);
        Vec3d end = sweep(world, player, start, step);
        if (end.squaredDistanceTo(start) < .12*.12) return;

        if (back) cast.steppedBack = true;
        else cast.lunged = true;
        cast.run=new Run(start,end.subtract(start),age,Math.min(4,(back?hit-4:hit)-age));
        advance(player,cast,age);
        Skills.sendStep(player, start, end, forward);
        grit(world, start, back ? 3 : 10);
        grit(world, end, back ? 5 : 7);
        if (forward) {
            world.playSound(null, start.x, start.y, start.z, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                    SoundCategory.PLAYERS, .66f, .72f);
            if (start.distanceTo(end) > 1.3) grit(world, start.lerp(end, .42), 3);
        }
        var sound = world.getBlockState(BlockPos.ofFloored(end.x,end.y-.05,end.z)).getSoundGroup();
        world.playSound(null, end.x, end.y, end.z, sound.getStepSound(), SoundCategory.PLAYERS,
                back ? .52f : .85f, back ? .86f : .72f);
    }

    static Vec3d sweep(net.minecraft.world.World world, net.minecraft.entity.player.PlayerEntity player, Vec3d start, Vec3d step) {
        return sweep(world,player,start,step,null);
    }

    static Vec3d sweep(net.minecraft.world.World world, net.minecraft.entity.player.PlayerEntity player, Vec3d start, Vec3d step, LivingEntity through) {
        int count = (int)Math.ceil(step.length() / .1);
        Vec3d last = start;
        Box origin = player.getBoundingBox().stretch(0,start.y-player.getY(),0);
        Box previous = origin;
        for (int i=1; i<=count; i++) {
            Vec3d offset = step.multiply((double)i/count);
            Vec3d next = start.add(offset);
            Box body = origin.offset(offset);
            Box swept = previous.union(body);
            if (!world.getWorldBorder().contains(swept.minX,swept.minZ)
                    || !world.getWorldBorder().contains(swept.maxX,swept.maxZ)) break;
            boolean unsafe = false;
            Box area = swept.stretch(0,-.06,0).contract(.001);
            for (BlockPos pos : BlockPos.iterate(BlockPos.ofFloored(area.minX,area.minY,area.minZ),
                    BlockPos.ofFloored(area.maxX,area.maxY,area.maxZ))) {
                if (!world.isChunkLoaded(pos) || dangerous(world.getBlockState(pos))) {
                    unsafe = true;
                    break;
                }
            }
            if (unsafe || !world.isSpaceEmpty(player,swept)
                    || !world.getOtherEntities(player,swept,e -> e != through && e instanceof LivingEntity && e.isAlive()
                            && !e.isSpectator() && !e.getBoundingBox().intersects(player.getBoundingBox())).isEmpty()) break;
            if (!supported(world,player,next)) break;
            previous = body;
            last = next;
        }
        return last;
    }

    static boolean supported(net.minecraft.world.World world, net.minecraft.entity.player.PlayerEntity player, Vec3d pos) {
        Box sole = new Box(pos.x-.09,pos.y-.06,pos.z-.09,pos.x+.09,pos.y,pos.z+.09);
        return world.getBlockCollisions(player,sole).iterator().hasNext();
    }

    private static boolean dangerous(BlockState s) {
        return !s.getFluidState().isEmpty() || s.isIn(BlockTags.FIRE) || s.isOf(Blocks.POWDER_SNOW)
                || s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.CACTUS) || s.isOf(Blocks.SWEET_BERRY_BUSH)
                || s.isOf(Blocks.CAMPFIRE) || s.isOf(Blocks.SOUL_CAMPFIRE) || s.isOf(Blocks.WITHER_ROSE)
                || s.isOf(Blocks.NETHER_PORTAL) || s.isOf(Blocks.END_PORTAL);
    }

    private static void grit(ServerWorld world, Vec3d point, int amount) {
        BlockState floor = world.getBlockState(BlockPos.ofFloored(point.x,point.y-.05,point.z));
        if (!floor.isAir()) world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, floor),
                point.x,point.y+.08,point.z,amount,.19,.035,.19,.095);
    }
}
