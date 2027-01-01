"""Blender 4.3 background driver. Called by studio.py in a fresh factory session."""
import json
import sys
from pathlib import Path
from math import sin, cos, sqrt, radians, tan
import bpy
from mathutils import Vector as V, Quaternion as Q, Matrix

folder = Path(sys.argv[sys.argv.index("--")+1]).resolve()
lighting = sys.argv[sys.argv.index("--")+2]
assets = Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense"
take = json.loads((folder/"take.json").read_text())
frames = take["frames"]
strength = take["skill"]=="strength"
armored = take["armor"]
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.frame_start, scene.frame_end = 0, len(frames)-1
scene.render.fps = take["fps"]
scene.render.resolution_x, scene.render.resolution_y = 960, 540
scene.render.resolution_percentage = 100
scene.render.engine = "CYCLES"
scene.cycles.samples = 3
scene.cycles.max_bounces = 1
scene.cycles.use_denoising = False
scene.view_settings.view_transform = "Standard"
scene.world = bpy.data.worlds.new("Studio")
scene.world.color = {"studio":(.43,.49,.58),"day":(.49,.72,.96),"night":(.015,.025,.065)}[lighting]
scene.render.use_sequencer = False

def material(name, color):
    m = bpy.data.materials.new(name)
    m.diffuse_color = (*color,1)
    return m

ink = material("Carbon",(.026,.034,.055))
blue = material("Ceramic",(.06,.32,.42) if armored else (.09,.12,.16))
brass = material("Copper",(.92,.32,.065))
red = material("Target",(.34,.052,.035))
stone = material("Floor",(.21,.25,.3))
grid = material("Metre",(.13,.16,.20))
pale = material("Visor",(.93,.68,.29))
if lighting=="day":
    stone.diffuse_color = (.94,.96,1,1)
    grid.diffuse_color = (.8,.84,.87,1)

def add(name, parent=None, data=None, pos=(0,0,0)):
    ob = bpy.data.objects.new(name,data)
    scene.collection.objects.link(ob)
    ob.parent, ob.location = parent,pos
    ob.rotation_mode = "QUATERNION"
    return ob

def box(name,parent,pos,dims,mat):
    mesh = bpy.data.meshes.new(name)
    points = [(x*dims[0]/2,y*dims[1]/2,z*dims[2]/2)
              for z in (-1,1) for x,y in ((-1,-1),(1,-1),(1,1),(-1,1))]
    mesh.from_pydata(points,[],[(3,2,1,0),(4,5,6,7)]+[(j,(j+1)%4,(j+1)%4+4,j+4) for j in range(4)])
    mesh.materials.append(mat)
    return add(name,parent,mesh,pos)

def key(ob, frame, pos, rot, scale=None):
    rot = rot.normalized()
    if ob.rotation_quaternion.dot(rot)<0:
        rot.negate()
    ob.location, ob.rotation_quaternion = pos,rot
    for field in ("location","rotation_quaternion"):
        ob.keyframe_insert(field,frame=frame)
    if scale is not None:
        ob.scale = scale
        ob.keyframe_insert("scale",frame=frame)

def model(name, distance):
    root = add(name,None,None,(0,distance,1.5))
    # LivingEntityRenderer: x right on model, y down, -z forward.
    root.scale = (1/16,1/16,-1/16)
    root.rotation_quaternion = Q((1,0,0),radians(-90))
    return root

def trunk(parent,mat,armor):
    body = add("Torso",parent)
    head = add("Head",parent)
    pad = 1 if armor else 0
    box("Chest",body,(0,5,0),(8+pad,10,4+pad),mat)
    box("Belt",body,(0,11,0),(8.15,2,4.1),ink)
    box("Collar",body,(0,1,-.1),(8.3+pad,1,4.2+pad),brass)
    box("Mask",head,(0,-4,0),(8+pad,8+pad,8+pad),ink)
    box("Brow",head,(0,-6,0),(8.2+pad,4,8.2+pad),mat)
    box("Gaze",head,(0,-3.25,-4.05-pad/2),(6,.7,.2),pale)
    return body,head

actor = model("Actor",0)
body,head = trunk(actor,blue,armored)
target = model("Target",take["target"])
target.rotation_quaternion = Q((0,0,1),radians(180)) @ target.rotation_quaternion
trunk(target,red,False)
for side in (-1,1):
    box("Guard",target,(6.1*side,6,0),(4,12,4),red)
    box("Boot",target,(2*side,18,0),(4,12,4),ink)

# Read the same ordered quads and normalized atlas UVs as FpMesh.
model_id = "cleaver" if strength else "katana"
ring = take["skill"]=="metal_ring"
spear = take["skill"] in ("spear","storm_wing")
if ring or spear:
    model_id = "spear" if spear else "hammer"
else:
    mesh_data = json.loads((assets/"mesh"/(model_id+".json")).read_text())
    atlas = material(model_id+" atlas",(.72,.73,.79))
    atlas.use_nodes = True
    texture = atlas.node_tree.nodes.new("ShaderNodeTexImage")
    texture.image = bpy.data.images.load(str(assets/"textures/entity/weapon"/(model_id+".png")))
    texture.image.pack()
    texture.interpolation = "Closest"
    atlas.node_tree.links.new(texture.outputs["Color"],atlas.node_tree.nodes.get("Principled BSDF").inputs["Base Color"])
if strength:
    # Crimson heat curve on the packed in-game emission mask.
    glow = atlas.node_tree.nodes.new("ShaderNodeTexImage")
    glow.image = bpy.data.images.load(str(assets/"textures/entity/weapon/cleaver_glow.png"))
    glow.image.pack()
    glow.interpolation = "Closest"
    tint = atlas.node_tree.nodes.new("ShaderNodeMixRGB")
    tint.blend_type = "MULTIPLY"
    tint.inputs[0].default_value = 1
    tint.inputs[2].default_value = (1,.2,1/3,1)
    surface = atlas.node_tree.nodes.get("Principled BSDF")
    atlas.node_tree.links.new(glow.outputs["Color"],tint.inputs[1])
    atlas.node_tree.links.new(tint.outputs[0],surface.inputs["Emission Color"])
    power = surface.inputs["Emission Strength"]

fittings = json.loads((folder/"fittings.json").read_text())

def details(name,obj):
    rows = fittings[name]
    mesh = bpy.data.meshes.new("Metal")
    mesh.from_pydata([p[:3] for p in rows],[],[tuple(range(i,i+4)) for i in range(0,len(rows),4)])
    mat = material(name+" finish",(.6,.45,.24))
    mat.use_nodes = True
    attr = mat.node_tree.nodes.new("ShaderNodeVertexColor")
    attr.layer_name = "Metal"
    surface = mat.node_tree.nodes.get("Principled BSDF")
    mat.node_tree.links.new(attr.outputs["Color"],surface.inputs["Base Color"])
    surface.inputs["Metallic"].default_value = .32
    mesh.materials.append(mat)
    colors = mesh.color_attributes.new(name="Metal",type="BYTE_COLOR",domain="CORNER")
    for i,row in enumerate(rows):
        color = int(row[3])
        colors.data[i].color_srgb = (*[(color>>k & 255)/255 for k in (16,8,0)],1)
    add(name+" fittings",obj,mesh)

def weapon(name):
    if ring or spear:
        obj = add(name,actor)
        details(name,obj)
        return obj
    a = mesh_data["parts"][name]
    assert len(a)%32 == 0
    if name=="cleaver":
        for i in range(1,len(a),8):
            if a[i]<0:
                a[i]*=.54
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata([a[i:i+3] for i in range(0,len(a),8)],[],
                     [tuple(range(i,i+4)) for i in range(0,len(a)//8,4)])
    uv = mesh.uv_layers.new()
    for loop in mesh.loops:
        i = loop.vertex_index*8
        uv.data[loop.index].uv = (a[i+3],1-a[i+4])
    mesh.materials.append(atlas)
    obj = add(name,actor,mesh)
    obj.scale = V((1.13,1,1.24) if strength else (1.28,1,1.44))*take["scale"]
    details(name,obj)
    return obj

parts = {"body":body,"head":head,model_id:weapon(model_id)}
if strength:
    drum = weapon("drum")
    drum.parent = parts["cleaver"]
    drum.scale = (1,1,1)
    drum.location = frames[0]["drum"]
elif not ring and not spear:
    parts["saya"] = weapon("saya")
limbs = {}
for label in ("right","left"):
    limbs[label] = [box(label+"."+name,actor,(0,0,0),(w,1,w),mat)
                    for name,w,mat in [("upper",4.4 if armored else 4,blue),("fore",4,ink),
                                       ("thigh",3.95,blue),("shin",3.95,ink)]]

def segment(obj, frame, a, b, side):
    d = b-a
    y = d.normalized()
    z = side.cross(y).normalized()
    x = y.cross(z)
    key(obj,frame,(a+b)/2,Matrix((x,y,z)).transposed().to_quaternion(),(1,d.length,1))

def limb(frame,label,sign,data):
    upper,fore,thigh,shin = limbs[label]
    s,e,t,u,v = [V(data[label][i:i+3]) for i in range(0,15,3)]
    segment(upper,frame,s-(e-s).normalized()*2,e,u)
    segment(fore,frame,e,t,v)
    hip,stride,roll,plant = data["legs"]
    heel = data.get("heel",0) if sign<0 else 0
    h = V((1.9*sign,hip,0))
    if not armored and plant>.96:
        # Match BlockyArm.leg on flat ground.
        foot = V((sign*(1.9+10*roll),22-heel,10*sin(stride)*(-.68 if sign>0 else 1)))
        d = foot-h
        pole = V((.18*sign,0,-1))
        knee = (h+foot)/2+(pole-pole.project(d)).normalized()*sqrt(max(0,25-d.length_squared/4))
        end = foot+V((0,2,0))
    else:
        h.y -= heel
        direction = Q((0,0,1),-sign*roll) @ Q((0,1,0),0 if strength else (-.035 if sign>0 else .075)*plant) @ Q((1,0,0),-sign*stride)
        if "scissor" in data:
            tuck=data["lift"]*.85
            bend=-.97*tuck+1.65*data["scissor"] if sign>0 else .53*tuck-1.73*data["scissor"]
            direction @= Q((1,0,0),bend)
        end = h+direction @ V((0,12,0))
        knee = (h+end)/2
    segment(thigh,frame,h,knee,V((1,0,0)))
    segment(shin,frame,knee,end,V((1,0,0)))

def camera(name):
    lens = bpy.data.cameras.new(name)
    lens.sensor_fit = "VERTICAL"
    lens.lens = lens.sensor_height/(2*tan(radians(35)))
    return add(name,None,lens)

shot = camera("Action")
scene.camera = shot
for name,pos in (("Side",(6,take["target"],1.3)),("Reverse",(-6,take["target"],1.3)),("Overhead",(.01,take["target"],8))):
    ob = camera(name)
    ob.location = pos
    ob.rotation_quaternion = (V((0,take["target"],1))-V(pos)).to_track_quat("-Z","Y")

for i,data in enumerate(frames):
    if "foe" in data:
        fx,fy,angle = data["foe"]
        key(target,i,(fx,fy,1.5),Q((0,0,1),radians(angle)) @ Q((1,0,0),radians(-90)))
    if strength:
        power.default_value = max(.22,data["heat"])
        power.keyframe_insert("default_value",frame=i)
    dx,distance,yaw = data["root"]
    key(actor,i,(dx,distance,1.5+data.get("lift",0)),Q((0,0,1),radians(yaw)) @ Q((1,0,0),radians(-90)))
    for name,obj in parts.items():
        p = data[name]
        key(obj,i,p[:3],Q(p[3:]))
    limb(i,"right",-1,data)
    limb(i,"left",1,data)
    x,y,z,a,b,r = data["camera"]
    a,b = radians(a),radians(b)
    forward = V((-sin(a)*cos(b),cos(a)*cos(b),-sin(b)))
    key(shot,i,V((x,y,z))-r*forward,forward.to_track_quat("-Z","Y"))

for action in bpy.data.actions:
    for curve in action.fcurves:
        for point in curve.keyframe_points:
            point.interpolation = "LINEAR"

box("Floor",None,(0,3,-.06),(40,40,.1),stone)
for j in range(-10,14):
    box("Grid",None,(j,3,-.01),(.013,35,.003),grid)
    box("Grid",None,(0,j,-.01),(35,.013,.003),grid)
sun = bpy.data.lights.new("Sun","SUN")
sun.energy = {"studio":2.3,"day":2.7,"night":.44}[lighting]
if lighting=="night":
    sun.color = (.58,.68,1)
sun.angle = .14
add("Sun",None,sun).rotation_quaternion = V((-.5,.5,-1)).to_track_quat("-Z","Y")
for j,f in enumerate(take["hits"]):
    scene.timeline_markers.new("Cut %02d"%(j+1),frame=f)
for j,f in enumerate(take["hits"]):
    if spear: continue
    if ring or strength or j in (0,5):
        launch = (15 if j in (1,2) else 18) if strength else 21 if ring else 3
        scene.timeline_markers.new(f"Dash {j+1}",frame=(take["score"].index(63) if "score" in take else 63) if take["skill"]=="space_rift" else f-launch)

sys.path.insert(0,str(Path(__file__).resolve().parent))
from blade_metrics import measure
from impact import bake
trail = None if strength or ring or spear else json.loads((assets/"fpanim/katana.json").read_text())["trail"]
boxes = [ob for ob in scene.objects if ob.type=="MESH" and ob.parent in (body,head)]
boxes += [ob for pair in limbs.values() for ob in pair[:2]]
cams = [bpy.data.objects[n] for n in ("Action","Side","Reverse","Overhead")]
# The cleaver starts with three 24-quad bands before its bevel.
bevel = fittings[model_id][288:] if strength else fittings[model_id][:192]
if ring:
    bevel = [p for p in fittings[model_id] if p[1]>25 and abs(p[0])>7][:256]
if spear:
    bevel = fittings[model_id][-128:]
samples = measure(scene,folder,parts[model_id],bevel,boxes,cams,trail)
bake(folder,frames,samples,take["skill"]=="space_rift")
from shade import install
install(scene,frames)

if (folder/"mix.wav").exists():
    strip = scene.sequence_editor_create().sequences.new_sound(take["skill"],str(folder/"mix.wav"),1,0)
    strip.sound.pack()
scene.frame_set(0)
bpy.ops.wm.save_as_mainfile(filepath=str(folder/(take["skill"]+".blend")),compress=True)
