package com.lesha_top1972.basedefense.client.weapon;

import com.google.gson.Gson;
import com.lesha_top1972.basedefense.weapon.KatanaVariant;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import java.nio.file.*;
import java.util.*;

/** Capture local geometry before texture, camera, lighting and entity transforms. */
final class Fittings implements VertexConsumer {
    final List<double[]> rows=new ArrayList<>();
    double x,y,z;
    int rgb;
    public VertexConsumer vertex(double x,double y,double z){this.x=x;this.y=y;this.z=z;return this;}
    public VertexConsumer color(int r,int g,int b,int a){rgb=(r<<16)|(g<<8)|b;return this;}
    public VertexConsumer texture(float u,float v){return this;}
    public VertexConsumer overlay(int u,int v){return this;}
    public VertexConsumer light(int u,int v){return this;}
    public VertexConsumer normal(float x,float y,float z){return this;}
    public void next(){rows.add(new double[]{x,y,z,rgb});}
    public void fixedColor(int r,int g,int b,int a){}
    public void unfixColor(){}

    static void write(Path file,boolean strength)throws Exception {
        var m=new Matrix4f();
        var n=new Matrix3f();
        var body=new Fittings();
        var detail=new Fittings();
        if(strength){
            CleaverMetal.bodyMesh(m,n,body,0,0,true,0);
            CleaverMetal.drumMesh(m,n,detail,0,0);
        }else{
            KatanaFittings.emit(KatanaVariant.BASE,false,true,m,n,body,0,0);
            KatanaFittings.emit(KatanaVariant.BASE,true,true,m,n,detail,0,0);
        }
        var parts=Map.of(strength?"cleaver":"katana",body.rows,strength?"drum":"saya",detail.rows);
        try(var w=Files.newBufferedWriter(file)){new Gson().toJson(parts,w);}
    }
}
