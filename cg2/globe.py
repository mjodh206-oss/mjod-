"""CG shot A: wireframe globe with Washington/Moscow markers and a great-circle arc.
True 3D: geometry, emissive materials, camera orbit + push, Cycles with glare.

    LD_LIBRARY_PATH=$PWD/work/xstubs python3 cg2/globe.py -- NF OUTDIR
"""
import bpy, math, os, sys, time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
NF = int(argv[0]) if len(argv) > 0 else 96
OUT = argv[1] if len(argv) > 1 else os.path.join(ROOT, "work", "cg2_globe")
RESX, RESY, SAMPLES, FPS = 540, 960, 8, 30
R = math.radians


def clear():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def emis(name, col, strength=2.0, rough=0.4):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*col, 1)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Emission Color"].default_value = (*col, 1)
    b.inputs["Emission Strength"].default_value = strength
    return m


def ll(lat, lon, r=1.0):
    """position on the globe: latitude in degrees, azimuth in degrees (0 = facing camera)"""
    la, lo = R(lat), R(lon)
    return (r * math.cos(la) * math.sin(lo), r * math.cos(la) * math.cos(lo), r * math.sin(la))


def main():
    clear()
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = SAMPLES
    sc.cycles.use_denoising = True
    sc.cycles.max_bounces = 3
    sc.render.resolution_x, sc.render.resolution_y = RESX, RESY
    sc.render.fps = FPS
    sc.render.image_settings.file_format = "PNG"
    sc.render.film_transparent = False
    sc.frame_start, sc.frame_end = 1, NF

    w = bpy.data.worlds.new("W")
    sc.world = w
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.004, 0.007, 0.012, 1)

    # --- globe
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, radius=1.0)
    globe = bpy.context.object
    wf = globe.modifiers.new("wf", "WIREFRAME")
    wf.thickness = 0.0022
    wf.use_replace = True
    globe.data.materials.append(emis("grid", (0.11, 0.46, 0.62), 1.5))

    # faint shell so the globe reads as a solid dark mass
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, radius=0.995)
    shell = bpy.context.object
    shell.data.materials.append(emis("shell", (0.006, 0.014, 0.020), 0.35, rough=0.9))

    # --- markers
    for name, (lat, lon), col in [("washington", (26.0, -34.0), (1.0, 0.42, 0.22)),
                                  ("moscow", (52.0, 26.0), (1.0, 0.42, 0.22))]:
        bpy.ops.mesh.primitive_uv_sphere_add(radius=0.024, location=ll(lat, lon, 1.012))
        o = bpy.context.object
        o.name = name
        o.data.materials.append(emis(name, col, 9.0))

    # --- great circle arc (drawn on over the shot)
    a = ll(26.0, -34.0)
    b = ll(52.0, 26.0)
    pts = []
    for i in range(64):
        t = i / 63
        dot = max(-1.0, min(1.0, a[0] * b[0] + a[1] * b[1] + a[2] * b[2]))
        om = math.acos(dot)
        if om < 1e-5:
            v = a
        else:
            s0 = math.sin((1 - t) * om) / math.sin(om)
            s1 = math.sin(t * om) / math.sin(om)
            v = tuple(s0 * a[k] + s1 * b[k] for k in range(3))
        L = math.sqrt(sum(c * c for c in v))
        pts.append(tuple(c / L * 1.03 for c in v))
    cu = bpy.data.curves.new("arc", "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = 0.0045
    cu.bevel_resolution = 2
    sp = cu.splines.new("POLY")
    sp.points.add(len(pts) - 1)
    for i, p in enumerate(pts):
        sp.points[i].co = (*p, 1.0)
    arc = bpy.data.objects.new("arc", cu)
    bpy.context.collection.objects.link(arc)
    arc.data.materials.append(emis("arc", (1.0, 0.55, 0.28), 7.0))
    cu.bevel_factor_mapping_end = "SPLINE"
    cu.bevel_factor_end = 0.0
    cu.keyframe_insert("bevel_factor_end", frame=6)
    cu.bevel_factor_end = 1.0
    cu.keyframe_insert("bevel_factor_end", frame=max(12, int(NF * 0.55)))

    # --- camera: slow orbit + push in
    cd = bpy.data.cameras.new("Cam")
    cd.lens = 30
    cam = bpy.data.objects.new("Cam", cd)
    bpy.context.collection.objects.link(cam)
    sc.camera = cam
    tgt = bpy.data.objects.new("tgt", None)
    bpy.context.collection.objects.link(tgt)
    tgt.location = (0, 0.05, 0)
    c = cam.constraints.new("TRACK_TO")
    c.target = tgt
    c.track_axis = "TRACK_NEGATIVE_Z"
    c.up_axis = "UP_Y"
    cd.dof.use_dof = True
    cd.dof.focus_distance = 4.0
    cd.dof.aperture_fstop = 3.2

    for f in range(NF):
        t = f / max(1, NF - 1)
        ang = R(-10 + 20 * t)
        dist = 3.55 - 0.35 * t
        cam.location = (math.sin(ang) * dist, math.cos(ang) * dist, 0.55 - 0.25 * t)
        cam.keyframe_insert("location", frame=f + 1)

    # --- compositor glare for the CG bloom
    sc.use_nodes = True
    nt = sc.node_tree
    nt.nodes.clear()
    rl = nt.nodes.new("CompositorNodeRLayers")
    gl = nt.nodes.new("CompositorNodeGlare")
    gl.glare_type = "FOG_GLOW"
    gl.quality = "MEDIUM"
    gl.mix = -0.55
    gl.threshold = 0.7
    comp = nt.nodes.new("CompositorNodeComposite")
    nt.links.new(rl.outputs[0], gl.inputs[0])
    nt.links.new(gl.outputs[0], comp.inputs[0])

    os.makedirs(OUT, exist_ok=True)
    t0 = time.time()
    for f in range(1, NF + 1):
        sc.frame_set(f)
        sc.render.filepath = os.path.join(OUT, f"g_{f:04d}.png")
        bpy.ops.render.render(write_still=True)
        if f % 10 == 0:
            print(f"  globe {f}/{NF} {time.time()-t0:.0f}s", flush=True)
    print("globe done", NF, "frames in", round(time.time() - t0), "s")


main()
