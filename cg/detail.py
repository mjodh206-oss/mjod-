"""Character study stills: three camera setups on the same rigged, cloth-simulated
character, lit so the form is readable (not a silhouette).

    LD_LIBRARY_PATH=$PWD/work/xstubs python3 cg/detail.py
"""
import bpy, os, sys, math, mathutils

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "work", "cg_detail")
sys.path.insert(0, os.path.join(ROOT, "cg"))
R = math.radians


def brighten():
    """a second, frontal soft key so the mannequin's form is legible"""
    bpy.ops.object.light_add(type="AREA", location=(1.6, -3.2, 2.2))
    k = bpy.context.object
    k.data.energy = 240
    k.data.size = 2.4
    k.data.color = (0.86, 0.88, 1.0)
    k.rotation_euler = (R(64), 0, R(28))
    bpy.ops.object.light_add(type="AREA", location=(-2.2, -2.6, 1.2))
    f = bpy.context.object
    f.data.energy = 95
    f.data.size = 3.0
    f.data.color = (1.0, 0.80, 0.60)
    f.rotation_euler = (R(80), 0, R(-56))


def shot(name, loc, target, lens, fstop, frame):
    sc = bpy.context.scene
    cam = sc.camera
    cam.data.lens = lens
    cam.data.dof.aperture_fstop = fstop
    cam.location = loc
    tgt = bpy.data.objects.new("tgt", None)
    bpy.context.collection.objects.link(tgt)
    tgt.location = target
    c = cam.constraints.new("TRACK_TO")
    c.target = tgt
    c.track_axis = "TRACK_NEGATIVE_Z"
    c.up_axis = "UP_Y"
    bpy.context.view_layer.update()
    cam.data.dof.focus_distance = (mathutils.Vector(target) - mathutils.Vector(loc)).length
    sc.frame_set(frame)
    sc.render.filepath = os.path.join(OUT, name + ".png")
    bpy.ops.render.render(write_still=True)
    print("saved", name, flush=True)
    cam.constraints.remove(c)
    bpy.data.objects.remove(tgt)


def main():
    import shot as S
    bpy.ops.wm.open_mainfile(filepath=os.path.join(ROOT, "work", "char_base.blend"))
    rig = bpy.data.objects["Rig"]
    body = bpy.data.objects["Body"]
    coat = S.build_coat(rig, body)
    S.assign_materials()
    sc, cam = S.setup_scene()
    brighten()
    os.makedirs(OUT, exist_ok=True)

    NF = 60
    for f in range(NF):
        S.key_pose(rig, f, NF)
    sc.frame_set(1)
    with bpy.context.temp_override(scene=sc, point_cache=coat.modifiers["Cloth"].point_cache):
        try:
            bpy.ops.ptcache.bake_all(bake=True)
        except Exception as e:
            print("bake fallback:", e)

    # 1. three-quarter front, full figure, mid stride
    R_ = 0.62  # torso centre line
    shot("A_three_quarter", (1.55, -3.05, 1.28), (0.0, 0.0, 1.02), 55, 4.0, 14)
    # 2. upper body: head turn + jaw
    shot("B_upper_body", (0.52, -1.35, 1.62), (0.0, 0.0, 1.50), 85, 2.2, 40)
    # 3. hand close-up, fingers mid-curl
    pb = rig.pose.bones["hand.R"]
    hp = rig.matrix_world @ pb.head
    print("hand at", tuple(round(v, 3) for v in hp), flush=True)
    shot("C_hand", (hp.x + 0.20, hp.y - 0.24, hp.z + 0.03), (hp.x, hp.y, hp.z), 78, 2.8, 48)
    print("done")


main()
