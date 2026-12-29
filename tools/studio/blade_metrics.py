"""Sample the bevel against body boxes from each camera. No FX, alpha or self-occlusion."""
import csv
from mathutils import Vector as V

def blocks(eye, point, half):
    # Ray segment in the box's local coordinates, excluding the blade point itself.
    near,far = 0.,.9999
    for a,b,r in zip(eye,point,half):
        if abs(b-a)<1e-6:
            if abs(a)>r:
                return False
            continue
        u,v = (-r-a)/(b-a),(r-a)/(b-a)
        near,far = max(near,min(u,v)),min(far,max(u,v))
        if near>far:
            return False
    return True

def measure(scene,folder,blade,points,boxes,cameras,trail):
    # Contiguous groups of four are bevel quads in pairs, front and back.
    edge = [V(points[i][:3]) for i in range(0,len(points),8)]
    edge.append(V(points[-7][:3]))
    radii = [(o,V(o.bound_box[6])) for o in boxes]
    samples = []
    with (folder/"visibility.csv").open("w",newline="") as output:
        writer = csv.writer(output)
        writer.writerow(["frame","time_s","edge_min_height","tip_speed"]+[c.name for c in cameras])
        previous = None
        for f in range(scene.frame_end+1):
            scene.frame_set(f)
            world = [blade.matrix_world @ p for p in edge]
            speed = (world[-1]-previous).length*scene.render.fps if previous else 0.
            previous = world[-1]
            if trail:
                samples.append(tuple(blade.matrix_world @ V((*trail[k],0)) for k in ("base","tip")))
            shapes = [(o.matrix_world.inverted_safe(),radius) for o,radius in radii]
            values = []
            for camera in cameras:
                origin = camera.matrix_world.translation
                bounds = [(inv,inv @ origin,r) for inv,r in shapes]
                view = camera.matrix_world.inverted_safe()
                slope = camera.data.sensor_height/(2*camera.data.lens)
                visible = 0
                for p in world:
                    x,y,z = view @ p
                    if z>-.1 or abs(y)>-z*slope or abs(x)>-z*slope*16/9:
                        continue
                    if not any(blocks(a,inv @ p,r) for inv,a,r in bounds):
                        visible += 1
                values.append(round(visible/len(edge),3))
            writer.writerow([f,round(f/scene.render.fps,4),round(min(p.z for p in world),4),
                             round(speed,3),*values])
    scene.frame_set(0)
    return samples
