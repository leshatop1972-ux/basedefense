"""Bake the game's two HUD passes into the Action camera, without callbacks."""
import bpy

def install(scene, frames):
    scene.use_nodes=True
    graph=scene.node_tree
    graph.nodes.clear()
    def node(kind,x,y):
        n=graph.nodes.new("CompositorNode"+kind)
        n.location=(x,y)
        return n
    link=graph.links.new
    def rgb(value):
        return tuple(((value>>shift)&255)/255 for shift in (16,8,0))
    divisor,_,rim,inner,_,tint=frames[0]["shade"]
    # The game blends in display space. Approximate the Standard view transfer
    # with gamma 2.2, after clipping the bright day floor to screen white.
    layer=node("RLayers",-1050,100)
    clamp=node("MixRGB",-830,100)
    clamp.use_clamp=True
    clamp.inputs[0].default_value=0
    link(layer.outputs["Image"],clamp.inputs[1])
    transfer=node("Gamma",-610,100)
    transfer.inputs[1].default_value=1/2.2
    link(clamp.outputs[0],transfer.inputs[0])
    def ramp(name, color):
        tex=bpy.data.images.new(name,width=960,height=540,float_buffer=True)
        tex.colorspace_settings.name="Non-Color"
        data=[]
        for i in range(540):
            a=max(0,1-divisor*min(i+.5,539.5-i)/540)
            data.extend([*color(a),1.]*960)
        tex.pixels[:]=data
        tex.pack()
        y=-240 if name=="Rim" else -610
        source=node("Image",-1030,y)
        source.image=tex
        size=node("Scale",-730,y)
        size.space="RENDER_SIZE"
        size.frame_method="STRETCH"
        link(source.outputs[0],size.inputs[0])
        return size.outputs[0]
    amount=node("Math",-380,-200)
    amount.operation="MULTIPLY"
    link(ramp("Rim",lambda a:(a,a,a)),amount.inputs[0])
    edge=node("MixRGB",-120,100)
    link(amount.outputs[0],edge.inputs[0])
    link(transfer.outputs[0],edge.inputs[1])
    link(ramp("Copper",lambda a:[x*a+y*(1-a) for x,y in zip(rgb(rim),rgb(inner))]),edge.inputs[2])
    wash=node("MixRGB",130,100)
    link(edge.outputs[0],wash.inputs[1])
    wash.inputs[2].default_value=(*rgb(tint),1)
    for i,row in enumerate(frames):
        for socket,k in ((amount.inputs[1],1),(wash.inputs[0],4)):
            socket.default_value=row["shade"][k]/255
            socket.keyframe_insert(data_path="default_value",frame=i)
    back=node("Gamma",380,100)
    back.inputs[1].default_value=2.2
    link(wash.outputs[0],back.inputs[0])
    link(back.outputs[0],node("Composite",640,100).inputs[0])
