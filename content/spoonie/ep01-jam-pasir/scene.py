"""Spoonie ep01 "Jam Pasir Terbalik": builds the scene, animation and multi-shot camera in Blender.

Run: python scene.py OUT_DIR [--frame N] [--res 720] [--samples 12]
Renders PNG frames (all, or one with --frame) at 9:16. Face decals come from ../faces.py.
Every animated channel is evaluated per frame from simple tracks, so motion can mix
eased keys (anticipation, overshoot) with procedural layers (breathing, shake, wiggle).
"""
import math
import os
import sys
import bpy
from mathutils import Vector

args = sys.argv[1:]
OUT = args[0]
FRAME = int(args[args.index("--frame") + 1]) if "--frame" in args else None
RES = int(args[args.index("--res") + 1]) if "--res" in args else 720
SAMPLES = int(args[args.index("--samples") + 1]) if "--samples" in args else 12
FACES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "faces")

FPS, END = 24, 540
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.frame_start, scene.frame_end = 1, END
scene.render.fps = FPS


# ---------- modelling helpers ----------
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


def cone(name, r1, r2, depth, material, parent=None, loc=(0, 0, 0), tip_origin=0):
    bpy.ops.mesh.primitive_cone_add(radius1=r1, radius2=r2, depth=depth, vertices=32)
    obj = bpy.context.object
    obj.name = name
    for v in obj.data.vertices:  # tip_origin=1 puts the origin at the tip, -1 at the base
        v.co.z -= tip_origin * depth / 2
    return finish(obj, material, parent, loc)


def empty(name, parent=None, loc=(0, 0, 0)):
    obj = bpy.data.objects.new(name, None)
    scene.collection.objects.link(obj)
    obj.parent = parent
    obj.location = loc
    return obj


# ---------- animation helpers ----------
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


# ---------- materials ----------
CREAM = mat("cream", (0.86, 0.78, 0.6), 0.3, coat=0.3)
TEAL = mat("teal", (0.02, 0.32, 0.3), 0.3, coat=0.3)
ORANGE = mat("orange", (1.0, 0.33, 0.02), 0.35)
WHITE = mat("white", (0.95, 0.95, 0.92), 0.15, coat=0.5)
BLACK = mat("black", (0.01, 0.01, 0.01), 0.1, coat=0.6)
GREEN = mat("green", (0.12, 0.5, 0.06), 0.4)
BLUSH = mat("blush", (0.95, 0.42, 0.38), 0.6)
STEEL = mat("steel", (0.8, 0.8, 0.82), 0.2, metal=1.0)
PUDDING = mat("pudding", (0.95, 0.38, 0.6), 0.12, coat=0.6)
WOOD = mat("woodframe", (0.6, 0.33, 0.13), 0.6)
GLASS = mat("glass", (0.7, 0.88, 1.0), 0.15, coat=0.8, alpha=0.25)  # cartoon glass: no refraction
SAND = mat("sand", (0.95, 0.42, 0.08), 0.8)
BOWL = mat("bowl", (0.95, 0.95, 0.95), 0.45)
SNAIL_BODY = mat("snailbody", (0.75, 0.82, 0.45), 0.35)
SHELL = mat("shell", (0.55, 0.28, 0.12), 0.3, coat=0.5)
SWEAT = mat("sweat", (0.45, 0.75, 1.0), 0.05, coat=1.0)

table_mat = bpy.data.materials.new("table")
nt = table_mat.node_tree
wave = nt.nodes.new("ShaderNodeTexWave")
wave.inputs["Scale"].default_value = 2.5
wave.inputs["Distortion"].default_value = 0.4
ramp = nt.nodes.new("ShaderNodeValToRGB")
ramp.color_ramp.elements[0].color = (0.36, 0.16, 0.06, 1)
ramp.color_ramp.elements[1].color = (0.46, 0.22, 0.09, 1)
nt.links.new(wave.outputs["Fac"], ramp.inputs["Fac"])
nt.links.new(ramp.outputs["Color"], nt.nodes["Principled BSDF"].inputs["Base Color"])
nt.nodes["Principled BSDF"].inputs["Roughness"].default_value = 0.6  # matte, toy-set look

wall_mat = mat("wall", (0.6, 0.62, 0.66), 1.0)

# ---------- set and lights ----------
bpy.ops.mesh.primitive_plane_add(size=14)
bpy.context.object.data.materials.append(table_mat)
bpy.ops.mesh.primitive_plane_add(size=16, location=(0, 3.0, 6), rotation=(math.pi / 2, 0, 0))
bpy.context.object.data.materials.append(wall_mat)
world = bpy.data.worlds.new("world")
scene.world = world
world.color = (0.35, 0.36, 0.4)  # bright flat fill keeps shadows soft and cartoony


def light(name, kind, loc, rot, energy, size=2.0, color=(1, 1, 1)):
    data = bpy.data.lights.new(name, kind)
    data.energy, data.color = energy, color
    if kind == "AREA":
        data.size = size
    obj = bpy.data.objects.new(name, data)
    scene.collection.objects.link(obj)
    obj.location, obj.rotation_euler = loc, rot
    return obj


light("key", "AREA", (-3, -4, 5), (math.radians(55), 0, math.radians(-35)), 700, 7, (1.0, 0.96, 0.9))
light("fill", "AREA", (4, -3, 3), (math.radians(65), 0, math.radians(50)), 300, 7, (0.9, 0.93, 1.0))
light("rim", "AREA", (0.5, 2.2, 3.5), (math.radians(-45), 0, 0), 500, 3)
light("sun", "SUN", (0, 0, 5), (math.radians(50), math.radians(-30), 0), 1.2)

# ---------- Spoonie ----------
SP_X = -0.4
root = empty("spoonie", loc=(SP_X, 0, 0))  # hops, lean
bob = empty("bob", root)  # squash/stretch and breathing, pivot at the feet
for side in (-1, 1):
    box(f"leg{side}", (0.28, 0.34, 0.62), TEAL, bob, (side * 0.17, 0, 0.36))
    box(f"foot{side}", (0.3, 0.38, 0.12), CREAM, bob, (side * 0.17, -0.02, 0.06))
box("torso", (0.66, 0.42, 0.7), TEAL, bob, (0, 0, 1.02))
box("bib", (0.46, 0.02, 0.5), CREAM, bob, (0, -0.215, 1.04), bevel=0.01)
box("patch", (0.16, 0.02, 0.16), TEAL, bob, (-0.08, -0.23, 1.1), bevel=0.01)
box("pocket", (0.16, 0.03, 0.12), TEAL, bob, (0.13, -0.235, 0.95), bevel=0.01)
spoon = empty("spoon", bob, (0.15, -0.24, 0.98))
cyl("spoon_handle", 0.015, 0.22, STEEL, spoon, (0, 0, 0.08), verts=12)
ball("spoon_bowl", (0.04, 0.015, 0.055), STEEL, spoon, (0, 0, 0.2))

shoulder = {}
for side in (-1, 1):
    pivot = empty(f"shoulder{side}", bob, (side * 0.43, 0, 1.3))
    box(f"arm{side}", (0.2, 0.24, 0.56), TEAL, pivot, (0, 0, -0.24))
    box(f"hand{side}", (0.22, 0.26, 0.16), CREAM, pivot, (0, 0, -0.56))
    shoulder[side] = pivot

head = empty("head", bob, (0, 0, 1.38))
box("skull", (0.82, 0.72, 0.68), CREAM, head, (0, 0, 0.36), bevel=0.07)
EYE_Y = -0.37
eye_group = {-1: empty("eyegrpL", head, (-0.17, EYE_Y, 0.43)), 1: empty("eyegrpR", head, (0.2, EYE_Y, 0.42))}
eye_ball = {-1: ball("eyeL", (0.16, 0.05, 0.16), WHITE, eye_group[-1]),
            1: ball("eyeR", (0.1, 0.04, 0.1), WHITE, eye_group[1])}
pupil = {-1: ball("pupilL", (0.075, 0.03, 0.075), BLACK, eye_group[-1], (0.02, -0.04, -0.02)),
         1: ball("pupilR", (0.045, 0.02, 0.045), BLACK, eye_group[1], (0.01, -0.03, -0.01))}
PUPIL_RANGE = {-1: (0.075, 0.07), 1: (0.045, 0.045)}
ball("blushL", (0.08, 0.01, 0.05), BLUSH, head, (-0.3, -0.36, 0.25))
ball("blushR", (0.08, 0.01, 0.05), BLUSH, head, (0.3, -0.36, 0.25))

faces = {}
for name in ("neutral", "worried", "panic", "relief", "smug", "shock", "deadpan", "sad"):
    m = bpy.data.materials.new(f"face_{name}")
    fnt = m.node_tree
    tex = fnt.nodes.new("ShaderNodeTexImage")
    tex.image = bpy.data.images.load(os.path.join(FACES, f"face_{name}.png"))
    bsdf = fnt.nodes["Principled BSDF"]
    fnt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    fnt.links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
    bsdf.inputs["Roughness"].default_value = 0.4
    bpy.ops.mesh.primitive_plane_add(size=1)
    plane = bpy.context.object
    plane.scale = (0.78, 0.62, 1)  # primitive_plane_add ignores its scale argument
    plane.name = f"face_{name}"
    finish(plane, m, head, (0.02, -0.363, 0.39), smooth=False)
    plane.rotation_euler = (math.pi / 2, 0, 0)
    faces[name] = plane

sweat = ball("sweat", (0.04, 0.03, 0.06), SWEAT, head, (0.43, -0.2, 0.55))
hat = empty("hat", head, (0.18, 0, 0.7))
cyl("hat_brim", 0.17, 0.035, ORANGE, hat)
cone("hat_cone", 0.12, 0.02, 0.32, ORANGE, hat, (0, 0, 0.17))
cyl("hat_stripe", 0.085, 0.06, WHITE, hat, (0, 0, 0.16))
sprout = empty("sprout", head, (-0.18, 0, 0.68))
cyl("stem", 0.02, 0.16, GREEN, sprout, (0, 0, 0.08), verts=12)
for side in (-1, 1):
    leaf = ball(f"leaf{side}", (0.1, 0.03, 0.045), GREEN, sprout, (side * 0.09, 0, 0.17))
    leaf.rotation_euler = (0, side * -0.4, 0)

# ---------- hourglass, pudding, snail ----------
HG = (0.5, 0.15, 0.47)
hourglass = empty("hourglass", loc=HG)
for z in (-0.42, 0.42):
    cyl(f"hg_disc{z}", 0.22, 0.06, WOOD, hourglass, (0, 0, z))
for i in range(3):
    a = i * 2 * math.pi / 3
    cyl(f"hg_post{i}", 0.018, 0.8, WOOD, hourglass, (0.18 * math.cos(a), 0.18 * math.sin(a), 0), verts=12)
for z in (-0.2, 0.2):
    ball(f"bulb{z}", (0.15, 0.15, 0.2), GLASS, hourglass, (0, 0, z))
sand_top = cone("sand_top", 0.12, 0.0, 0.2, SAND, loc=(HG[0], HG[1], HG[2] + 0.02), tip_origin=1)
sand_top.rotation_euler = (math.pi, 0, 0)
sand_bot = cone("sand_bot", 0.13, 0.0, 0.2, SAND, loc=(HG[0], HG[1], HG[2] - 0.38), tip_origin=-1)
stream = cyl("stream", 0.012, 0.36, SAND, loc=(HG[0], HG[1], HG[2] - 0.2), verts=8)

BOWL_P = (0.02, -0.62, 0.0)
cyl("bowl", 0.22, 0.12, BOWL, loc=(BOWL_P[0], BOWL_P[1], 0.06))
pudding = ball("pudding", (0.2, 0.2, 0.14), PUDDING, loc=(BOWL_P[0], BOWL_P[1], 0.12))
ball("cherry", (0.045, 0.045, 0.045), mat("cherry", (0.7, 0.02, 0.05), 0.1, coat=0.8), pudding, (0, 0, 0.14))

snail = empty("snail", loc=(1.55, -0.15, 0))
snail_body = ball("snail_body", (0.2, 0.08, 0.06), SNAIL_BODY, snail, (0, 0, 0.06))
snail_head = ball("snail_head", (0.06, 0.06, 0.07), SNAIL_BODY, snail, (-0.2, 0, 0.1))
ball("shell", (0.12, 0.08, 0.12), SHELL, snail, (0.04, 0, 0.18))
bpy.ops.mesh.primitive_torus_add(major_radius=0.065, minor_radius=0.025)
ring = bpy.context.object
ring.rotation_euler = (math.pi / 2, 0, 0)
finish(ring, mat("shellring", (0.85, 0.6, 0.3), 0.4), snail, (0.04, -0.07, 0.18))
stalks = empty("stalks", snail, (-0.22, 0, 0.15))
for side in (-1, 1):
    cyl(f"stalk{side}", 0.008, 0.1, SNAIL_BODY, stalks, (0, side * 0.03, 0.05), verts=8)
    ball(f"snail_eye{side}", (0.02, 0.02, 0.02), BLACK, stalks, (0, side * 0.03, 0.11))

# ---------- story beats (frames at 24 fps) ----------
FLIPS = [132, 200, 222, 240]  # Spoonie flips; the last three are frantic
FL = 8  # flip duration
SNAIL_FLIP, SFL = 325, 12
DUMP_END, DING, BURST = 345, 372, 392
FACE_TIMELINE = [(1, "neutral"), (92, "worried"), (104, "panic"), (250, "relief"), (278, "smug"),
                 (352, "worried"), (365, "shock"), (430, "deadpan"), (470, "sad")]


def face_at(f):
    return [name for start, name in FACE_TIMELINE if start <= f][-1]


# Spoonie body
root_loc = Track((SP_X, 0, 0))
root_rot = Track((0, 0, 0))
squash = Track((1, 1, 1))
hops = [(118, 130)] + [(f - 8, f) for f in FLIPS[1:]]  # (takeoff, land)
for take, land in hops:
    mid = (take + land) / 2
    root_loc.add(take, (SP_X, 0, 0)).add(mid, (SP_X + 0.03, 0, 0.22), "out").add(land, (SP_X, 0, 0), "in")
    squash.add(take - 4, (1, 1, 1)).add(take - 1, (1.1, 1.1, 0.84), "out").add(take + 2, (0.93, 0.93, 1.14), "out")
    squash.add(land - 1, (0.97, 0.97, 1.05)).add(land + 2, (1.13, 1.13, 0.83), "out").add(land + 9, (1, 1, 1), "back")
for f in FLIPS:
    root_rot.add(f - 5, (0, 0, 0)).add(f - 1, (0, 0.16, 0), "back").add(f + FL + 4, (0, 0.05, 0)).add(f + FL + 12, (0, 0, 0), "back")
root_loc.add(BURST + 5, (SP_X, 0, 0)).add(BURST + 9, (SP_X - 0.02, 0.12, 0.06), "out").add(BURST + 18, (SP_X, 0.1, 0), "in")
root_rot.add(BURST + 5, (0, 0, 0)).add(BURST + 10, (-0.2, 0, 0), "out").add(BURST + 24, (0, 0, 0), "back")
squash.add(466, (1, 1, 1)).add(476, (1.04, 1.04, 0.93)).add(492, (1.0, 1.0, 1.0))  # sigh

head_rot = Track((0, 0, 0.25))
(head_rot.add(40, (0, 0, 0.25)).add(46, (0.06, 0, 0.5), "back")  # glance at the hourglass
 .add(96, (0.06, 0, 0.5)).add(104, (0, 0, 0.05), "back")  # snaps to camera: panic
 .add(114, (0.05, 0, 0.5), "back").add(150, (0, 0.08, 0.45))
 .add(190, (0.1, 0, 0.55)).add(205, (-0.06, -0.1, 0.4)).add(215, (0.08, 0.1, 0.55))
 .add(230, (-0.05, -0.08, 0.4)).add(244, (0.06, 0.06, 0.5))
 .add(250, (0, 0, 0.08), "back").add(278, (0, 0, 0.08)).add(284, (0, -0.14, 0.05), "back")  # smug tilt
 .add(350, (0, -0.14, 0.05)).add(356, (0.12, 0, 0.5), "back")  # hears the sand
 .add(372, (0.12, 0, 0.5)).add(377, (0, 0, 0), "back")  # ding: stares at camera
 .add(BURST + 6, (0, 0, 0)).add(BURST + 9, (-0.25, 0, 0), "out").add(BURST + 13, (-0.1, 0, 0.18))
 .add(BURST + 17, (-0.05, 0, -0.14)).add(BURST + 21, (0, 0, 0.08)).add(BURST + 26, (0, 0, 0), "back")
 .add(470, (0, 0, 0)).add(482, (0.16, 0.05, 0)).add(505, (0.16, 0.05, 0)).add(515, (0.12, 0, 0.35)))

ARM_REST = {1: (0, -0.08, 0), -1: (0, 0.08, 0)}
arm = {side: Track(ARM_REST[side]) for side in (-1, 1)}
for f in FLIPS:
    (arm[1].add(f - 7, (0.35, -0.1, 0)).add(f - 2, (-0.1, -0.95, 0), "out")
     .add(f + FL, (-0.45, -0.6, 0.3)).add(f + FL + 9, ARM_REST[1], "back"))
for i, f in enumerate(range(194, 248, 6)):  # free arm flails during the frantic flips
    arm[-1].add(f, (-0.7, 0.6, 0) if i % 2 else (0.4, 0.25, 0))
arm[-1].add(250, ARM_REST[-1], "back")
(arm[-1].add(256, ARM_REST[-1]).add(262, (-2.5, -0.35, 0), "out").add(266, (-2.5, -0.12, 0))
 .add(270, (-2.5, -0.4, 0)).add(274, (-2.5, -0.15, 0)).add(282, ARM_REST[-1], "back"))
for side in (-1, 1):
    out = 1.0 if side == -1 else -1.0
    (arm[side].add(BURST + 6, ARM_REST[side]).add(BURST + 10, (-0.6, out, 0), "out")
     .add(BURST + 24, ARM_REST[side], "back").add(470, ARM_REST[side]).add(482, (-0.15, ARM_REST[side][1] * 2, 0)))

hat_rot = Track((0, math.radians(-12), 0))
hat_rot.add(BURST + 8, (0, math.radians(-12), 0)).add(BURST + 13, (0.35, -0.75, 0), "back")

# pupil look directions in [-1, 1] (x right, z up); quick darts
LOOK = {"cam": (0, 0), "hg": (0.8, -0.35), "snail": (0.9, -0.8), "pudding": (0.15, -0.9), "up": (0, 0.7)}
look = Track(LOOK["hg"])
for f, target in [(30, "cam"), (46, "hg"), (104, "cam"), (114, "hg"), (250, "cam"), (262, "up"),
                  (278, "cam"), (352, "hg"), (366, "cam"), (380, "pudding"), (392, "cam"), (505, "snail")]:
    look.add(f - 3, look.at(f - 3)).add(f, LOOK[target], "out")
BLINKS = [36, 90, 160, 300, 444, 500]


def eye_scale(f):
    s = 1.0
    for b in BLINKS:
        if 0 <= f - b < 4:
            s = min(s, (1.0, 0.15, 0.15, 0.6)[f - b])
    name = face_at(f)
    lid = {"smug": 0.6, "deadpan": 0.62, "sad": 0.82, "relief": 0.75}.get(name, 1.0)
    grow = {"shock": 1.22, "panic": 1.08}.get(name, 1.0)
    return (grow, 1.0, grow * s * lid)


PUPIL_SIZE = {"panic": 0.6, "shock": 0.42, "worried": 0.85}

# hourglass flips and sand
hg_rot, hg_loc = Track((0, 0, 0)), Track(HG)
for n, f in enumerate(FLIPS + [SNAIL_FLIP]):
    dur = SFL if f == SNAIL_FLIP else FL
    hg_rot.add(f, (0, n * math.pi, 0)).add(f + dur, (0, (n + 1) * math.pi, 0), "back")
    hg_loc.add(f, HG).add(f + dur / 2, add(HG, (0, 0, 0.14)), "out").add(f + dur, HG, "in")

SEGMENTS = [(1, FLIPS[0], 0.5, 0.06), (FLIPS[0] + FL, FLIPS[1], 0.94, 0.06),
            (FLIPS[1] + FL, FLIPS[2], 0.94, 0.06), (FLIPS[2] + FL, FLIPS[3], 0.94, 0.06),
            (FLIPS[3] + FL, SNAIL_FLIP, 0.94, 0.8), (SNAIL_FLIP + SFL, DUMP_END, 0.2, 0.0)]


def upper_sand(f):
    for s, e, a, b in SEGMENTS:
        if s <= f <= e:
            return a + (b - a) * (f - s) / (e - s), True
    return (0.0, False) if f > DUMP_END else (None, False)


# snail
snail_loc = Track((1.55, -0.15, 0))
(snail_loc.add(300, (0.95, -0.02, 0), "linear").add(318, (0.8, -0.02, 0)).add(SNAIL_FLIP, (0.74, -0.02, 0), "out")
 .add(SNAIL_FLIP + 8, (0.8, -0.02, 0)).add(440, (0.8, -0.02, 0)).add(500, (0.42, -0.82, 0)))
snail_rot = Track((0, 0, 0)).add(440, (0, 0, 0)).add(452, (0, 0, 1.03))

# pudding blobs: flying ones fly, then sticky copies on Spoonie (or table) appear where they land
HEAD_W = Vector((SP_X, 0, 1.38))
G = -9.8 / FPS ** 2
STICKY = [("head", (-0.27, -0.385, 0.27)), ("head", (0.1, -0.385, 0.6)), ("head", (0.26, -0.385, 0.14)),
          ("bob", (-0.18, -0.24, 1.12)), ("bob", (0.22, -0.24, 0.86))]
TABLE = [(0.3, -0.84, 0.0), (0.68, -0.35, 0.0), (-0.85, -0.6, 0.0), (0.2, -1.15, 0.0), (-0.3, -1.0, 0.0),
         (0.85, -0.95, 0.0), (0.5, 0.15, 0.93)]
EATEN = 0
blob_specs = []
for parent_name, local in STICKY:
    base = HEAD_W if parent_name == "head" else Vector((SP_X, 0, 0))
    blob_specs.append((base + Vector(local), parent_name, local))
for tgt in TABLE:
    blob_specs.append((Vector(tgt), None, tgt))

flying, sticky = [], []
for i, (target, parent_name, local) in enumerate(blob_specs):
    fly = ball(f"fly{i}", (0.06, 0.06, 0.06), PUDDING, loc=BOWL_P)
    parent = {"head": head, "bob": bob}.get(parent_name)
    on_body = parent is not None
    size = (0.09, 0.025, 0.07) if on_body else (0.1, 0.1, 0.035)
    stick = ball(f"splat{i}", size, PUDDING, parent, local)
    flight = 6 + (i % 4)
    flying.append((fly, Vector((BOWL_P[0], BOWL_P[1], 0.2)), target, flight))
    sticky.append((stick, flight))

# ---------- camera shots ----------
HEAD_C = (SP_X + 0.03, 0, 1.74)
shots = [  # start, cam from, cam to, look from, look to, lens from, lens to, shake, focus
    (1, (0.2, -5.4, 1.55), (0.12, -4.7, 1.45), (0.05, 0, 0.95), (0.05, 0, 0.98), 45, 45, 0.004, HEAD_C),
    (60, (0.68, -1.75, 0.42), (0.6, -1.5, 0.46), HG, HG, 55, 55, 0.003, HG),
    (96, (SP_X + 0.35, -2.7, 1.85), (SP_X + 0.25, -2.5, 1.82), HEAD_C, HEAD_C, 40, 42, 0.004, HEAD_C),
    (120, (1.0, -3.3, 1.15), (0.9, -3.0, 1.1), (0.1, 0, 0.85), (0.12, 0, 0.85), 40, 40, 0.008, (0.1, 0, 0.9)),
    (150, (0.2, -1.7, 0.75), (0.28, -1.5, 0.68), HG, HG, 55, 55, 0.004, HG),
    (190, (0.1, -3.9, 1.3), (0.15, -3.6, 1.25), (0.1, 0, 0.9), (0.1, 0, 0.9), 38, 38, 0.022, (0.1, 0, 0.9)),
    (250, (SP_X + 0.12, -2.65, 1.85), (SP_X + 0.06, -2.4, 1.82), HEAD_C, HEAD_C, 40, 40, 0.003, HEAD_C),
    (300, (1.5, -1.25, 0.16), (1.38, -1.08, 0.15), (0.85, -0.02, 0.14), (0.6, 0.1, 0.32), 45, 45, 0.003, "snail"),
    (345, (0.55, -1.55, 0.5), (0.53, -1.45, 0.5), HG, HG, 45, 47, 0.002, HG),
    (365, (SP_X + 0.25, -2.8, 1.8), (SP_X + 0.22, -2.7, 1.8), HEAD_C, HEAD_C, 30, 52, 0.008, HEAD_C),
    (392, (0.15, -3.7, 1.3), (0.1, -3.4, 1.28), (-0.1, -0.2, 0.9), (-0.1, -0.2, 0.95), 35, 35, 0.03, HEAD_C),
    (430, (SP_X + 0.05, -2.6, 1.78), (SP_X + 0.03, -2.3, 1.76), HEAD_C, HEAD_C, 40, 40, 0.003, HEAD_C),
    (490, (0.12, -1.95, 0.26), (0.18, -1.8, 0.24), (0.38, -0.82, 0.08), (0.4, -0.84, 0.08), 50, 50, 0.003, "snail"),
]


def camera_at(f):
    i = max(k for k, s in enumerate(shots) if s[0] <= f)
    start, c0, c1, t0, t1, l0, l1, shake, focus = shots[i]
    end = shots[i + 1][0] if i + 1 < len(shots) else END
    t = (f - start) / max(1, end - start)
    st = EASES["smooth"](t)
    cam = Vector(c0).lerp(Vector(c1), st)
    tgt = Vector(t0).lerp(Vector(t1), st)
    lens_t = EASES["out"](min(1.0, (f - start) / 6)) if l1 - l0 > 20 else st  # crash zoom on big lens jumps
    lens = l0 + (l1 - l0) * lens_t
    amp = shake * (1 + (3 * math.exp(-(f - BURST) / 8) if f >= BURST else 0))
    cam += Vector((wobble(f, 0.31, 1) * amp, 0, wobble(f, 0.27, 5) * amp))
    tgt += Vector((wobble(f, 0.23, 9) * amp, 0, wobble(f, 0.19, 3) * amp))
    focus_pt = Vector(snail_loc.at(f)) + Vector((0, 0, 0.12)) if focus == "snail" else Vector(focus)
    return cam, tgt, lens, (focus_pt - cam).length


cam_data = bpy.data.cameras.new("cam")
cam_data.sensor_fit = "VERTICAL"
cam_data.sensor_height = 36
cam_data.dof.use_dof = True
cam_data.dof.aperture_fstop = 4.5
cam = bpy.data.objects.new("cam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam


# ---------- bake everything per frame ----------
def k(obj, frame, **props):
    for prop, value in props.items():
        setattr(obj, prop, value)
        obj.keyframe_insert(prop, frame=frame)


for f in range(1, END + 1):
    k(root, f, location=root_loc.at(f), rotation_euler=root_rot.at(f))
    breath = 1 + 0.012 * math.sin(f * 2 * math.pi / 50)
    k(bob, f, scale=mul(squash.at(f), (1, 1, breath)))
    name = face_at(f)
    jitter = (0.04 * wobble(f, 1.7), 0, 0.03 * wobble(f, 1.3, 2)) if name == "panic" else (0, 0, 0)
    k(head, f, rotation_euler=add(head_rot.at(f), jitter))
    for side in (-1, 1):
        sway = (0.03 * wobble(f, 0.08, side * 3), 0, 0)
        k(shoulder[side], f, rotation_euler=add(arm[side].at(f), sway))
        k(eye_group[side], f, scale=eye_scale(f))
        lx, lz = look.at(f)
        if name == "panic":
            lx, lz = lx + 0.25 * wobble(f, 2.1, side), lz + 0.2 * wobble(f, 1.9, side + 4)
        rx, rz = PUPIL_RANGE[side]
        k(pupil[side], f, location=(lx * rx, -0.04 if side == -1 else -0.03, lz * rz),
          scale=(PUPIL_SIZE.get(name, 1.0),) * 3)
    for fname, plane in faces.items():
        k(plane, f, scale=(1, 1, 1) if fname == name else (0, 0, 0))
    sweaty = name == "panic" or (name == "relief" and f < 268)
    k(sweat, f, scale=(1, 1, 1) if sweaty else (0, 0, 0),
      location=(0.43, -0.2, 0.55 - 0.08 * ((f % 24) / 24) if sweaty else 0.55))
    k(hat, f, rotation_euler=hat_rot.at(f))
    # sprout: idle sway, trembles as an alarm when worried/panicking, droops after the burst
    amp = {"worried": 0.25, "panic": 0.45}.get(name, 0.05)
    droop = EASES["out"](min(1, max(0, (f - BURST - 6) / 14))) * 1.2
    k(sprout, f, rotation_euler=(droop, amp * wobble(f, 2.4 if amp > 0.1 else 0.15), 0.1 * wobble(f, 0.1)))

    k(hourglass, f, rotation_euler=hg_rot.at(f), location=hg_loc.at(f))
    u, flowing = upper_sand(f)
    hidden = u is None
    u = u or 0.0
    k(sand_top, f, scale=(0, 0, 0) if hidden else (max(u, 1e-3) ** (1 / 3),) * 3)
    k(sand_bot, f, scale=(0, 0, 0) if hidden else (max(1 - u, 1e-3) ** (1 / 3),) * 3)
    k(stream, f, scale=(1, 1, 1) if flowing and u > 0.01 else (0, 0, 0))

    moving = 1 <= f <= SNAIL_FLIP or 440 <= f <= 500
    k(snail, f, location=snail_loc.at(f), rotation_euler=snail_rot.at(f))
    crawl = 1 + (0.07 * math.sin(f * 0.5) if moving else 0)
    k(snail_body, f, scale=(crawl, 1, 1 / crawl))
    k(stalks, f, rotation_euler=(0.25 * wobble(f, 0.2, 1), 0.2 * wobble(f, 0.17, 4), 0))
    munch = 1 + (0.18 * abs(math.sin(f * 0.6)) if f > 505 else 0)
    k(snail_head, f, scale=(1, 1, munch))

    jiggle = 0.12 * math.sin(f * 1.9) * max(0, (f - 378) / 14) if 378 <= f < BURST else 0
    if f < BURST:
        k(pudding, f, scale=(1 + jiggle, 1 + jiggle, 1 - jiggle * 1.5))
    else:
        k(pudding, f, scale=(1.1, 1.1, max(0.25, 1.6 - (f - BURST) * 0.4)))
    for (fly, start, target, flight), (stick, _) in zip(flying, sticky):
        t = f - BURST
        if 0 <= t < flight:
            vel = (target - start - Vector((0, 0, 0.5 * G * flight ** 2))) / flight
            pos = start + vel * t + Vector((0, 0, 0.5 * G * t * t))
            k(fly, f, location=pos, scale=(0.9, 0.9, 1.3))
        else:
            k(fly, f, location=start, scale=(0, 0, 0))
        landed = t - flight
        pop = 0.0 if landed < 0 else EASES["back"](min(1.0, landed / 4))
        k(stick, f, scale=(pop, pop, pop))

    c, tgt, lens, dist = camera_at(f)
    cam.location = c
    cam.rotation_euler = (tgt - c).to_track_quat("-Z", "Y").to_euler()
    cam.keyframe_insert("location", frame=f)
    cam.keyframe_insert("rotation_euler", frame=f)
    cam_data.lens = lens
    cam_data.keyframe_insert("lens", frame=f)
    cam_data.dof.focus_distance = dist
    cam_data.dof.keyframe_insert("focus_distance", frame=f)

# the snail eats the nearest table blob at the end
eaten = sticky[len(STICKY) + EATEN][0]
for f in range(505, END + 1):
    k(eaten, f, scale=(max(0.0, 1 - (f - 505) / 30),) * 3)

# ---------- render ----------
r = scene.render
r.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
scene.cycles.max_bounces = 6
r.use_motion_blur = True
r.motion_blur_shutter = 0.5
r.resolution_x, r.resolution_y = RES, RES * 16 // 9
r.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "AgX"
scene.view_settings.look = "AgX - Base Contrast"
r.use_persistent_data = False  # persistent data intermittently rendered the hourglass wood black
r.use_overwrite = False  # re-running resumes an interrupted render

if FRAME:
    scene.frame_set(FRAME)
    r.filepath = f"{OUT}/test_{FRAME:04d}.png"
    bpy.ops.render.render(write_still=True)
else:
    r.filepath = f"{OUT}/f_"
    bpy.ops.render.render(animation=True)
