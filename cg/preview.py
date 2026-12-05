import bpy, math, os, sys
from mathutils import Vector
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
bpy.ops.wm.open_mainfile(filepath=os.path.join(ROOT,"work","char_base.blend"))
sc=bpy.context.scene
# world
w=bpy.data.worlds.new("W"); sc.world=w; w.use_nodes=True
w.node_tree.nodes["Background"].inputs[0].default_value=(0.02,0.03,0.035,1)
w.node_tree.nodes["Background"].inputs[1].default_value=1.0
# rim light behind
bpy.ops.object.light_add(type='AREA', location=(-1.6, 2.2, 2.4)); L=bpy.context.object
L.data.energy=900; L.data.size=1.6; L.data.color=(0.75,0.85,1.0)
L.rotation_euler=(math.radians(50),0,math.radians(210))
# warm kicker
bpy.ops.object.light_add(type='AREA', location=(2.4,-1.2,1.6)); L2=bpy.context.object
L2.data.energy=120; L2.data.size=2.0; L2.data.color=(1.0,0.75,0.45)
# camera
cam_data=bpy.data.cameras.new("C"); cam=bpy.data.objects.new("C",cam_data)
bpy.context.collection.objects.link(cam); sc.camera=cam
cam.location=(1.2,-4.2,1.35)
cam.rotation_euler=(math.radians(84),0,math.radians(16))
cam_data.lens=50
sc.render.engine='CYCLES'; sc.cycles.device='CPU'
sc.cycles.samples=24; sc.cycles.use_denoising=True
sc.render.film_transparent=True
sc.render.resolution_x=540; sc.render.resolution_y=960
sc.render.filepath=os.path.join(ROOT,"work","char_preview.png")
bpy.ops.render.render(write_still=True)
print("rendered")
