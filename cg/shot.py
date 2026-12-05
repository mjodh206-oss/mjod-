"""Animate the character (walk + head turn + finger curl), simulate the coat,
render an alpha-sequence for compositing into the film.

    LD_LIBRARY_PATH=work/xstubs python3 cg/shot.py [frames] [width] [height] [samples]
"""
import bpy, math, os, sys, time
from mathutils import Vector, Euler

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ARGS = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
NF = int(ARGS[0]) if len(ARGS) > 0 else 60
RESX = int(ARGS[1]) if len(ARGS) > 1 else 1080
RESY = int(ARGS[2]) if len(ARGS) > 2 else 1920
SAMPLES = int(ARGS[3]) if len(ARGS) > 3 else 24
OUT = os.path.join(ROOT, "work", "cg_frames")
FPS = 30

R = math.radians


def skin_weights(ob, rig, power=3.0, only_above=None, zero_below=None):
    groups = {}
    for b in rig.data.bones:
        if b.use_deform:
            groups[b.name] = ob.vertex_groups.new(name=b.name)
    segs = [(b.name, b.head_local.copy(), b.tail_local.copy()) for b in rig.data.bones if b.use_deform]
    for v in ob.data.vertices:
        p = v.co.copy()
        if zero_below is not None and p.z < zero_below:
            continue
        scored = []
        for name, h, t in segs:
            ab = t - h
            L2 = ab.length_squared or 1e-9
            u = max(0.0, min(1.0, (p - h).dot(ab) / L2))
            scored.append(((p - (h + ab * u)).length, name))
        scored.sort()
        top = scored[:3]
        ws = [(n, 1.0 / ((d + 1e-3) ** power)) for d, n in top]
        tot = sum(w for _, w in ws)
        for n, w in ws:
            groups[n].add([v.index], w / tot, "REPLACE")
    mod = ob.modifiers.new("Armature", "ARMATURE")
    mod.object = rig
    ob.parent = rig


def build_coat(rig, body):
    # coat shell, skinned at the top, free at the hem for the cloth solver
    prof = [
        (Vector((0, 0, 1.487)), 0.196, 0.116),   # shoulder line, open neck
        (Vector((0, 0, 1.44)), 0.205, 0.124),
        (Vector((0, 0, 1.34)), 0.203, 0.126),
        (Vector((0, 0, 1.22)), 0.191, 0.122),
        (Vector((0, 0, 1.08)), 0.190, 0.124),
        (Vector((0, 0, 0.96)), 0.201, 0.136),
        (Vector((0, 0, 0.86)), 0.222, 0.156),
        (Vector((0, 0, 0.76)), 0.244, 0.176),
    ]
    verts, faces = [], []
    seg = 30
    for c, rx, ry in prof:
        for i in range(seg):
            a = 2 * math.pi * i / seg
            verts.append(Vector((c.x + math.cos(a) * rx, c.y + math.sin(a) * ry, c.z)))
    for r in range(len(prof) - 1):
        b0, b1 = r * seg, (r + 1) * seg
        for i in range(seg):
            j = (i + 1) % seg
            faces.append((b0 + i, b0 + j, b1 + j, b1 + i))
    me = bpy.data.meshes.new("Coat")
    me.from_pydata([tuple(v) for v in verts], [], faces)
    me.validate(); me.update()
    coat = bpy.data.objects.new("Coat", me)
    bpy.context.collection.objects.link(coat)
    bpy.context.view_layer.objects.active = coat
    bpy.ops.object.shade_smooth()

    skin_weights(coat, rig, power=3.0, zero_below=1.16)
    pin = coat.vertex_groups.new(name="pin")
    for v in coat.data.vertices:
        if v.co.z > 1.17:
            pin.add([v.index], 1.0, "REPLACE")

    sol = coat.modifiers.new("Solidify", "SOLIDIFY")
    sol.thickness = 0.012
    sol.offset = 0
    cl = coat.modifiers.new("Cloth", "CLOTH")
    s = cl.settings
    s.quality = 7
    s.mass = 0.28
    s.air_damping = 1.2
    s.tension_stiffness = 18
    s.compression_stiffness = 18
    s.shear_stiffness = 8
    s.bending_stiffness = 1.2
    s.vertex_group_mass = "pin"
    s.pin_stiffness = 1.0
    cl.collision_settings.use_collision = True
    cl.collision_settings.distance_min = 0.012
    cl.collision_settings.collision_quality = 3
    cl.point_cache.frame_start = 1
    cl.point_cache.frame_end = NF + 5
    sub = coat.modifiers.new("Subsurf", "SUBSURF")
    sub.levels = 1
    sub.render_levels = 1

    col = body.modifiers.new("Collision", "COLLISION")
    col.settings.thickness_outer = 0.012
    col.settings.cloth_friction = 4
    return coat


def key_pose(rig, f, nf):
    """walk cycle + head turn + hand gesture, keyed every frame"""
    p = (f / nf) * math.tau * 2.0          # two full steps across the shot
    pb = rig.pose.bones
    for b in pb:
        b.rotation_mode = "XYZ"
        b.rotation_euler = (0, 0, 0)
        b.location = (0, 0, 0)

    def rot(name, x=0.0, y=0.0, z=0.0):
        if name in pb:
            pb[name].rotation_euler = (R(x), R(y), R(z))

    swing = 26.0
    for side, sfx, ph in ((1, "L", 0.0), (-1, "R", math.pi)):
        th = math.sin(p + ph) * swing
        rot(f"thigh.{sfx}", x=th)
        knee = max(0.0, -math.sin(p + ph + 0.7)) * 46.0 + 6.0
        rot(f"shin.{sfx}", x=-knee)
        rot(f"foot.{sfx}", x=-th * 0.35 + knee * 0.35)
    # hips bob and sway
    bob = abs(math.sin(p)) * 0.022
    pb["hips"].location = (0, 0, -bob * 0.5)
    rot("hips", z=math.sin(p) * 2.5, y=math.cos(p) * 1.5)
    rot("spine", x=4.0, z=-math.sin(p) * 3.0)
    rot("chest", x=2.0, z=math.sin(p) * 2.0)

    # arms counter-swing; the right hand lifts into a gesture at the end
    for side, sfx, ph in ((1, "L", math.pi), (-1, "R", 0.0)):
        sw = math.sin(p + ph) * 17.0
        rot(f"upperarm.{sfx}", x=-sw, z=(8.0 if sfx == "L" else -8.0))
        rot(f"forearm.{sfx}", x=-18.0 - max(0.0, sw) * 0.4)
        rot(f"hand.{sfx}", x=-6.0)

    g = smoothstep(0.55, 0.95, f / nf)     # gesture late in the shot
    if g > 0:
        rot("upperarm.R", x=lerp(-17.0, -46.0, g), z=lerp(-8.0, -16.0, g))
        rot("forearm.R", x=lerp(-24.0, -72.0, g), y=lerp(0.0, -18.0, g))
        rot("hand.R", x=lerp(-6.0, 12.0, g))
        for i, fn in enumerate(("index", "middle", "ring", "pinky")):
            for k in range(3):
                curl = (26.0 + 12.0 * i) * g * (1.0 + 0.15 * k)
                rot(f"f_{fn}{k}.R", z=-curl if fn != "thumb" else 0, x=-curl * 0.7)

    # head: turns toward camera as he enters the lane
    turn = smoothstep(0.25, 0.55, f / nf) * 22.0 - smoothstep(0.8, 1.0, f / nf) * 10.0
    rot("head", z=turn, x=-3.0 + math.sin(p) * 1.5)
    rot("neck", z=turn * 0.4)
    rot("jaw", x=2.0)

    for b in pb:
        b.keyframe_insert("rotation_euler", frame=f + 1)
        b.keyframe_insert("location", frame=f + 1)


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a + 1e-9)))
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t


def make_material(name, colour, rough=0.75, sheen=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    bsdf = m.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*colour, 1.0)
    bsdf.inputs["Roughness"].default_value = rough
    if "Specular IOR Level" in bsdf.inputs:
        bsdf.inputs["Specular IOR Level"].default_value = 0.0
    if sheen and "Sheen Weight" in bsdf.inputs:
        bsdf.inputs["Sheen Weight"].default_value = sheen
        bsdf.inputs["Sheen Roughness"].default_value = 0.6
    return m


def assign_materials():
    body_mat = make_material("SkinDark", (0.085, 0.070, 0.058), 0.62)
    coat_mat = make_material("WoolCoat", (0.042, 0.038, 0.034), 0.82, sheen=0.35)
    hat_mat = make_material("Hat", (0.030, 0.027, 0.024), 0.85, sheen=0.25)
    boot_mat = make_material("Boot", (0.030, 0.026, 0.022), 0.86)
    for ob in bpy.data.objects:
        if ob.type != "MESH":
            continue
        n = ob.name.lower()
        mat = body_mat
        if "coat" in n:
            mat = coat_mat
        elif "hat" in n:
            mat = hat_mat
        elif "boot" in n or "foot" in n:
            mat = boot_mat
        ob.data.materials.clear()
        ob.data.materials.append(mat)


def setup_scene():
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = SAMPLES
    sc.cycles.use_denoising = True
    sc.cycles.max_bounces = 4
    sc.cycles.transparent_max_bounces = 4
    sc.render.film_transparent = True
    sc.render.resolution_x = RESX
    sc.render.resolution_y = RESY
    sc.render.fps = FPS
    sc.render.image_settings.file_format = "PNG"
    sc.render.image_settings.color_mode = "RGBA"
    sc.render.image_settings.compression = 15
    sc.frame_start = 1
    sc.frame_end = NF

    w = bpy.data.worlds.new("W")
    sc.world = w
    w.use_nodes = True
    bg = w.node_tree.nodes["Background"]
    bg.inputs[0].default_value = (0.012, 0.018, 0.022, 1)
    bg.inputs[1].default_value = 1.0

    # hard cold backlight (the settlement sky behind him)
    bpy.ops.object.light_add(type="AREA", location=(-1.1, 2.6, 2.3))
    key = bpy.context.object
    key.data.energy = 2300
    key.data.size = 1.4
    key.data.color = (0.68, 0.80, 1.0)
    key.rotation_euler = (R(58), 0, R(200))

    # faint warm bounce from the ground
    bpy.ops.object.light_add(type="AREA", location=(1.8, -1.6, 0.5))
    fill = bpy.context.object
    fill.data.energy = 45
    fill.data.size = 3.0
    fill.data.color = (1.0, 0.72, 0.45)
    fill.rotation_euler = (R(115), 0, R(-40))

    cam_data = bpy.data.cameras.new("Cam")
    cam = bpy.data.objects.new("Cam", cam_data)
    bpy.context.collection.objects.link(cam)
    sc.camera = cam
    cam_data.lens = 45
    cam_data.dof.use_dof = True
    cam_data.dof.focus_distance = 4.6
    cam_data.dof.aperture_fstop = 2.4
    cam.location = (0.55, -5.4, 1.30)
    cam.rotation_euler = (R(86.5), 0, R(6.0))
    return sc, cam


def main():
    bpy.ops.wm.open_mainfile(filepath=os.path.join(ROOT, "work", "char_base.blend"))
    rig = bpy.data.objects["Rig"]
    body = bpy.data.objects["Body"]
    coat = build_coat(rig, body)
    assign_materials()
    sc, cam = setup_scene()
    os.makedirs(OUT, exist_ok=True)

    # camera: slow dolly-in with a touch of handheld drift
    for f in range(NF):
        t = f / NF
        cam.location = (0.55 - 0.22 * t, -5.4 + 0.55 * t, 1.30 + 0.02 * math.sin(t * 3.1))
        cam.rotation_euler = (R(86.5), 0, R(6.0 - 1.6 * t))
        cam.keyframe_insert("location", frame=f + 1)
        cam.keyframe_insert("rotation_euler", frame=f + 1)
        key_pose(rig, f, NF)

    print("baking cloth …", flush=True)
    sc.frame_set(1)
    with bpy.context.temp_override(scene=sc, point_cache=coat.modifiers["Cloth"].point_cache):
        try:
            bpy.ops.ptcache.bake_all(bake=True)
        except Exception as e:
            print("bake fallback:", e)
    print("rendering", NF, "frames …", flush=True)
    t0 = time.time()
    for f in range(1, NF + 1):
        sc.frame_set(f)
        sc.render.filepath = os.path.join(OUT, f"cg_{f:04d}.png")
        bpy.ops.render.render(write_still=True)
        if f % 5 == 0:
            print(f"  frame {f}/{NF}  {time.time()-t0:.0f}s", flush=True)
    print("done", NF, "frames in", round(time.time() - t0), "s")


if __name__ == "__main__":
    main()
