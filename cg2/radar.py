"""CG shot B: a real 3D CRT radar screen with an animated sweep and blips.

    LD_LIBRARY_PATH=$PWD/work/xstubs python3 cg2/radar.py -- NF OUTDIR
"""
import bpy, math, os, sys, time
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
NF = int(argv[0]) if len(argv) > 0 else 90
OUT = argv[1] if len(argv) > 1 else os.path.join(ROOT, "work", "cg2_radar")
RESX, RESY, SAMPLES, FPS = 540, 960, 8, 30
R = math.radians


def radar_texture(path, size=1024):
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    cx = cy = size / 2
    r = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (size / 2)
    th = np.arctan2(yy - cy, xx - cx)
    img = np.zeros((size, size, 3), np.float32)
    base = np.array([0.02, 0.16, 0.10], np.float32)
    img += base * np.clip(1.15 - r * 0.55, 0, 1)[:, :, None]
    # range rings
    for rr in (0.25, 0.45, 0.65, 0.85):
        ring = np.exp(-((r - rr) ** 2) / (2 * 0.004 ** 2))
        img += ring[:, :, None] * np.array([0.25, 0.85, 0.55], np.float32) * 0.9
    # spokes
    for k in range(8):
        a = k * math.pi / 4
        d = np.abs(((th - a + math.pi) % (2 * math.pi)) - math.pi)
        spoke = np.exp(-(d ** 2) / (2 * 0.004 ** 2)) * (r < 0.9)
        img += spoke[:, :, None] * np.array([0.12, 0.45, 0.30], np.float32)
    # sweep wedge (bright trailing edge, at angle 0 = +x)
    d = np.abs(((th + 0.0 + math.pi) % (2 * math.pi)) - math.pi)
    wedge = np.exp(-(d ** 2) / (2 * 0.045 ** 2)) * (r < 0.92)
    img += wedge[:, :, None] * np.array([0.75, 1.0, 0.78], np.float32) * 0.95
    # noise speckle
    rng = np.random.default_rng(4)
    img += (rng.random((size, size, 1)) ** 8) * 0.25
    # vignette / screen edge
    img *= np.clip((1.02 - r) / 0.12, 0, 1)[:, :, None]
    Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8)).save(path)


def emis(name, col, strength=1.0, rough=0.5):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*col, 1)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Emission Color"].default_value = (*col, 1)
    b.inputs["Emission Strength"].default_value = strength
    return m


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = SAMPLES
    sc.cycles.use_denoising = True
    sc.render.resolution_x, sc.render.resolution_y = RESX, RESY
    sc.render.fps = FPS
    sc.render.image_settings.file_format = "PNG"
    sc.frame_start, sc.frame_end = 1, NF

    w = bpy.data.worlds.new("W")
    sc.world = w
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.006, 0.008, 0.010, 1)

    tex_path = os.path.join(ROOT, "work", "radar_tex.png")
    radar_texture(tex_path)

    # curved CRT face: a subdivided plane bent with a simple deform
    bpy.ops.mesh.primitive_plane_add(size=1.0, location=(0, 0, 0))
    scr = bpy.context.object
    m = scr.modifiers.new("sub", "SUBSURF")
    m.subdivision_type = "SIMPLE"
    m.levels = 3
    bend = scr.modifiers.new("bend", "SIMPLE_DEFORM")
    bend.deform_method = "BEND"
    bend.deform_axis = "X"
    bend.angle = R(14)
    scr.rotation_euler = (R(-90), 0, 0)
    scr.scale = (0.98, 0.60, 1)

    mat = bpy.data.materials.new("screen")
    mat.use_nodes = True
    nt = mat.node_tree
    b = nt.nodes["Principled BSDF"]
    b.inputs["Roughness"].default_value = 0.22
    b.inputs["Emission Strength"].default_value = 3.2
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(tex_path)
    tex.extension = "EXTEND"
    mapping = nt.nodes.new("ShaderNodeMapping")
    mapping.inputs["Location"].default_value = (0.5, 0.5, 0)
    coord = nt.nodes.new("ShaderNodeTexCoord")
    nt.links.new(coord.outputs["Object"], mapping.inputs["Vector"])
    nt.links.new(mapping.outputs["Vector"], tex.inputs["Vector"])
    nt.links.new(tex.outputs["Color"], b.inputs["Emission Color"])
    nt.links.new(tex.outputs["Color"], b.inputs["Base Color"])
    scr.data.materials.append(mat)

    # sweep rotation: rotate the mapping around Z, one turn over the shot
    for f in (1, NF):
        mapping.inputs["Rotation"].default_value = (0, 0, math.pi / 2 - 2 * math.pi * (f - 1) / (NF - 1) * 0.9)
        mapping.inputs["Rotation"].keyframe_insert("default_value", frame=f)

    # dark console slab behind the tube
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0, -0.06, 0))
    bz = bpy.context.object
    bz.rotation_euler = (R(-90), 0, 0)
    bz.scale = (1.16, 0.74, 0.05)
    bz.data.materials.append(emis("bezel", (0.016, 0.018, 0.020), 0.30, rough=0.7))

    # blips: small emissive spheres just in front of the glass, appearing in sequence
    blips = [(0.20, 0.14, 6), (-0.16, 0.20, 14), (0.03, -0.20, 22), (0.28, -0.06, 30), (-0.26, -0.02, 40)]
    for i, (x, z, f0) in enumerate(blips):
        bpy.ops.mesh.primitive_uv_sphere_add(radius=0.011, location=(x, 0.006, z))
        o = bpy.context.object
        o.data.materials.append(emis(f"blip{i}", (1.0, 0.22, 0.10), 22.0))
        o.scale = (0.01, 0.01, 0.01)
        o.keyframe_insert("scale", frame=max(1, f0 - 4))
        o.scale = (1, 1, 1)
        o.keyframe_insert("scale", frame=f0)
        o.scale = (0.75, 0.75, 0.75)
        o.keyframe_insert("scale", frame=f0 + 6)

    # red emergency light from camera-left, cold fill from the screen
    bpy.ops.object.light_add(type="AREA", location=(-1.4, 0.5, 1.2))
    red = bpy.context.object
    red.data.energy = 260
    red.data.size = 1.6
    red.data.color = (1.0, 0.18, 0.10)
    red.rotation_euler = (R(64), 0, R(-52))
    bpy.ops.object.light_add(type="AREA", location=(0.9, 0.8, -0.4))
    fill = bpy.context.object
    fill.data.energy = 60
    fill.data.size = 2.0
    fill.data.color = (0.55, 0.85, 0.70)

    cd = bpy.data.cameras.new("Cam")
    cd.lens = 42
    cam = bpy.data.objects.new("Cam", cd)
    bpy.context.collection.objects.link(cam)
    sc.camera = cam
    tgt = bpy.data.objects.new("tgt", None)
    bpy.context.collection.objects.link(tgt)
    tgt.location = (0, 0.02, 0)
    c = cam.constraints.new("TRACK_TO")
    c.target = tgt
    c.track_axis = "TRACK_NEGATIVE_Z"
    c.up_axis = "UP_Y"
    cd.dof.use_dof = True
    cd.dof.aperture_fstop = 2.6
    for f in range(NF):
        t = f / max(1, NF - 1)
        cam.location = (-0.42 + 0.28 * t, 1.95 - 0.35 * t, 0.18 - 0.08 * t)
        cam.keyframe_insert("location", frame=f + 1)
        cd.dof.focus_distance = 1.95 - 0.35 * t
        cd.dof.keyframe_insert("focus_distance", frame=f + 1)

    sc.use_nodes = True
    nt2 = sc.node_tree
    nt2.nodes.clear()
    rl = nt2.nodes.new("CompositorNodeRLayers")
    gl = nt2.nodes.new("CompositorNodeGlare")
    gl.glare_type = "FOG_GLOW"
    gl.quality = "MEDIUM"
    gl.mix = -0.45
    gl.threshold = 0.9
    comp = nt2.nodes.new("CompositorNodeComposite")
    nt2.links.new(rl.outputs[0], gl.inputs[0])
    nt2.links.new(gl.outputs[0], comp.inputs[0])

    os.makedirs(OUT, exist_ok=True)
    t0 = time.time()
    for f in range(1, NF + 1):
        sc.frame_set(f)
        sc.render.filepath = os.path.join(OUT, f"r_{f:04d}.png")
        bpy.ops.render.render(write_still=True)
        if f % 10 == 0:
            print(f"  radar {f}/{NF} {time.time()-t0:.0f}s", flush=True)
    print("radar done", NF, "frames in", round(time.time() - t0), "s")


main()
