package com.lesha_top1972.basedefense.client.item;

import com.lesha_top1972.basedefense.item.SyringeItem;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.joml.Vector3f;

public final class SyringeMotionCheck {
    private static void require(boolean valid,String message) {
        if(!valid)throw new AssertionError(message);
    }
    public static void main(String[] args) {
        require(SyringeItem.USE_TICKS==80 && SyringeItem.COOLDOWN_TICKS==600,"timings");
        require(SyringeItem.SPEED_TICKS==1800 && SyringeItem.REGEN_TICKS==400 && SyringeItem.HUNGER_TICKS==600,"status lengths");
        require(SyringeItem.Formula.ADRENALINE.spirit==5 && SyringeItem.Formula.NEUROSTIM.spirit==20
                && SyringeItem.Formula.OVERDRIVE.spirit==50 && SyringeItem.OVERDRIVE_COST==10,"formula");
        float maxFirst=0,maxThird=0,maxStretch=0;
        for(boolean right:new boolean[]{false,true}){
            float previous=0;
            for(int i=0;i<=320;i++){
                float t=i/4f;
                float press=SyringeMotion.press(t);
                require(press>=previous && press>=0 && press<=1,"plunger");
                previous=press;
                var pose=SyringeRender.sampleFirst(t,right);
                require(pose.grip().isFinite() && pose.axis().isFinite() && pose.contact().isFinite(),"first pose");
                require(Math.abs(pose.axis().length()-1)<.001f,"FP axis");
                maxStretch=Math.max(maxStretch,Math.max(pose.mainStretch(),pose.offStretch()));
                if(t>=32 && t<=62){
                    float error=new Vector3f(pose.grip()).fma(-7*.79f/16f,pose.axis()).distance(pose.contact());
                    maxFirst=Math.max(maxFirst,error);
                }
                PlayerEntityModel<?> pm=new PlayerEntityModel<>(TexturedModelData.of(
                        PlayerEntityModel.getTexturedModelData(Dilation.NONE,!right),64,64).createModel(),!right);
                var state=new SyringeRender.ThirdPose();
                SyringeRender.sampleThird(pm,t,right,state);
                require(state.grip.isFinite()&&state.axis.isFinite()&&state.contact.isFinite(),"third pose");
                require(Math.abs(state.axis.length()-1)<.001f,"TP axis");
                if(t>=32 && t<=62){
                    float error=new Vector3f(state.grip).fma(-7*.72f,state.axis).distance(state.contact);
                    maxThird=Math.max(maxThird,error);
                }
            }
        }
        System.out.printf("642 samples per view, both handednesses: FP contact error %.4f blocks, TP %.3f pixels, FP max stretch %.3f%n",maxFirst,maxThird,maxStretch);
        require(maxFirst<.03f,"FP tip drifts off contact");
        require(maxThird<1.6f,"TP tip drifts off contact");
        require(maxStretch<1.34f,"FP reach");
    }
}
