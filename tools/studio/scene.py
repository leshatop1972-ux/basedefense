"""Blender 4.3 background driver. Called by studio.py in a fresh factory session."""
import json
import sys
from pathlib import Path
from math import sin, cos, sqrt, radians, tan
import bpy
from mathutils import Vector as V, Quaternion as Q, Matrix

folder = Path(sys.argv[sys.argv.index("--")+1]).resolve()
assets = Path(__file__).resolve().parents[2]/"src/main/resources/assets/basedefense"
take = json.loads((folder/"take.json").read_text())
frames = take["frames"]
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
scene.world.color = (.43,.49,.58)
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
mesh_data = json.loads((assets/"mesh/katana.json").read_text())
atlas = material("Katana atlas",(.72,.73,.79))
atlas.use_nodes = True
texture = atlas.node_tree.nodes.new("ShaderNodeTexImage")
texture.image = bpy.data.images.load(str(assets/"textures/entity/weapon/katana.png"))
texture.image.pack()
texture.interpolation = "Closest"
atlas.node_tree.links.new(texture.outputs["Color"],atlas.node_tree.nodes.get("Principled BSDF").inputs["Base Color"])

def weapon(name):
    a = mesh_data["parts"][name]
    assert len(a)%32 == 0
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata([a[i:i+3] for i in range(0,len(a),8)],[],
                     [tuple(range(i,i+4)) for i in range(0,len(a)//8,4)])
    uv = mesh.uv_layers.new()
    for loop in mesh.loops:
        i = loop.vertex_index*8
        uv.data[loop.index].uv = (a[i+3],1-a[i+4])
    mesh.materials.append(atlas)
    obj = add(name,actor,mesh)
    obj.scale = V((1.28,1,1.44))*take["scale"]
    return obj

parts = {"body":body,"head":head,"katana":weapon("katana"),"saya":weapon("saya")}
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
    h = V((1.9*sign,hip,0))
    if not armored and plant>.96:
        # Match BlockyArm.leg on flat ground.
        foot = V((sign*(1.9+10*roll),22,10*sin(stride)*(-.68 if sign>0 else 1)))
        d = foot-h
        pole = V((.18*sign,0,-1))
        knee = (h+foot)/2+(pole-pole.project(d)).normalized()*sqrt(max(0,25-d.length_squared/4))
        end = foot+V((0,2,0))
    else:
        direction = Q((0,0,1),-sign*roll) @ Q((0,1,0),(-.035 if sign>0 else .075)*plant) @ Q((1,0,0),-sign*stride)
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
    distance,yaw = data["root"]
    key(actor,i,(0,distance,1.5),Q((0,0,1),radians(yaw)) @ Q((1,0,0),radians(-90)))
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
sun.energy = 2.3
sun.angle = .14
add("Sun",None,sun).rotation_quaternion = V((-.5,.5,-1)).to_track_quat("-Z","Y")
for j,f in enumerate(take["hits"]):
    scene.timeline_markers.new("Cut %02d"%(j+1),frame=f)
for f in (take["hits"][0],take["hits"][5]):
    scene.timeline_markers.new("Dash",frame=f-3)

sys.path.insert(0,str(Path(__file__).resolve().parent))
from impact import bake
bake(folder,len(frames))

if (folder/"mix.wav").exists():
    strip = scene.sequence_editor_create().sequences.new_sound("Severance",str(folder/"mix.wav"),1,0)
    strip.sound.pack()
scene.frame_set(0)
bpy.ops.wm.save_as_mainfile(filepath=str(folder/"severance.blend"),compress=True)
