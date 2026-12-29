"""Bake Java quads without per-frame Python callbacks in the saved blend."""
import struct
import bpy
from mathutils import Color

def bake(folder, count):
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
    collection = bpy.data.collections.new("Impacts")
    bpy.context.scene.collection.children.link(collection)
    palette = {}
    with (folder/"impact.bin").open("rb") as src:
        for frame in range(count):
            n, = struct.unpack(">I",src.read(4))
            if not n:
                continue
            points, colors = [], []
            for a,r,g,b,*v in struct.iter_unpack(">4B12f",src.read(n*52)):
                points.extend((v[:3],v[3:6],v[6:9],v[9:]))
                if (r,g,b) not in palette:
                    palette[r,g,b] = tuple(Color((r/255,g/255,b/255)).from_srgb_to_scene_linear())
                colors.extend((*palette[r,g,b],a/255)*4)
            mesh = bpy.data.meshes.new("Impact")
            mesh.from_pydata(points,[],[(i,i+1,i+2,i+3) for i in range(0,n*4,4)])
            mesh.materials.append(mat)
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
