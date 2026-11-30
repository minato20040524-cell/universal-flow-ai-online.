"""Spoonie ep02 "Teh Panas": Spoonie, toy-sized, in the real Pexels plate (tea mug on a garden table).

Renders RGBA frames (Spoonie + his shadows only) to composite over the plate with assemble.sh.
Run: python scene.py OUT_DIR [--frame N] [--res 720] [--samples 24] [--check]
--check shows the mug proxy in red so its alignment with the real mug can be verified.
Units are centimetres; the camera comes from camera_fit.py.
"""
import math
import os
import sys
import bpy
from mathutils import Matrix, Vector

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import rig  # noqa: E402
from rig import Track, EASES, key, wobble, add, mul  # noqa: E402

args = sys.argv[1:]
OUT = args[0]
FRAME = int(args[args.index("--frame") + 1]) if "--frame" in args else None
RES = int(args[args.index("--res") + 1]) if "--res" in args else 720
SAMPLES = int(args[args.index("--samples") + 1]) if "--samples" in args else 24
CHECK = "--check" in args

FPS, END = 24, 480
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.frame_start, scene.frame_end = 1, END
scene.render.fps = FPS

# ---------- camera from camera_fit.py (plate is 1080x1920) ----------
FIT = dict(focal_px=2337.98, dist_cm=30.98, height_cm=16.67, pitch_rad=-0.27697, yaw_rad=-0.01841,
           roll_rad=0.000535, lateral_cm=-1.319, mug_top_r_cm=4.508, mug_base_r_cm=2.5)
MUG_H = 10.0


def fit_rotation(pitch, yaw, roll):  # same convention as camera_fit.rot: rows = camera right/forward/up
    cy, sy = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)
    cr, sr = math.cos(roll), math.sin(roll)
    rz = Matrix(((cy, -sy, 0), (sy, cy, 0), (0, 0, 1)))
    rx = Matrix(((1, 0, 0), (0, cp, sp), (0, -sp, cp)))
    ry = Matrix(((cr, 0, sr), (0, 1, 0), (-sr, 0, cr)))
    return ry @ rx @ rz.transposed()


R = fit_rotation(FIT["pitch_rad"], FIT["yaw_rad"], FIT["roll_rad"])
right, forward, up = Vector(R[0]), Vector(R[1]), Vector(R[2])
cam_data = bpy.data.cameras.new("cam")
cam_data.sensor_fit = "VERTICAL"
cam_data.sensor_height = 36
cam_data.lens = FIT["focal_px"] * 36 / 1920
cam_data.clip_start = 0.5
cam = bpy.data.objects.new("cam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
cam.matrix_world = Matrix.Translation(Vector((FIT["lateral_cm"], -FIT["dist_cm"], FIT["height_cm"]))) @ \
    Matrix((right, up, -forward)).transposed().to_4x4()

# ---------- the real world: table and mug proxies catch shadows and hide what is behind them ----------
table_mat = rig.mat("table_bounce", (0.5, 0.16, 0.07), 0.45)
bpy.ops.mesh.primitive_plane_add(size=200)
table = bpy.context.object
table.data.materials.append(table_mat)
table.is_shadow_catcher = True
bpy.ops.mesh.primitive_cone_add(radius1=FIT["mug_base_r_cm"], radius2=FIT["mug_top_r_cm"], depth=MUG_H,
                                vertices=64, location=(0, 0, MUG_H / 2))
mug = bpy.context.object
bpy.ops.object.shade_smooth()
if CHECK:
    check = rig.mat("check", (1, 0, 0), 1.0)
    check.node_tree.nodes["Principled BSDF"].inputs["Emission Color"].default_value = (1, 0, 0, 1)
    check.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 1.0
    mug.data.materials.append(check)
else:
    mug.data.materials.append(rig.mat("mug_bounce", (0.9, 0.75, 0.7), 0.3))
    mug.is_shadow_catcher = True
    mug.visible_shadow = False  # the plate already has the real mug shadow

# ---------- light matched to the plate: low sun behind-right, warm bounce ----------
SUN_AZIMUTH, SUN_ELEV = math.radians(35), math.radians(22)  # azimuth from +y (away from camera) toward +x
sun_dir = Vector((math.sin(SUN_AZIMUTH) * math.cos(SUN_ELEV), math.cos(SUN_AZIMUTH) * math.cos(SUN_ELEV),
                  math.sin(SUN_ELEV)))
sun_data = bpy.data.lights.new("sun", "SUN")
sun_data.energy = 4.0
sun_data.color = (1.0, 0.8, 0.58)
sun_data.angle = math.radians(1.5)
sun = bpy.data.objects.new("sun", sun_data)
scene.collection.objects.link(sun)
sun.rotation_euler = (-sun_dir).to_track_quat("-Z", "Y").to_euler()
world = bpy.data.worlds.new("world")
scene.world = world
world.use_nodes = True
bg = world.node_tree.nodes["Background"]
bg.inputs["Color"].default_value = (0.62, 0.62, 0.45, 1)  # bright hazy sky and lawn
bg.inputs["Strength"].default_value = 0.9

# ---------- Spoonie, about 6 cm tall ----------
sp = rig.build_spoonie(scene)
SCALE = 2.5
sp["root"].scale = (SCALE,) * 3

START, SPOT_A, SPOT_B = (7.6, -1.1, 0), (5.3, -1.2, 0), (4.15, -1.0, 0)  # right of the mug, same depth
FACING = -1.35  # body yaw: mug in front (-x), face turned a little toward the camera
WALK = -math.pi / 2  # heading while walking toward -x

root_loc = Track(START)
heading = Track(WALK)
walking = []  # (start, end) frames with a walk cycle

root_loc.add(40, START).add(110, SPOT_A, "linear")
walking.append((40, 110))
heading.add(108, WALK).add(118, FACING, "back")
# two jumps toward the rim
squash = Track((1, 1, 1))
hops = [(200, 222, 2.2), (238, 262, 3.0)]  # takeoff, land, height cm: never reaches the rim
for take, land, height in hops:
    mid = (take + land) / 2
    root_loc.add(take, SPOT_A).add(mid, add(SPOT_A, (0, 0, height)), "out").add(land, SPOT_A, "in")
    squash.add(take - 8, (1, 1, 1)).add(take - 1, (1.12, 1.12, 0.8), "out").add(take + 2, (0.9, 0.9, 1.18), "out")
    squash.add(land - 1, (0.96, 0.96, 1.06)).add(land + 2, (1.15, 1.15, 0.82), "out").add(land + 10, (1, 1, 1), "back")
# walk to the mug, touch it: hot! recoil hop back
root_loc.add(285, SPOT_A).add(310, SPOT_B, "smooth")
walking.append((285, 310))
heading.add(282, FACING).add(288, FACING - 0.5).add(306, FACING - 0.5).add(312, FACING, "back")
BETWEEN = tuple(a * 0.6 + b * 0.4 for a, b in zip(SPOT_A, SPOT_B))
root_loc.add(318, SPOT_B).add(324, add(BETWEEN, (0, 0, 3.0)), "out")
root_loc.add(332, SPOT_A, "in")
squash.add(316, (1, 1, 1)).add(318, (0.9, 0.9, 1.15), "out").add(332, (0.97, 0.97, 1.05)).add(334, (1.15, 1.15, 0.82), "out").add(344, (1, 1, 1), "back")
# blow on the mug three times, then try again: still hot
lean = Track((0, 0, 0))
for i, f in enumerate((362, 376, 390)):
    lean.add(f - 6, (0.12, 0, 0)).add(f, (-0.22, 0, 0), "out").add(f + 8, (0.05, 0, 0))
lean.add(404, (0, 0, 0))
root_loc.add(404, SPOT_A).add(414, SPOT_B, "smooth")
walking.append((404, 414))
root_loc.add(418, SPOT_B).add(423, add(SPOT_B, (0.6, -0.2, 2.0)), "out").add(430, add(SPOT_B, (0.9, -0.3, 0)), "in")
squash.add(416, (1, 1, 1)).add(418, (0.9, 0.9, 1.15), "out").add(430, (0.97, 0.97, 1.05)).add(432, (1.15, 1.15, 0.82), "out").add(442, (1, 1, 1), "back")
heading.add(436, FACING).add(446, -0.15, "back")  # turns to the camera for the deadpan stare

FACE_TIMELINE = [(1, "neutral"), (122, "shock"), (170, "relief"), (196, "worried"), (240, "panic"),
                 (266, "worried"), (278, "smug"), (319, "shock"), (330, "panic"), (356, "shock"),
                 (404, "smug"), (417, "shock"), (440, "deadpan"), (462, "sad")]


def face_at(f):
    return [n for s, n in FACE_TIMELINE if s <= f][-1]


head_rot = Track((0, 0, 0))
(head_rot.add(112, (0, 0, 0)).add(124, (-0.55, 0, 0.15), "back")  # looks up at the giant mug
 .add(150, (-0.5, 0, 0.12)).add(154, (-0.38, 0, 0.12)).add(158, (-0.52, 0, 0.12))  # sniff sniff
 .add(162, (-0.38, 0, 0.12)).add(166, (-0.52, 0, 0.12)).add(172, (-0.4, 0.1, 0.15), "back")
 .add(196, (-0.6, 0, 0.1)).add(262, (-0.6, 0, 0.1)).add(270, (0, 0, 0.3), "back")  # frustrated look at camera
 .add(280, (0, -0.12, 0.25), "back").add(310, (-0.2, 0, 0.1)).add(318, (-0.2, 0, 0.1))
 .add(321, (0.1, 0, 0.5), "out").add(350, (0.05, 0, 0.4)).add(358, (-0.15, 0, 0.1))
 .add(404, (-0.15, 0, 0.1)).add(418, (-0.2, 0, 0.1)).add(421, (0.1, 0, 0.45), "out")
 .add(440, (0.05, 0, 0.2)).add(448, (0, 0, 0), "back").add(462, (0, 0, 0)).add(472, (0.14, 0.05, 0)))

LOOK = {"cam": (0, 0), "mug": (-0.6, 0.2), "rim": (-0.3, 0.9), "hand": (0.3, -0.6), "ahead": (-0.9, 0)}
look = Track(LOOK["ahead"])
for f, target in [(112, "mug"), (122, "rim"), (266, "cam"), (282, "mug"), (321, "hand"), (350, "mug"),
                  (404, "mug"), (421, "hand"), (440, "cam")]:
    look.add(f - 3, look.at(f - 3)).add(f, LOOK[target], "out")
BLINKS = [70, 140, 228, 300, 400, 452]

REST = {1: (0, -0.08, 0), -1: (0, 0.08, 0)}
arm = {side: Track(REST[side]) for side in (-1, 1)}
for take, land, _ in hops:  # reach up while jumping
    for side in (-1, 1):
        arm[side].add(take - 4, (0.3, REST[side][1], 0)).add(take + 4, (-2.9, -side * 0.2, 0), "out")
        arm[side].add(land - 2, (-2.6, -side * 0.15, 0)).add(land + 8, REST[side], "back")
for side in (-1, 1):  # touch the mug, recoil and shake hands
    for touch in (312, 414):
        arm[side].add(touch - 6, REST[side]).add(touch, (-1.45, -side * 0.15, 0), "out").add(touch + 5, (-1.5, -side * 0.15, 0))
        arm[side].add(touch + 7, (-2.8, side * 0.6, 0), "out")
    for i, f in enumerate(range(326, 352, 4)):
        arm[side].add(f, (-1.0 + (0.6 if i % 2 else -0.6), side * 0.9, 0))
    arm[side].add(356, REST[side], "back").add(428, (-2.6, side * 0.5, 0)).add(440, REST[side], "back")
    arm[side].add(462, REST[side]).add(472, (-0.15, REST[side][1] * 2, 0))

# steam puffs from the hot mug where his hands touched, and his blown air
puff_mat = rig.mat("puff", (1, 1, 1), 0.5, alpha=0.25)
puffs = []
for i in range(8):
    p = rig.ball(f"puff{i}", (0.5, 0.5, 0.5), puff_mat)
    puffs.append(p)


def puff_state(i, f):
    """Steam at the two touches (5 puffs each) and air at the three blows (3 puffs)."""
    if i < 5:
        hands = add(SPOT_B, (-0.6, -0.4 + 0.1 * i, 3.4 + 0.3 * i))  # just outside the mug wall
        events = [(319 + i * 2, hands), (417 + i * 2, hands)]
        for start, origin in events:
            t = f - start
            if 0 <= t < 30:
                s = 0.4 + t / 30 * 1.4
                return add(origin, (0.06 * t, -0.01 * t, 0.1 * t)), s * (1 - t / 30) ** 0.5
        return (0, 0, -50), 0.0
    blow = (362, 376, 390)[i - 5]
    t = f - blow
    mouth = add(SPOT_A, (-0.8, -0.1, 4.6))
    if 0 <= t < 14:
        return add(mouth, (-0.12 * t, 0.02 * t, 0.02 * t)), 0.3 + t * 0.06
    return (0, 0, -50), 0.0


def walk_phase(f):
    for s, e in walking:
        if s <= f <= e:
            return (f - s) * 2 * math.pi / 14, min(1, (f - s) / 4, (e - f) / 4)
    return 0.0, 0.0


# ---------- bake per frame ----------
for f in range(1, END + 1):
    phase, amount = walk_phase(f)
    step_bob = abs(math.sin(phase)) * 0.35 * amount
    loc = add(root_loc.at(f), (0, 0, step_bob))
    key(sp["root"], f, location=loc, rotation_euler=add((0, 0, heading.at(f)), lean.at(f)))
    breath = 1 + 0.012 * math.sin(f * 2 * math.pi / 50)
    key(sp["bob"], f, scale=mul(squash.at(f), (1, 1, breath)),
        rotation_euler=(0, 0.06 * math.sin(phase) * amount, 0))
    for side in (-1, 1):
        key(sp["legs"][side], f, rotation_euler=(0.55 * math.sin(phase + (0 if side > 0 else math.pi)) * amount, 0, 0))
        swing = (-0.45 * math.sin(phase + (math.pi if side > 0 else 0)) * amount, 0, 0)
        sway = (0.03 * wobble(f, 0.08, side * 3), 0, 0)
        key(sp["shoulder"][side], f, rotation_euler=add(add(arm[side].at(f), swing), sway))
    name = face_at(f)
    blink = 1.0
    for b in BLINKS:
        if 0 <= f - b < 4:
            blink = (1.0, 0.15, 0.15, 0.6)[f - b]
    rig.pose_face(sp, f, name, look=look.at(f), blink=blink)
    jitter = (0.04 * wobble(f, 1.7), 0, 0.03 * wobble(f, 1.3, 2)) if name == "panic" else (0, 0, 0)
    key(sp["head"], f, rotation_euler=add(head_rot.at(f), jitter))
    amp = {"worried": 0.25, "panic": 0.45, "shock": 0.35}.get(name, 0.05)
    droop = EASES["out"](min(1, max(0, (f - 462) / 12))) * 1.0
    key(sp["sprout"], f, rotation_euler=(droop, amp * wobble(f, 2.4 if amp > 0.1 else 0.15), 0.1 * wobble(f, 0.1)))
    for i, p in enumerate(puffs):
        pos, s = puff_state(i, f)
        key(p, f, location=pos, scale=(s, s, s))

# ---------- render ----------
r = scene.render
r.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
scene.cycles.max_bounces = 6
r.film_transparent = True
r.use_motion_blur = True
r.motion_blur_shutter = 0.5
r.resolution_x, r.resolution_y = RES, RES * 16 // 9
# only the right part of the frame ever holds Spoonie and his shadow; the rest stays transparent
r.use_border, r.use_crop_to_border = True, False
r.border_min_x, r.border_max_x, r.border_min_y, r.border_max_y = 0.3, 1.0, 0.05, 0.78
r.image_settings.file_format = "PNG"
r.image_settings.color_mode = "RGBA"
scene.view_settings.view_transform = "Standard"  # display-referred, to sit on the plate's sRGB pixels
r.use_persistent_data = False
r.use_overwrite = False  # re-running resumes an interrupted render

if FRAME:
    scene.frame_set(FRAME)
    r.filepath = f"{OUT}/test_{FRAME:04d}.png"
    bpy.ops.render.render(write_still=True)
else:
    r.filepath = f"{OUT}/f_"
    bpy.ops.render.render(animation=True)
