package com.lesha_top1972.basedefense.client.weapon;

import com.lesha_top1972.basedefense.Basedefense;
import com.lesha_top1972.basedefense.item.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** The same solid forging in an item frame, on the ground or in a mob's hand.
 * The inventory uses a dedicated pixel silhouette, legible at 16 physical pixels. */
final class HammerDisplay {
    private HammerDisplay(){}
    private static final Identifier ICON=new Identifier(Basedefense.MOD_ID,"textures/item/hammer.png");

    static void init(){
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.HAMMER,(stack,mode,m,buffers,light,overlay)->{
            if(mode==net.minecraft.client.render.model.json.ModelTransformationMode.GUI){
                var sink=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(ICON));
                pixel(m.peek(),sink,0,0,light,overlay);
                pixel(m.peek(),sink,1,0,light,overlay);
                pixel(m.peek(),sink,1,1,light,overlay);
                pixel(m.peek(),sink,0,1,light,overlay);
                return;
            }
            float grip=switch(mode){
                case FIRST_PERSON_LEFT_HAND,FIRST_PERSON_RIGHT_HAND,THIRD_PERSON_LEFT_HAND,THIRD_PERSON_RIGHT_HAND->8;
                default->17.5f;
            };
            m.push();
            m.translate(.5f,.5f,.5f);
            m.scale(.0625f,.0625f,.0625f);
            m.translate(0,-grip,0);
            HammerMesh.draw(m.peek(),buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(HammerRender.WHITE)),light,overlay,0);
            m.pop();
        });
    }
    private static void pixel(MatrixStack.Entry transform,VertexConsumer sink,float x,float y,int light,int overlay){
        sink.vertex(transform.getPositionMatrix(),x,y,.5f).color(255,255,255,255)
                .texture(x,1-y).overlay(overlay).light(light)
                .normal(transform.getNormalMatrix(),0,0,1).next();
    }
}
