"""Spoonie ep01 "Jam Pasir Terbalik": builds the scene and animation in Blender.

Run: python scene.py OUT_DIR [--frame N] [--res 540] [--samples 24] [--step 2]
Renders PNG frames (all, or one with --frame) at 9:16.
"""
import math
import sys
import bpy

args = sys.argv[1:]
OUT = args[0]
FRAME = int(args[args.index("--frame") + 1]) if "--frame" in args else None
RES = int(args[args.index("--res") + 1]) if "--res" in args else 540
SAMPLES = int(args[args.index("--samples") + 1]) if "--samples" in args else 24
STEP = int(args[args.index("--step") + 1]) if "--step" in args else 1  # 2 = stop-motion "on twos"

FPS, END = 24, 432
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.frame_start, scene.frame_end = 1, END
scene.render.fps = FPS


# ---------- helpers ----------
def mat(name, color, rough=0.35, metal=0.0, emit=None, transmission=0.0):
    m = bpy.data.materials.new(name)
    bsdf = m.node_tree.nodes["Principled BSDF"]
    bsdf.inputs["Base Color"].default_value = (*color, 1)
    bsdf.inputs["Roughness"].default_value = rough
    bsdf.inputs["Metallic"].default_value = metal
    bsdf.inputs["Transmission Weight"].default_value = transmission
    if emit:
        bsdf.inputs["Emission Color"].default_value = (*emit, 1)
        bsdf.inputs["Emission Strength"].default_value = 1.0
    return m


def finish(obj, material, parent=None, loc=(0, 0, 0), bevel=0.0, smooth=False):
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    obj.data.materials.append(material)
    if bevel:
        mod = obj.modifiers.new("bevel", "BEVEL")
        mod.width, mod.segments = bevel, 4
    if smooth:
        bpy.ops.object.shade_smooth()
    if parent:
        obj.parent = parent
    obj.location = loc
    return obj


def box(name, size, material, parent=None, loc=(0, 0, 0), bevel=0.06):
    bpy.ops.mesh.primitive_cube_add(size=1, scale=size)
    obj = bpy.context.object
    obj.name = name
    return finish(obj, material, parent, loc, bevel, smooth=True)


def ball(name, size, material, parent=None, loc=(0, 0, 0)):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=1, scale=size, segments=32, ring_count=16)
    obj = bpy.context.object
    obj.name = name
    return finish(obj, material, parent, loc, smooth=True)


def cyl(name, r, depth, material, parent=None, loc=(0, 0, 0), verts=32):
    bpy.ops.mesh.primitive_cylinder_add(radius=r, depth=depth, vertices=verts)
    obj = bpy.context.object
    obj.name = name
    return finish(obj, material, parent, loc, smooth=True)


def cone(name, r1, r2, depth, material, parent=None, loc=(0, 0, 0), apex_origin=None):
    bpy.ops.mesh.primitive_cone_add(radius1=r1, radius2=r2, depth=depth, vertices=32)
    obj = bpy.context.object
    obj.name = name
    if apex_origin is not None:  # move geometry so origin sits at the cone tip (z=+depth/2 or -depth/2)
        for v in obj.data.vertices:
            v.co.z -= apex_origin * depth / 2
    return finish(obj, material, parent, loc, smooth=True)


def empty(name, parent=None, loc=(0, 0, 0)):
    obj = bpy.data.objects.new(name, None)
    scene.collection.objects.link(obj)
    obj.parent = parent
    obj.location = loc
    return obj


def key(obj, frame, **props):
    for prop, value in props.items():
        setattr(obj, prop, value)
        obj.keyframe_insert(prop, frame=frame)


def ease(a, b, t):
    t = max(0.0, min(1.0, t))
    t = t * t * (3 - 2 * t)
    return a + (b - a) * t


# ---------- materials ----------
CREAM = mat("cream", (0.86, 0.78, 0.6), 0.3)
TEAL = mat("teal", (0.02, 0.32, 0.3), 0.3)
ORANGE = mat("orange", (1.0, 0.33, 0.02), 0.35)
WHITE = mat("white", (0.95, 0.95, 0.92), 0.2)
BLACK = mat("black", (0.01, 0.01, 0.01), 0.15)
GREEN = mat("green", (0.12, 0.5, 0.06), 0.4)
BLUSH = mat("blush", (0.95, 0.42, 0.38), 0.6)
MOUTH = mat("mouth", (0.25, 0.05, 0.04), 0.5)
STEEL = mat("steel", (0.8, 0.8, 0.82), 0.2, metal=1.0)
PUDDING = mat("pudding", (0.95, 0.38, 0.6), 0.15)
WOOD = mat("woodframe", (0.45, 0.24, 0.1), 0.5)
GLASS = mat("glass", (0.9, 0.95, 1.0), 0.02, transmission=1.0)
SAND = mat("sand", (0.95, 0.42, 0.08), 0.8)
BOWL = mat("bowl", (0.95, 0.95, 0.95), 0.25)
SNAIL_BODY = mat("snailbody", (0.75, 0.82, 0.45), 0.4)
SHELL = mat("shell", (0.55, 0.28, 0.12), 0.35)
WALL = mat("wall", (0.55, 0.57, 0.6), 0.9)

table_mat = bpy.data.materials.new("table")
nodes = table_mat.node_tree.nodes
links = table_mat.node_tree.links
wave = nodes.new("ShaderNodeTexWave")
wave.inputs["Scale"].default_value = 10.0
wave.inputs["Distortion"].default_value = 1.5
ramp = nodes.new("ShaderNodeValToRGB")
ramp.color_ramp.elements[0].color = (0.33, 0.16, 0.06, 1)
ramp.color_ramp.elements[1].color = (0.55, 0.3, 0.13, 1)
links.new(wave.outputs["Fac"], ramp.inputs["Fac"])
links.new(ramp.outputs["Color"], nodes["Principled BSDF"].inputs["Base Color"])
nodes["Principled BSDF"].inputs["Roughness"].default_value = 0.45

# ---------- set ----------
bpy.ops.mesh.primitive_plane_add(size=12)
bpy.context.object.data.materials.append(table_mat)
bpy.ops.mesh.primitive_plane_add(size=14, location=(0, 2.5, 5), rotation=(math.pi / 2, 0, 0))
bpy.context.object.data.materials.append(WALL)

world = bpy.data.worlds.new("world")
scene.world = world
world.color = (0.05, 0.05, 0.06)


def light(name, kind, loc, rot, energy, size=2.0, color=(1, 1, 1)):
    data = bpy.data.lights.new(name, kind)
    data.energy = energy
    data.color = color
    if kind == "AREA":
        data.size = size
    obj = bpy.data.objects.new(name, data)
    scene.collection.objects.link(obj)
    obj.location, obj.rotation_euler = loc, rot
    return obj


light("key", "AREA", (-3, -4, 5), (math.radians(55), 0, math.radians(-35)), 900, 3, (1.0, 0.95, 0.88))
light("fill", "AREA", (4, -3, 3), (math.radians(65), 0, math.radians(50)), 300, 4, (0.85, 0.9, 1.0))
light("rim", "AREA", (0, 2, 4), (math.radians(-40), 0, 0), 400, 3)
light("window", "SUN", (0, 0, 5), (math.radians(50), math.radians(-30), 0), 1.5)

# ---------- Spoonie ----------
SP_X = -0.5
spoonie = empty("spoonie", loc=(SP_X, 0, 0))
for side in (-1, 1):
    box(f"leg{side}", (0.28, 0.34, 0.62), TEAL, spoonie, (side * 0.17, 0, 0.36))
    box(f"foot{side}", (0.3, 0.38, 0.12), CREAM, spoonie, (side * 0.17, -0.02, 0.06))
torso = box("torso", (0.66, 0.42, 0.7), TEAL, spoonie, (0, 0, 1.02))
box("bib", (0.46, 0.02, 0.5), CREAM, spoonie, (0, -0.215, 1.04), bevel=0.01)
box("patch", (0.16, 0.02, 0.16), TEAL, spoonie, (-0.08, -0.23, 1.1), bevel=0.01)
box("pocket", (0.16, 0.03, 0.12), TEAL, spoonie, (0.13, -0.235, 0.95), bevel=0.01)
spoon = empty("spoon", spoonie, (0.15, -0.24, 0.98))
cyl("spoon_handle", 0.015, 0.22, STEEL, spoon, (0, 0, 0.08), verts=12)
ball("spoon_bowl", (0.04, 0.015, 0.055), STEEL, spoon, (0, 0, 0.2))

shoulders = {}
for side in (-1, 1):
    pivot = empty(f"shoulder{side}", spoonie, (side * 0.43, 0, 1.3))
    box(f"arm{side}", (0.2, 0.24, 0.56), TEAL, pivot, (0, 0, -0.24))
    box(f"hand{side}", (0.22, 0.26, 0.16), CREAM, pivot, (0, 0, -0.56))
    shoulders[side] = pivot

head = empty("head", spoonie, (0, 0, 1.38))
box("skull", (0.82, 0.72, 0.68), CREAM, head, (0, 0, 0.36), bevel=0.12)
EYE_Y = -0.37
eyes = [
    ball("eyeL", (0.17, 0.05, 0.17), WHITE, head, (-0.17, EYE_Y, 0.46)),
    ball("eyeR", (0.1, 0.04, 0.1), WHITE, head, (0.2, EYE_Y, 0.42)),
]
pupil_l = ball("pupilL", (0.075, 0.03, 0.075), BLACK, head, (-0.15, EYE_Y - 0.04, 0.44))
pupil_r = ball("pupilR", (0.045, 0.02, 0.045), BLACK, head, (0.21, EYE_Y - 0.03, 0.41))
FACE_Y = -0.365
mouths = {
    "line": box("mouth", (0.3, 0.02, 0.035), MOUTH, head, (0.02, FACE_Y, 0.21), bevel=0.01),
    "o": ball("mouth_o", (0.07, 0.02, 0.08), MOUTH, head, (0.02, FACE_Y, 0.15)),
    "bigO": ball("mouth_bigO", (0.12, 0.02, 0.14), MOUTH, head, (0.02, FACE_Y, 0.1)),
}
for name, sign in (("smile", 1), ("sad", -1)):  # U (or upside-down U) from three bars
    m = empty(f"mouth_{name}", head, (0.02, FACE_Y, 0.19))
    box(f"{name}_mid", (0.16, 0.02, 0.035), MOUTH, m, (0, 0, -0.02 * sign), bevel=0.01)
    for side in (-1, 1):
        bar = box(f"{name}_end{side}", (0.09, 0.02, 0.035), MOUTH, m, (side * 0.11, 0, 0.005 * sign), bevel=0.01)
        bar.rotation_euler = (0, -side * sign * 0.6, 0)
    mouths[name] = m
BROW_Z = {-1: 0.665, 1: 0.565}
brows = {
    -1: box("browL", (0.2, 0.02, 0.04), MOUTH, head, (-0.17, FACE_Y, BROW_Z[-1]), bevel=0.01),
    1: box("browR", (0.14, 0.02, 0.035), MOUTH, head, (0.2, FACE_Y, BROW_Z[1]), bevel=0.01),
}
sweat = ball("sweat", (0.04, 0.03, 0.06), mat("sweat", (0.45, 0.75, 1.0), 0.05), head, (0.43, -0.2, 0.55))
box("tooth", (0.07, 0.02, 0.07), WHITE, head, (0.0, -0.37, 0.165), bevel=0.01)
ball("blushL", (0.08, 0.01, 0.05), BLUSH, head, (-0.3, -0.36, 0.28))
ball("blushR", (0.08, 0.01, 0.05), BLUSH, head, (0.3, -0.36, 0.28))
hat = empty("hat", head, (0.18, 0, 0.72))
hat.rotation_euler = (0, math.radians(-12), 0)
cyl("hat_brim", 0.17, 0.035, ORANGE, hat, (0, 0, 0.0))
cone("hat_cone", 0.12, 0.02, 0.32, ORANGE, hat, (0, 0, 0.17))
cyl("hat_stripe", 0.085, 0.06, WHITE, hat, (0, 0, 0.16))
sprout = empty("sprout", head, (-0.18, 0, 0.7))
cyl("stem", 0.02, 0.16, GREEN, sprout, (0, 0, 0.08), verts=12)
for side in (-1, 1):
    leaf = ball(f"leaf{side}", (0.1, 0.03, 0.045), GREEN, sprout, (side * 0.09, 0, 0.17))
    leaf.rotation_euler = (0, side * -0.4, 0)

# ---------- hourglass ----------
HG = (0.5, 0.15, 0.47)
hourglass = empty("hourglass", loc=HG)
for z in (-0.42, 0.42):
    cyl(f"hg_disc{z}", 0.22, 0.06, WOOD, hourglass, (0, 0, z))
for i in range(3):
    a = i * 2 * math.pi / 3
    cyl(f"hg_post{i}", 0.018, 0.8, WOOD, hourglass, (0.18 * math.cos(a), 0.18 * math.sin(a), 0), verts=12)
for z in (-0.2, 0.2):
    ball(f"bulb{z}", (0.15, 0.15, 0.2), GLASS, hourglass, (0, 0, z))

sand_top = cone("sand_top", 0.12, 0.0, 0.2, SAND, loc=(HG[0], HG[1], HG[2] + 0.02), apex_origin=1)
sand_top.rotation_euler = (math.pi, 0, 0)  # tip points down at the neck
sand_bot = cone("sand_bot", 0.13, 0.0, 0.2, SAND, loc=(HG[0], HG[1], HG[2] - 0.38), apex_origin=-1)
stream = cyl("stream", 0.012, 0.36, SAND, loc=(HG[0], HG[1], HG[2] - 0.2), verts=8)

# ---------- pudding ----------
BOWL_P = (0.05, -0.6, 0.0)
cyl("bowl", 0.22, 0.12, BOWL, loc=(BOWL_P[0], BOWL_P[1], 0.06))
pudding = ball("pudding", (0.2, 0.2, 0.14), PUDDING, loc=(BOWL_P[0], BOWL_P[1], 0.12))
ball("cherry", (0.045, 0.045, 0.045), mat("cherry", (0.7, 0.02, 0.05), 0.1), pudding, (0, 0, 0.14))

# ---------- snail ----------
snail = empty("snail", loc=(1.45, -0.1, 0))
ball("snail_body", (0.2, 0.08, 0.06), SNAIL_BODY, snail, (0, 0, 0.06))
ball("snail_head", (0.06, 0.06, 0.07), SNAIL_BODY, snail, (-0.2, 0, 0.1))
ball("shell", (0.12, 0.08, 0.12), SHELL, snail, (0.04, 0, 0.18))
bpy.ops.mesh.primitive_torus_add(major_radius=0.065, minor_radius=0.025)
ring = bpy.context.object
ring.rotation_euler = (math.pi / 2, 0, 0)
finish(ring, mat("shellring", (0.85, 0.6, 0.3), 0.4), snail, (0.04, -0.07, 0.18), smooth=True)
for side in (-1, 1):
    cyl(f"stalk{side}", 0.008, 0.1, SNAIL_BODY, snail, (-0.22, side * 0.03, 0.2), verts=8)
    ball(f"snail_eye{side}", (0.02, 0.02, 0.02), BLACK, snail, (-0.22, side * 0.03, 0.26))

# ---------- animation ----------
FLIPS = [66, 124, 164, 190]  # Spoonie flips, gaps shrink as he panics
SNAIL_FLIP, DING, BURST = 266, 290, 296
FLIP_LEN = 8

# hourglass rotation: spins 180 degrees around the camera axis on each flip
turns = 0
key(hourglass, 1, rotation_euler=(0, 0, 0))
for f in FLIPS + [SNAIL_FLIP]:
    key(hourglass, f, rotation_euler=(0, turns * math.pi, 0))
    turns += 1
    key(hourglass, f + FLIP_LEN, rotation_euler=(0, turns * math.pi, 0))

# sand: U is the amount in the upper bulb
segments = [(1, FLIPS[0], 0.55, 0.08)]
starts = [f + FLIP_LEN for f in FLIPS]
for s, e in zip(starts, FLIPS[1:] + [SNAIL_FLIP]):
    segments.append((s, e, 0.92, 0.08 if e != SNAIL_FLIP else 0.78))
segments.append((SNAIL_FLIP + FLIP_LEN, DING - 4, 0.22, 0.0))  # snail flip: sand dumps at once


def upper_amount(f):
    for s, e, a, b in segments:
        if s <= f <= e:
            return a + (b - a) * (f - s) / max(1, e - s), True
    if f > DING - 4:
        return 0.0, False
    return None, False  # mid-flip


for f in range(1, END + 1):
    u, flowing = upper_amount(f)
    if u is None:
        key(sand_top, f, scale=(0, 0, 0))
        key(sand_bot, f, scale=(0, 0, 0))
        key(stream, f, scale=(0, 0, 0))
        continue
    key(sand_top, f, scale=(max(u, 0.001) ** (1 / 3),) * 3)
    key(sand_bot, f, scale=(max(1 - u, 0.001) ** (1 / 3),) * 3)
    key(stream, f, scale=(1, 1, 1) if flowing and u > 0.01 else (0, 0, 0))

# Spoonie arm reaches and twists for each flip
arm = shoulders[1]
key(arm, 1, rotation_euler=(0, 0, 0))
key(head, 1, rotation_euler=(0, 0, 0.35))
for f in FLIPS:
    key(arm, f - 6, rotation_euler=(0, 0, 0))
    key(arm, f, rotation_euler=(0, math.radians(-80), 0))
    key(arm, f + FLIP_LEN, rotation_euler=(math.radians(25), math.radians(-80), 0))
    key(arm, f + FLIP_LEN + 6, rotation_euler=(0, 0, 0))
    # sprout trembles as an alarm just before each flip
    for i, t in enumerate(range(f - 14, f, 2)):
        key(sprout, t, rotation_euler=(0, (0.35 if i % 2 else -0.35), 0))
    key(sprout, f, rotation_euler=(0, 0, 0))

# relief: wipe brow with the other arm after the last flip
brow = shoulders[-1]
key(brow, 200, rotation_euler=(0, 0, 0))
key(brow, 210, rotation_euler=(math.radians(-150), math.radians(20), 0))
key(brow, 222, rotation_euler=(math.radians(-150), math.radians(-10), 0))
key(brow, 234, rotation_euler=(0, 0, 0))

# snail creeps in the whole time, then nudges the hourglass
key(snail, 1, location=(1.45, -0.1, 0))
key(snail, SNAIL_FLIP - 4, location=(0.78, -0.02, 0))
key(snail, SNAIL_FLIP + 2, location=(0.74, -0.02, 0))
key(snail, SNAIL_FLIP + 12, location=(0.8, -0.02, 0))

# head: watches the hourglass, snaps to the camera at the ding, stays deadpan
key(head, DING - 6, rotation_euler=(0, 0, 0.35))
key(head, DING, rotation_euler=(0, 0, 0))
key(pupil_l, 1, location=(-0.13, EYE_Y - 0.04, 0.44))
key(pupil_r, 1, location=(0.23, EYE_Y - 0.03, 0.41))
key(pupil_l, DING - 6, location=(-0.13, EYE_Y - 0.04, 0.44))
key(pupil_l, DING, location=(-0.17, EYE_Y - 0.04, 0.46))
key(pupil_r, DING - 6, location=(0.23, EYE_Y - 0.03, 0.41))
key(pupil_r, DING, location=(0.2, EYE_Y - 0.03, 0.42))

# pudding erupts: bowl contents shrink, blobs fly; some stick to Spoonie
key(pudding, BURST - 4, scale=(1, 1, 1))
key(pudding, BURST - 1, scale=(1.25, 1.25, 1.5))
key(pudding, BURST + 2, scale=(1, 1, 0.25))
key(sprout, BURST, rotation_euler=(0, 0, 0))
key(sprout, BURST + 10, rotation_euler=(math.radians(70), 0, 0))  # droops

G = -9.8 / FPS**2
targets = [
    (SP_X - 0.05, -0.38, 2.0), (SP_X + 0.15, -0.38, 1.72), (SP_X - 0.2, -0.22, 1.15),
    (SP_X + 0.1, -0.1, 2.12), (SP_X - 0.25, -0.38, 1.85), (SP_X + 0.3, -0.24, 0.9),
    (0.4, -0.85, 0.0), (0.35, -1.0, 0.0), (-0.25, -0.95, 0.0), (0.75, -0.3, 0.0),
    (-0.9, -0.6, 0.0), (0.2, -1.2, 0.0), (0.55, 0.15, 0.95), (-0.95, 0.1, 0.0),
]
EATEN = 6  # index of the table blob the snail eats at the end
blobs = []
for i, tgt in enumerate(targets):
    blob = ball(f"blob{i}", (0.07, 0.07, 0.07), PUDDING, loc=BOWL_P)
    blobs.append(blob)
    flight = 9 + (i % 4) * 2
    start = (BOWL_P[0], BOWL_P[1], 0.2)
    vel = [(tgt[k] - start[k]) / flight for k in range(2)]
    vz = (tgt[2] - start[2] - 0.5 * G * flight**2) / flight
    key(blob, 1, scale=(0, 0, 0))
    key(blob, BURST - 1, scale=(0, 0, 0), location=start)
    for t in range(flight + 1):
        loc = (start[0] + vel[0] * t, start[1] + vel[1] * t, start[2] + vz * t + 0.5 * G * t * t)
        key(blob, BURST + t, location=loc, scale=(0.9, 0.9, 1.2) if t < flight else (1.5, 1.5, 0.5))
    key(blob, BURST + flight + 3, scale=(1.3, 1.3, 0.6))

# the snail slides to a pudding blob and eats it
key(snail, 330, location=(0.8, -0.02, 0))
key(snail, 380, location=(0.62, -0.85, 0))
key(blobs[EATEN], 380, scale=(1.3, 1.3, 0.6))
key(blobs[EATEN], 420, scale=(0, 0, 0))

# ---------- facial expressions (snap like swappable 2D faces) ----------
# name: mouth, (browL rot, browR rot), (browL lift, browR lift), pupil scale, eye scale, sweat
EXPRESSIONS = {
    "neutral": ("line", (0, 0), (0, 0), 1.0, 1.0, False),
    "worried": ("o", (-0.35, 0.35), (0.02, 0.02), 0.8, 1.0, False),
    "panic": ("bigO", (-0.45, 0.45), (0.04, 0.04), 0.55, 1.1, True),
    "relief": ("smile", (0, 0), (0.01, 0.01), 1.0, 1.0, True),
    "smug": ("smile", (0.25, 0), (-0.02, 0.06), 1.0, 1.0, False),
    "shock": ("bigO", (0, 0), (0.08, 0.08), 0.4, 1.25, False),
    "deadpan": ("line", (0, 0), (-0.01, -0.01), 1.0, 1.0, False),
    "sad": ("sad", (-0.35, 0.35), (0.02, 0.02), 1.0, 1.0, False),
}
FACE_TIMELINE = [(1, "neutral"), (46, "worried"), (62, "panic"), (200, "relief"), (238, "smug"),
                 (262, "shock"), (300, "deadpan"), (350, "sad")]

def set_face(frame, name):
    mouth, rot, lift, pupil, eye, sweaty = EXPRESSIONS[name]
    for mname, obj in mouths.items():
        key(obj, frame, scale=(1, 1, 1) if mname == mouth else (0, 0, 0))
    for i, side in enumerate((-1, 1)):
        key(brows[side], frame, rotation_euler=(0, rot[i], 0),
            location=(brows[side].location.x, FACE_Y, BROW_Z[side] + lift[i]))
    for obj in (pupil_l, pupil_r):
        key(obj, frame, scale=(pupil, 1, pupil))  # keep depth so pupils stay in front of the eye
    for obj in eyes:
        key(obj, frame, scale=(eye, 1, eye))
    key(sweat, frame, scale=(1, 1, 1) if sweaty else (0, 0, 0))


# hold the previous face until one frame before the next, so faces snap instead of morphing
for (frame, name), (prev_frame, prev_name) in zip(FACE_TIMELINE, [(None, None)] + FACE_TIMELINE):
    if prev_name:
        set_face(frame - 1, prev_name)
    set_face(frame, name)

# ---------- camera ----------
cam_data = bpy.data.cameras.new("cam")
cam_data.lens = 50
cam_data.sensor_fit = "VERTICAL"
cam_data.sensor_height = 36
cam = bpy.data.objects.new("cam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
cam.rotation_euler = (math.radians(86), 0, 0)
key(cam, 1, location=(0.1, -6.6, 1.45))
key(cam, 310, location=(0.1, -6.6, 1.45))
key(cam, 360, location=(-0.1, -4.8, 1.55))  # push in on the deadpan face

# ---------- render ----------
r = scene.render
r.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
scene.cycles.max_bounces = 6
r.resolution_x, r.resolution_y = RES, RES * 16 // 9
r.film_transparent = False
r.image_settings.file_format = "PNG"
scene.view_settings.view_transform = "AgX"
scene.view_settings.look = "AgX - Punchy"
r.use_persistent_data = True

if FRAME:
    scene.frame_set(FRAME)
    r.filepath = f"{OUT}/test_{FRAME:04d}.png"
    bpy.ops.render.render(write_still=True)
else:
    r.filepath = f"{OUT}/f_"
    scene.frame_step = STEP
    bpy.ops.render.render(animation=True)
