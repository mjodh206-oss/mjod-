"""Procedural 3D character for the film: mesh + armature (spine, head, 5 fingers
per hand) + cloth-ready coat.  Runs inside Blender (bpy).

    LD_LIBRARY_PATH=work/xstubs python3 cg/build_char.py
"""
import bpy, bmesh, math, os, sys
from mathutils import Vector, Matrix

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
H = 1.85  # total height in metres


# ---------------------------------------------------------------- helpers
def new_mesh(name, verts, faces, collection=None):
    me = bpy.data.meshes.new(name)
    me.from_pydata([tuple(v) for v in verts], [], [tuple(f) for f in faces])
    me.validate()
    me.update()
    ob = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(ob)
    return ob


def loft(name, profiles, close_start=True, close_end=True, seg=16):
    """profiles: list of (center Vector, rx, ry[, roll]) -> smooth tapered tube"""
    verts, faces = [], []
    rings = []
    for pr in profiles:
        c, rx, ry = pr[0], pr[1], pr[2]
        ring = []
        for i in range(seg):
            a = 2 * math.pi * i / seg
            ring.append(Vector((c.x + math.cos(a) * rx, c.y + math.sin(a) * ry, c.z)))
        rings.append(ring)
        verts.extend(ring)
    for r in range(len(rings) - 1):
        b0, b1 = r * seg, (r + 1) * seg
        for i in range(seg):
            j = (i + 1) % seg
            faces.append((b0 + i, b0 + j, b1 + j, b1 + i))
    if close_start:
        faces.append(tuple(range(seg - 1, -1, -1)))
    if close_end:
        off = (len(rings) - 1) * seg
        faces.append(tuple(range(off, off + seg)))
    return new_mesh(name, verts, faces), verts


def sphere(name, loc, r, scale=(1, 1, 1), segs=20, rings=14):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=segs, ring_count=rings, radius=r, location=loc)
    ob = bpy.context.object
    ob.name = name
    ob.scale = scale
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    bpy.ops.object.shade_smooth()
    return ob


def join(objs, name):
    bpy.ops.object.select_all(action="DESELECT")
    for o in objs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    bpy.ops.object.join()
    ob = bpy.context.object
    ob.name = name
    return ob


def smooth(ob):
    bpy.context.view_layer.objects.active = ob
    bpy.ops.object.shade_smooth()


# ---------------------------------------------------------------- body
def build_body():
    parts = []
    # torso: hips -> chest -> shoulders -> neck
    profiles = [
        (Vector((0, 0, 0.94)), 0.150, 0.108),
        (Vector((0, 0, 1.02)), 0.152, 0.112),
        (Vector((0, 0, 1.12)), 0.148, 0.104),
        (Vector((0, 0, 1.24)), 0.163, 0.108),
        (Vector((0, 0, 1.36)), 0.185, 0.114),
        (Vector((0, 0, 1.44)), 0.190, 0.110),
        (Vector((0, 0, 1.50)), 0.160, 0.098),
        (Vector((0, 0, 1.545)), 0.075, 0.072),
        (Vector((0, 0, 1.60)), 0.062, 0.062),
    ]
    torso, _ = loft("torso", profiles, seg=20)
    parts.append(torso)

    # head + neck
    head = sphere("head", (0, 0, 1.695), 0.104, (0.92, 1.02, 1.16), segs=24, rings=18)
    jaw = sphere("jaw", (0, -0.022, 1.645), 0.072, (0.86, 0.95, 0.72), segs=18, rings=12)
    parts += [head, jaw]

    # arms (sleeves are separate; these are the form inside)
    for side in (-1, 1):
        shoulder = Vector((side * 0.185, 0, 1.44))
        elbow = Vector((side * 0.235, 0.015, 1.19))
        wrist = Vector((side * 0.255, 0.02, 0.97))
        prof = [
            (Vector((side * 0.105, 0, 1.455)), 0.075, 0.075),
            (shoulder + Vector((0, 0, 0.02)), 0.064, 0.064),
            (shoulder.lerp(elbow, 0.35), 0.055, 0.055),
            (elbow, 0.046, 0.046),
            (elbow.lerp(wrist, 0.6), 0.040, 0.040),
            (wrist, 0.033, 0.033),
        ]
        arm, _ = loft(f"arm{side}", prof, seg=14)
        parts.append(arm)

    # legs
    for side in (-1, 1):
        hip = Vector((side * 0.088, 0, 0.95))
        knee = Vector((side * 0.095, 0.005, 0.50))
        ankle = Vector((side * 0.098, 0.01, 0.075))
        prof = [
            (hip, 0.082, 0.085),
            (hip.lerp(knee, 0.5), 0.070, 0.072),
            (knee, 0.058, 0.060),
            (knee.lerp(ankle, 0.55), 0.050, 0.052),
            (ankle, 0.040, 0.045),
        ]
        leg, _ = loft(f"leg{side}", prof, seg=14)
        parts.append(leg)
        boot, _ = loft(f"boot{side}", [
            (Vector((side * 0.098, 0.005, 0.30)), 0.058, 0.060),
            (Vector((side * 0.098, 0.0, 0.16)), 0.052, 0.056),
            (Vector((side * 0.098, -0.005, 0.055)), 0.052, 0.060),
            (Vector((side * 0.098, -0.075, 0.028)), 0.048, 0.062),
        ], seg=14)
        parts.append(boot)

    body = join(parts, "Body")
    smooth(body)
    return body


def build_hand(side):
    """palm + 5 articulated fingers (3 phalanges each) — rigid-skinned to finger bones"""
    objs = []
    palm = sphere(f"palm{side}", (side * 0.262, 0.02, 0.935), 0.036, (1.55, 0.75, 1.05), segs=16, rings=12)
    objs.append(palm)
    # finger roots relative to palm
    roots = [
        ("thumb", -0.028, 0.030, 0.010, 0.034, 0.55),
        ("index", -0.020, -0.052, 0.0, 0.030, 0.10),
        ("middle", -0.004, -0.056, 0.0, 0.032, 0.05),
        ("ring", 0.012, -0.052, 0.0, 0.030, 0.02),
        ("pinky", 0.026, -0.044, 0.0, 0.026, -0.05),
    ]
    for name, dx, dy, dz, r, spread in roots:
        base = Vector((side * 0.262 - side * dx * 0.2, 0.02 + dy, 0.935 + dz))
        seglen = [r * 1.35, r * 1.05, r * 0.75]
        cur = base
        direction = Vector((side * math.sin(spread) * 0.4, -1, -0.12)).normalized()
        for k, L in enumerate(seglen):
            nxt = cur + direction * L
            prof = [(cur, r * (1 - 0.12 * k), r * (1 - 0.12 * k)),
                    (cur.lerp(nxt, 0.5), r * (1 - 0.18 * k), r * (1 - 0.18 * k)),
                    (nxt, r * (0.82 - 0.2 * k), r * (0.82 - 0.2 * k))]
            f, _ = loft(f"{name}{k}{side}", prof, seg=8)
            objs.append(f)
            cur = nxt
            direction = (direction + Vector((0, 0, -0.16))).normalized()
    hand = join(objs, f"Hand{side}")
    smooth(hand)
    return hand


def build_coat():
    """long wool coat: closed shell that flares to mid-calf, plus a collar"""
    prof = [
        (Vector((0, 0, 1.505)), 0.205, 0.120),   # collar base
        (Vector((0, 0, 1.46)), 0.212, 0.128),
        (Vector((0, 0, 1.36)), 0.212, 0.132),
        (Vector((0, 0, 1.24)), 0.198, 0.128),
        (Vector((0, 0, 1.10)), 0.196, 0.130),
        (Vector((0, 0, 0.98)), 0.208, 0.142),
        (Vector((0, 0, 0.86)), 0.238, 0.168),
        (Vector((0, 0, 0.72)), 0.268, 0.196),
        (Vector((0, 0, 0.60)), 0.286, 0.214),
    ]
    coat, verts = loft("Coat", prof, seg=28)
    smooth(coat)
    collar, _ = loft("Collar", [
        (Vector((0, 0, 1.50)), 0.098, 0.092),
        (Vector((0, 0, 1.545)), 0.108, 0.104),
        (Vector((0, 0, 1.575)), 0.112, 0.110),
    ], seg=20)
    coat = join([coat, collar], "Coat")
    smooth(coat)
    return coat


def build_hat():
    crown = sphere("hat_crown", (0, 0, 1.79), 0.093, (1.06, 1.1, 0.62), segs=20, rings=12)
    brim_f, _ = loft("hat_brim", [(Vector((0, -0.02, 1.762)), 0.108, 0.118),
                                  (Vector((0, -0.06, 1.757)), 0.115, 0.145)], seg=20)
    hat = join([crown, brim_f], "Hat")
    smooth(hat)
    return hat


# ---------------------------------------------------------------- armature
def bone_spec():
    """name: (head, tail, parent, connected)"""
    B = {}
    A = lambda *v: Vector(v)
    B["root"] = (A(0, 0, 0), A(0, 0, 0.18), None, False)
    B["hips"] = (A(0, 0, 0.94), A(0, 0, 1.06), "root", False)
    B["spine"] = (A(0, 0, 1.06), A(0, 0, 1.22), "hips", True)
    B["chest"] = (A(0, 0, 1.22), A(0, 0, 1.44), "spine", True)
    B["neck"] = (A(0, 0, 1.47), A(0, 0, 1.60), "chest", False)
    B["head"] = (A(0, 0, 1.60), A(0, 0, 1.82), "neck", True)
    B["jaw"] = (A(0, 0.005, 1.655), A(0, -0.075, 1.625), "head", False)
    for s, sfx in ((-1, "L"), (1, "R")):
        B[f"clavicle.{sfx}"] = (A(s * 0.03, 0, 1.43), A(s * 0.155, 0, 1.445), "chest", False)
        B[f"upperarm.{sfx}"] = (A(s * 0.175, 0, 1.44), A(s * 0.235, 0.015, 1.19), f"clavicle.{sfx}", True)
        B[f"forearm.{sfx}"] = (A(s * 0.235, 0.015, 1.19), A(s * 0.255, 0.02, 0.97), f"upperarm.{sfx}", True)
        B[f"hand.{sfx}"] = (A(s * 0.255, 0.02, 0.97), A(s * 0.262, 0.02, 0.90), f"forearm.{sfx}", True)
        roots = [("thumb", 0.246, 0.05, 0.955, 0.030, 0.5),
                 ("index", 0.257, -0.032, 0.945, 0.028, 0.1),
                 ("middle", 0.261, -0.036, 0.947, 0.030, 0.0),
                 ("ring", 0.266, -0.032, 0.945, 0.028, -0.03),
                 ("pinky", 0.271, -0.026, 0.941, 0.024, -0.08)]
        for name, x, y, z, r, spread in roots:
            cur = Vector((s * x, y, z))
            d = Vector((s * math.sin(spread) * 0.4, -1, -0.12)).normalized()
            for k, L in enumerate([r * 1.35, r * 1.05, r * 0.75]):
                nxt = cur + d * L
                B[f"f_{name}{k}.{sfx}"] = (cur, nxt, f"hand.{sfx}" if k == 0 else f"f_{name}{k-1}.{sfx}", k > 0)
                cur = nxt
                d = (d + Vector((0, 0, -0.16))).normalized()
        B[f"thigh.{sfx}"] = (A(s * 0.088, 0, 0.95), A(s * 0.095, 0.005, 0.50), "hips", False)
        B[f"shin.{sfx}"] = (A(s * 0.095, 0.005, 0.50), A(s * 0.098, 0.01, 0.075), f"thigh.{sfx}", True)
        B[f"foot.{sfx}"] = (A(s * 0.098, 0.01, 0.075), A(s * 0.098, -0.10, 0.035), f"shin.{sfx}", True)
    return B


def build_rig():
    bpy.ops.object.armature_add(enter_editmode=True, location=(0, 0, 0))
    arm = bpy.context.object
    arm.name = "Rig"
    eb = arm.data.edit_bones
    for b in list(eb):
        eb.remove(b)
    spec = bone_spec()
    made = {}
    for name, (head, tail, parent, conn) in spec.items():
        b = eb.new(name)
        b.head, b.tail = head, tail
        b.use_deform = name not in ("root",)
        made[name] = b
    for name, (head, tail, parent, conn) in spec.items():
        if parent:
            made[name].parent = made[parent]
            made[name].use_connect = conn
    bpy.ops.object.mode_set(mode="OBJECT")
    return arm


def skin(ob, arm, power=4.0, max_infl=3, overrides=None):
    """distance-based smooth skinning (no dependency on bone-heat)"""
    deform = [b for b in arm.data.bones if b.use_deform]
    groups = {}
    for b in deform:
        groups[b.name] = ob.vertex_groups.new(name=b.name)
    segs = [(b.name, b.head_local.copy(), b.tail_local.copy()) for b in deform]
    for v in ob.data.vertices:
        p = v.co.copy()
        if overrides:
            forced = overrides(p)
            if forced:
                groups[forced].add([v.index], 1.0, "REPLACE")
                continue
        scored = []
        for name, h, t in segs:
            ab = t - h
            L2 = ab.length_squared or 1e-9
            u = max(0.0, min(1.0, (p - h).dot(ab) / L2))
            d = (p - (h + ab * u)).length
            scored.append((d, name))
        scored.sort()
        top = scored[:max_infl]
        ws = [(n, 1.0 / ((d + 1e-3) ** power)) for d, n in top]
        tot = sum(w for _, w in ws)
        for n, w in ws:
            groups[n].add([v.index], w / tot, "REPLACE")
    mod = ob.modifiers.new("Armature", "ARMATURE")
    mod.object = arm
    ob.parent = arm


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    body = build_body()
    hands = [build_hand(s) for s in (-1, 1)]
    hat = build_hat()
    rig = build_rig()

    for ob in [body] + hands + [hat]:
        # palm/finger faces -> hand bone, hat -> head bone
        def ov(p, ob=ob):
            if ob is hat:
                return "head"
            if ob in hands:
                side = "L" if ob.location.x < 0 or "Hand-1" in ob.name else "R"
                # decide by mesh centroid x
                cx = sum(v.co.x for v in ob.data.vertices) / len(ob.data.vertices)
                sfx = "L" if cx < 0 else "R"
                # fingers named f_*
                best, bd = None, 1e9
                for b in rig.data.bones:
                    if not b.name.startswith("f_") and b.name != f"hand.{sfx}":
                        continue
                    if not b.name.endswith("." + sfx):
                        continue
                    h, t = b.head_local, b.tail_local
                    ab = t - h
                    L2 = ab.length_squared or 1e-9
                    u = max(0.0, min(1.0, (p - h).dot(ab) / L2))
                    d = (p - (h + ab * u)).length
                    if d < bd:
                        bd, best = d, b.name
                return best
            return None
        skin(ob, rig, overrides=ov)

    bpy.ops.object.select_all(action="DESELECT")
    bpy.context.view_layer.objects.active = rig
    bpy.ops.wm.save_as_mainfile(filepath=os.path.join(ROOT, "work", "char_base.blend"))
    print("BODY verts", len(body.data.vertices), "bones", len(rig.data.bones))


if __name__ == "__main__":
    main()
