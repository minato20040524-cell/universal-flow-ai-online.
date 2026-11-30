"""Shared Spoonie character rig and animation helpers for Blender scene scripts.

Usage inside a scene script (run with the bpy module):
    sys.path.insert(0, <content/spoonie>); import rig
    sp = rig.build_spoonie(scene)          # returns the named parts
    rig.pose_face(sp, frame, "panic", look=(lx, lz), blink=1.0)
Units are rig units: Spoonie is about 2.4 tall; scale the root to fit a scene.
"""
import math
import os
import bpy

FACES_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "faces")
FACE_NAMES = ("neutral", "worried", "panic", "relief", "smug", "shock", "deadpan", "sad")


# ---------- modelling ----------
def mat(name, color, rough=0.35, metal=0.0, transmission=0.0, coat=0.0, alpha=1.0):
    m = bpy.data.materials.new(name)
    bsdf = m.node_tree.nodes["Principled BSDF"]
    bsdf.inputs["Base Color"].default_value = (*color, 1)
    bsdf.inputs["Roughness"].default_value = rough
    bsdf.inputs["Metallic"].default_value = metal
    bsdf.inputs["Transmission Weight"].default_value = transmission
    bsdf.inputs["Coat Weight"].default_value = coat
    bsdf.inputs["Alpha"].default_value = alpha
    return m


# toy-surface presets: colour mottling, roughness variation, micro bump, subsurface, edge wear, cavity dirt
SURFACES = {
    "vinyl":   dict(mottle=0.10, rvar=0.22, bump=0.3, bump_scale=140, sss=0.12, wear=0.16, dirt=0.45),
    "plastic": dict(mottle=0.08, rvar=0.25, bump=0.3, bump_scale=120, sss=0.05, wear=0.25, dirt=0.40),
    "leaf":    dict(mottle=0.18, rvar=0.10, bump=0.06, bump_scale=90, sss=0.35, wear=0.0, dirt=0.15),
    "metal":   dict(mottle=0.03, rvar=0.20, bump=0.03, bump_scale=400, sss=0.0, wear=0.0, dirt=0.35, brushed=True),
    "gloss":   dict(mottle=0.02, rvar=0.10, bump=0.01, bump_scale=300, sss=0.0, wear=0.0, dirt=0.10),
}


def surface(m, kind, unit=1.0):
    """Replace a flat material colour with a procedural, real-toy surface (Cycles: uses Bevel and AO nodes).

    unit: world metres per rig unit (the root scale), so bevel/AO/subsurface distances match the toy's size."""
    p = SURFACES[kind]
    nt = m.node_tree
    N, L = nt.nodes, nt.links
    bsdf = N["Principled BSDF"]
    base = tuple(bsdf.inputs["Base Color"].default_value)
    rough = bsdf.inputs["Roughness"].default_value

    def node(t, **kw):
        n = N.new(t)
        for k, v in kw.items():
            setattr(n, k, v)
        return n

    def rgba(n, i):  # i-th colour socket of a Mix node
        return [s for s in n.inputs if s.type == "RGBA"][i]

    coord = node("ShaderNodeTexCoord").outputs["Object"]
    if p.get("brushed"):
        stretch = node("ShaderNodeMapping")
        stretch.inputs["Scale"].default_value = (1, 1, 60)
        L.new(coord, stretch.inputs["Vector"])
        coord = stretch.outputs["Vector"]

    def noise(scale, detail=6):
        n = node("ShaderNodeTexNoise")
        n.inputs["Scale"].default_value, n.inputs["Detail"].default_value = scale, detail
        L.new(coord, n.inputs["Vector"])
        return n.outputs["Fac"]

    # colour: large soft mottling, darkened in cavities (AO) and lightened where edges are worn (bevel mask)
    mot = node("ShaderNodeMix", data_type="RGBA", blend_type="OVERLAY")
    mot.inputs["Factor"].default_value = p["mottle"] * 3
    rgba(mot, 0).default_value = base
    contrast = node("ShaderNodeMapRange")  # raw noise sits around 0.5: stretch it so the mottling shows
    contrast.inputs["From Min"].default_value, contrast.inputs["From Max"].default_value = 0.35, 0.65
    L.new(noise(4), contrast.inputs["Value"])
    L.new(contrast.outputs["Result"], rgba(mot, 1))
    col = mot.outputs[2]
    if p["wear"]:
        bev = node("ShaderNodeBevel")
        bev.inputs["Radius"].default_value = 0.04 * unit
        geo = node("ShaderNodeNewGeometry")
        dot = node("ShaderNodeVectorMath", operation="DOT_PRODUCT")
        L.new(bev.outputs["Normal"], dot.inputs[0])
        L.new(geo.outputs["Normal"], dot.inputs[1])
        edge = node("ShaderNodeMapRange")
        edge.inputs["From Min"].default_value, edge.inputs["From Max"].default_value = 0.97, 0.995
        edge.inputs["To Min"].default_value, edge.inputs["To Max"].default_value = p["wear"], 0.0
        L.new(dot.outputs["Value"], edge.inputs["Value"])
        chip = node("ShaderNodeMath", operation="MULTIPLY")
        L.new(edge.outputs["Result"], chip.inputs[0])
        L.new(noise(30, 10), chip.inputs[1])
        worn = node("ShaderNodeMix", data_type="RGBA", blend_type="SCREEN")
        L.new(chip.outputs["Value"], worn.inputs["Factor"])
        L.new(col, rgba(worn, 0))
        rgba(worn, 1).default_value = (0.9, 0.88, 0.82, 1)
        col = worn.outputs[2]
    ao = node("ShaderNodeAmbientOcclusion")
    ao.inputs["Distance"].default_value = 0.15 * unit
    cav = node("ShaderNodeMapRange")
    cav.inputs["To Min"].default_value, cav.inputs["To Max"].default_value = p["dirt"], 0.0
    L.new(ao.outputs["AO"], cav.inputs["Value"])
    dirt = node("ShaderNodeMix", data_type="RGBA", blend_type="MULTIPLY")
    L.new(cav.outputs["Result"], dirt.inputs["Factor"])
    L.new(col, rgba(dirt, 0))
    rgba(dirt, 1).default_value = (0.35, 0.3, 0.25, 1)
    # dust specks: tiny pale dots that survive the denoiser
    vor = node("ShaderNodeTexVoronoi")
    vor.inputs["Scale"].default_value = 45
    L.new(coord, vor.inputs["Vector"])
    speck = node("ShaderNodeMapRange")
    speck.inputs["From Min"].default_value, speck.inputs["From Max"].default_value = 0.0, 0.06
    speck.inputs["To Min"].default_value, speck.inputs["To Max"].default_value = p["dirt"] * 0.8, 0.0
    L.new(vor.outputs["Distance"], speck.inputs["Value"])
    dust = node("ShaderNodeMix", data_type="RGBA", blend_type="MIX")
    L.new(speck.outputs["Result"], dust.inputs["Factor"])
    L.new(dirt.outputs[2], rgba(dust, 0))
    rgba(dust, 1).default_value = (0.8, 0.78, 0.72, 1)
    L.new(dust.outputs[2], bsdf.inputs["Base Color"])

    # roughness: smudges and fingerprints
    rmap = node("ShaderNodeMapRange")
    rmap.inputs["To Min"].default_value = max(0.02, rough - p["rvar"])
    rmap.inputs["To Max"].default_value = min(1.0, rough + p["rvar"])
    L.new(noise(14, 8), rmap.inputs["Value"])
    L.new(rmap.outputs["Result"], bsdf.inputs["Roughness"])

    # micro surface: orange-peel bump
    bump = node("ShaderNodeBump")
    bump.inputs["Strength"].default_value = p["bump"]
    L.new(noise(p["bump_scale"], 4), bump.inputs["Height"])
    L.new(bump.outputs["Normal"], bsdf.inputs["Normal"])

    if p["sss"]:
        bsdf.inputs["Subsurface Weight"].default_value = p["sss"]
        bsdf.inputs["Subsurface Radius"].default_value = (0.3, 0.15, 0.08)
        bsdf.inputs["Subsurface Scale"].default_value = 0.05 * unit
    return m


def finish(obj, material, parent=None, loc=(0, 0, 0), bevel=0.0, smooth=True):
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    if material:
        obj.data.materials.append(material)
    if bevel:
        mod = obj.modifiers.new("bevel", "BEVEL")
        mod.width, mod.segments = bevel, 4
    if smooth:
        bpy.ops.object.shade_smooth()
    obj.parent = parent
    obj.location = loc
    return obj


def box(name, size, material, parent=None, loc=(0, 0, 0), bevel=0.06):
    bpy.ops.mesh.primitive_cube_add(size=1, scale=size)
    bpy.context.object.name = name
    return finish(bpy.context.object, material, parent, loc, bevel)


def ball(name, size, material, parent=None, loc=(0, 0, 0)):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1, scale=size, segments=32, ring_count=16)
    bpy.context.object.name = name
    return finish(bpy.context.object, material, parent, loc)


def cyl(name, r, depth, material, parent=None, loc=(0, 0, 0), verts=32):
    bpy.ops.mesh.primitive_cylinder_add(radius=r, depth=depth, vertices=verts)
    bpy.context.object.name = name
    return finish(bpy.context.object, material, parent, loc)


def cone(name, r1, r2, depth, material, parent=None, loc=(0, 0, 0)):
    bpy.ops.mesh.primitive_cone_add(radius1=r1, radius2=r2, depth=depth, vertices=32)
    bpy.context.object.name = name
    return finish(bpy.context.object, material, parent, loc)


def empty(scene, name, parent=None, loc=(0, 0, 0)):
    obj = bpy.data.objects.new(name, None)
    scene.collection.objects.link(obj)
    obj.parent = parent
    obj.location = loc
    return obj


# ---------- animation ----------
EASES = {
    "linear": lambda t: t,
    "smooth": lambda t: t * t * (3 - 2 * t),
    "in": lambda t: t * t,
    "out": lambda t: 1 - (1 - t) ** 2,
    "back": lambda t: 1 + 2.70158 * (t - 1) ** 3 + 1.70158 * (t - 1) ** 2,  # overshoot then settle
    "step": lambda t: 1.0 if t >= 1 else 0.0,
}


class Track:
    """Keys of (frame, value, ease-into-this-key); value may be a number or tuple."""

    def __init__(self, value):
        self.keys = [(1, value, "linear")]

    def add(self, frame, value, ease="smooth"):
        self.keys.append((frame, value, ease))
        return self

    def at(self, f):
        keys = sorted(self.keys, key=lambda k: k[0])
        if f <= keys[0][0]:
            return keys[0][1]
        for (f0, v0, _), (f1, v1, ease) in zip(keys, keys[1:]):
            if f <= f1:
                t = EASES[ease]((f - f0) / max(1e-6, f1 - f0))
                if isinstance(v0, tuple):
                    return tuple(a + (b - a) * t for a, b in zip(v0, v1))
                return v0 + (v1 - v0) * t
        return keys[-1][1]


def wobble(f, speed, seed=0.0):
    """Smooth pseudo-noise in about [-1, 1]."""
    return (math.sin(f * speed + seed) + 0.6 * math.sin(f * speed * 2.3 + seed * 1.7)
            + 0.3 * math.sin(f * speed * 4.1 + seed * 0.3)) / 1.9


def add(a, b):
    return tuple(x + y for x, y in zip(a, b))


def mul(a, b):
    return tuple(x * y for x, y in zip(a, b))


def key(obj, frame, **props):
    for prop, value in props.items():
        setattr(obj, prop, value)
        obj.keyframe_insert(prop, frame=frame)


# ---------- character ----------
def build_spoonie(scene, real=False, unit=1.0):
    """Builds Spoonie at the origin; returns a dict of the animatable parts.

    real=True gives him a real vinyl-toy surface (Cycles only); unit = metres per rig unit (his root scale)."""
    cream = mat("cream", (0.86, 0.78, 0.6), 0.3, coat=0.3)
    teal = mat("teal", (0.02, 0.32, 0.3), 0.3, coat=0.3)
    orange = mat("orange", (1.0, 0.33, 0.02), 0.35)
    white = mat("white", (0.95, 0.95, 0.92), 0.15, coat=0.5)
    black = mat("black", (0.01, 0.01, 0.01), 0.1, coat=0.6)
    green = mat("green", (0.12, 0.5, 0.06), 0.4)
    blush = mat("blush", (0.95, 0.42, 0.38), 0.6)
    steel = mat("steel", (0.8, 0.8, 0.82), 0.2, metal=1.0)
    if real:
        for m, kind in ((cream, "vinyl"), (teal, "vinyl"), (orange, "plastic"), (white, "gloss"),
                        (black, "gloss"), (green, "leaf"), (blush, "vinyl"), (steel, "metal")):
            surface(m, kind, unit)
    sweat_mat = mat("sweat", (0.45, 0.75, 1.0), 0.05, coat=1.0)

    root = empty(scene, "spoonie")  # position, heading, hops
    bob = empty(scene, "bob", root)  # squash/stretch and breathing, pivot at the feet
    legs = {}
    for side in (-1, 1):
        hip = empty(scene, f"hip{side}", bob, (side * 0.17, 0, 0.67))
        box(f"leg{side}", (0.28, 0.34, 0.62), teal, hip, (0, 0, -0.31))
        box(f"foot{side}", (0.3, 0.38, 0.12), cream, hip, (0, -0.02, -0.61))
        legs[side] = hip
    box("torso", (0.66, 0.42, 0.7), teal, bob, (0, 0, 1.02))
    box("bib", (0.46, 0.02, 0.5), cream, bob, (0, -0.215, 1.04), bevel=0.01)
    box("patch", (0.16, 0.02, 0.16), teal, bob, (-0.08, -0.23, 1.1), bevel=0.01)
    box("pocket", (0.16, 0.03, 0.12), teal, bob, (0.13, -0.235, 0.95), bevel=0.01)
    spoon = empty(scene, "spoon", bob, (0.15, -0.24, 0.98))
    cyl("spoon_handle", 0.015, 0.22, steel, spoon, (0, 0, 0.08), verts=12)
    ball("spoon_bowl", (0.04, 0.015, 0.055), steel, spoon, (0, 0, 0.2))

    shoulder = {}
    for side in (-1, 1):
        pivot = empty(scene, f"shoulder{side}", bob, (side * 0.43, 0, 1.3))
        box(f"arm{side}", (0.2, 0.24, 0.56), teal, pivot, (0, 0, -0.24))
        box(f"hand{side}", (0.22, 0.26, 0.16), cream, pivot, (0, 0, -0.56))
        shoulder[side] = pivot

    head = empty(scene, "head", bob, (0, 0, 1.38))
    box("skull", (0.82, 0.72, 0.68), cream, head, (0, 0, 0.36), bevel=0.07)
    eye_y = -0.37
    eye_group = {-1: empty(scene, "eyegrpL", head, (-0.17, eye_y, 0.43)),
                 1: empty(scene, "eyegrpR", head, (0.2, eye_y, 0.42))}
    eyes = {-1: ball("eyeL", (0.16, 0.05, 0.16), white, eye_group[-1]),
            1: ball("eyeR", (0.1, 0.04, 0.1), white, eye_group[1])}
    pupil = {-1: ball("pupilL", (0.075, 0.03, 0.075), black, eye_group[-1], (0.02, -0.04, -0.02)),
             1: ball("pupilR", (0.045, 0.02, 0.045), black, eye_group[1], (0.01, -0.03, -0.01))}
    ball("blushL", (0.08, 0.01, 0.05), blush, head, (-0.3, -0.36, 0.25))
    ball("blushR", (0.08, 0.01, 0.05), blush, head, (0.3, -0.36, 0.25))

    faces = {}
    for name in FACE_NAMES:
        m = bpy.data.materials.new(f"face_{name}")
        nt = m.node_tree
        tex = nt.nodes.new("ShaderNodeTexImage")
        tex.image = bpy.data.images.load(os.path.join(FACES_DIR, f"face_{name}.png"))
        bsdf = nt.nodes["Principled BSDF"]
        nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
        nt.links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
        bsdf.inputs["Roughness"].default_value = 0.4
        bpy.ops.mesh.primitive_plane_add(size=1)
        plane = bpy.context.object
        plane.name = f"face_{name}"
        plane.scale = (0.78, 0.62, 1)  # primitive_plane_add ignores its scale argument
        finish(plane, m, head, (0.02, -0.363, 0.39), smooth=False)
        plane.rotation_euler = (math.pi / 2, 0, 0)
        faces[name] = plane

    sweat = ball("sweat", (0.04, 0.03, 0.06), sweat_mat, head, (0.43, -0.2, 0.55))
    hat = empty(scene, "hat", head, (0.18, 0, 0.7))
    hat.rotation_euler = (0, math.radians(-12), 0)
    cyl("hat_brim", 0.17, 0.035, orange, hat)
    cone("hat_cone", 0.12, 0.02, 0.32, orange, hat, (0, 0, 0.17))
    cyl("hat_stripe", 0.085, 0.06, white, hat, (0, 0, 0.16))
    sprout = empty(scene, "sprout", head, (-0.18, 0, 0.68))
    cyl("stem", 0.02, 0.16, green, sprout, (0, 0, 0.08), verts=12)
    for side in (-1, 1):
        leaf = ball(f"leaf{side}", (0.1, 0.03, 0.045), green, sprout, (side * 0.09, 0, 0.17))
        leaf.rotation_euler = (0, side * -0.4, 0)

    return {"root": root, "bob": bob, "legs": legs, "shoulder": shoulder, "head": head,
            "eye_group": eye_group, "eyes": eyes, "pupil": pupil, "faces": faces, "sweat": sweat,
            "hat": hat, "sprout": sprout, "spoon": spoon}


PUPIL_RANGE = {-1: (0.075, 0.07), 1: (0.045, 0.045)}
PUPIL_SIZE = {"panic": 0.6, "shock": 0.42, "worried": 0.85}
LID = {"smug": 0.6, "deadpan": 0.62, "sad": 0.82, "relief": 0.75}
GROW = {"shock": 1.22, "panic": 1.08}


def pose_face(sp, f, name, look=(0.0, 0.0), blink=1.0):
    """Keys the face decal, eyes, pupils and sweat for one frame. look is in [-1, 1] (x right, z up)."""
    jitter = name == "panic"
    for side in (-1, 1):
        grow = GROW.get(name, 1.0)
        key(sp["eye_group"][side], f, scale=(grow, 1.0, grow * blink * LID.get(name, 1.0)))
        lx, lz = look
        if jitter:
            lx, lz = lx + 0.25 * wobble(f, 2.1, side), lz + 0.2 * wobble(f, 1.9, side + 4)
        rx, rz = PUPIL_RANGE[side]
        key(sp["pupil"][side], f, location=(lx * rx, -0.04 if side == -1 else -0.03, lz * rz),
            scale=(PUPIL_SIZE.get(name, 1.0),) * 3)
    for fname, plane in sp["faces"].items():
        key(plane, f, scale=(1, 1, 1) if fname == name else (0, 0, 0))
    sweaty = name in ("panic", "worried")
    key(sp["sweat"], f, scale=(1, 1, 1) if sweaty else (0, 0, 0),
        location=(0.43, -0.2, 0.55 - 0.08 * ((f % 24) / 24) if sweaty else 0.55))
