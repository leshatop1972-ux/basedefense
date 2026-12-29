"""Bake Java quads without per-frame Python callbacks in the saved blend."""
import struct
import bpy
from mathutils import Color

def ribbon(frame, samples, blue):
    if not samples:
        return
    # 60 Hz history. Same active phases and taper as SeveranceFx.sample / blades.
    prev = None
    for idx in range(max(0,frame-10),frame+1):
        t = idx/3
        if not ((21.6<=t<=27.75 if blue else 16.6<=t<=21 or 47<=t<=52)):
            continue
        a,b = samples[idx]
        if prev is not None and (prev[0]-a).length<=8:
            fade = (1-(frame-idx)/10.8)**1.6
            tones=(0x0c1541,0x186fff,0x99ffff) if blue else (0x31130b,0xd34e0e,0xffd18a)
            for f,opacity,color in ((.18,.61,tones[0]),(.72,.87,tones[1]),(.953,1,tones[2])):
                if opacity*fade*255>=4:
                    yield (prev[0].lerp(prev[1],f),a.lerp(b,f),b,prev[1]),color,opacity*fade
        prev = (a,b)

def bake(folder, frames, samples, blue=False):
    mat = bpy.data.materials.new("Copper · impact")
    mat.use_nodes = True
    tree = mat.node_tree
    tree.nodes.clear()
    attr = tree.nodes.new("ShaderNodeVertexColor")
    attr.layer_name = "Pigment"
    emission = tree.nodes.new("ShaderNodeEmission")
    transparent = tree.nodes.new("ShaderNodeBsdfTransparent")
    mix = tree.nodes.new("ShaderNodeMixShader")
    output = tree.nodes.new("ShaderNodeOutputMaterial")
    tree.links.new(attr.outputs["Color"],emission.inputs[0])
    tree.links.new(attr.outputs["Alpha"],mix.inputs[0])
    tree.links.new(transparent.outputs[0],mix.inputs[1])
    tree.links.new(emission.outputs[0],mix.inputs[2])
    tree.links.new(mix.outputs[0],output.inputs[0])
    additive=mat.copy()
    additive.name="Light · guard"
    nodes=additive.node_tree
    add=nodes.nodes.new("ShaderNodeAddShader")
    for i,kind in enumerate(("BSDF_TRANSPARENT","EMISSION")):
        source=next(n for n in nodes.nodes if n.type==kind)
        nodes.links.new(source.outputs[0],add.inputs[i])
    target=next(n for n in nodes.nodes if n.type=="OUTPUT_MATERIAL")
    nodes.links.new(add.outputs[0],target.inputs[0])
    collection = bpy.data.collections.new("Impacts")
    bpy.context.scene.collection.children.link(collection)
    palette = {}
    with (folder/"impact.bin").open("rb") as src:
        for frame,row in enumerate(frames):
            n, = struct.unpack(">I",src.read(4))
            points, colors = [], []
            for a,r,g,b,x,y,z in struct.iter_unpack(">4B3f",src.read(n*64)):
                points.append((x,y,z))
                if (r,g,b) not in palette:
                    palette[r,g,b] = tuple(Color((r/255,g/255,b/255)).from_srgb_to_scene_linear())
                colors.extend((*palette[r,g,b],a/255))
            for quad,rgb,opacity in ribbon(frame,samples,blue):
                color = Color(tuple((rgb>>k & 255)/255 for k in (16,8,0))).from_srgb_to_scene_linear()
                points.extend(quad)
                colors.extend((*color,opacity)*4)
            first_light=len(points)//4
            star=row.get("star",[])
            for j in range(0,len(star),6):
                points.append(star[j:j+3])
                colors.extend((*star[j+3:j+6],1.))
            n = len(points)//4
            if not n:
                continue
            mesh = bpy.data.meshes.new("Impact")
            mesh.from_pydata(points,[],[(i,i+1,i+2,i+3) for i in range(0,n*4,4)])
            mesh.materials.append(mat)
            if star:
                mesh.materials.append(additive)
                for j in range(first_light,n):
                    mesh.polygons[j].material_index=1
            pigment = mesh.color_attributes.new(name="Pigment",type="BYTE_COLOR",domain="CORNER")
            pigment.data.foreach_set("color",colors)
            obj = bpy.data.objects.new(f"Impact {frame}",mesh)
            collection.objects.link(obj)
            obj.visible_shadow = False
            for t,hide in ((frame-1,True),(frame,False),(frame+1,True)):
                for prop in ("hide_render","hide_viewport"):
                    setattr(obj,prop,hide)
                    obj.keyframe_insert(prop,frame=t)
        assert not src.read(1)
