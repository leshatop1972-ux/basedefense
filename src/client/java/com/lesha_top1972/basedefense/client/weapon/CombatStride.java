package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.weapon.BloodBladesSequence;
import com.lesha_top1972.basedefense.skill.SpearCombat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.MovementType;

/** One grounded push per accepted animation. No saved destination or catch-up. */
final class CombatStride {
    private boolean stopped;
    private float heading;
    void reset(int age){stopped=age!=0;}

    void advance(MinecraftClient c,boolean available,int stage,int until,boolean hammer){
        if(stopped || until<1 || until>4)return;
        var p=c.player;
        if(p==null || !available || c.currentScreen!=null || !p.isOnGround() || p.isSneaking()
                || p.input.jumping || p.hasPassengers() || p.isTouchingWater() || p.isInLava()
                || p.getAbilities().flying || p.input.movementForward<0 || Math.abs(p.input.movementSideways)>.01f){
            stopped=true;
            return;
        }
        if(until==4)heading=p.getYaw();
        float offset=net.minecraft.util.math.MathHelper.wrapDegrees(heading-p.getYaw());
        if(Math.abs(offset)>32){stopped=true;return;}
        double distance=hammer
                ? switch(stage){case 0->.61;case 1->.34;case 2->.71;default->.86;}
                    *switch(until){case 4->.13;case 3->.37;case 2->.35;default->.15;}
                : BloodBladesSequence.beat(stage).step(until);
        var from=p.getPos();
        var delta=SpearCombat.stride(p,distance,offset);
        if(delta.lengthSquared()>1e-8)p.move(MovementType.SELF,delta);
        if(from.distanceTo(p.getPos())<distance-.001)stopped=true;
    }
}
