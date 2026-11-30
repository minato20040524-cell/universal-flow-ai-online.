"""Spoonie ep03 "Wait For Me!": a 16 cm Spoonie chases a retreating real camera down a park path.

The plate is Pexels 38867809 played in reverse; cams.json comes from track.py (one solved camera per
frame). Renders RGBA frames (Spoonie + soft contact shadow) for assemble.sh. The render border follows
Spoonie each frame, so only the pixels around him are traced.
Run: python scene.py CAMS_JSON OUT_DIR [--frame N] [--samples 24]
Units are metres.
"""
import json
import math
import os
import sys
import bpy
from bpy_extras.object_utils import world_to_camera_view
from mathutils import Matrix, Vector

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import rig  # noqa: E402
from rig import Track, EASES, key, wobble, add, mul  # noqa: E402

args = sys.argv[1:]
CAMS, OUT = args[0], args[1]
FRAME = int(args[args.index("--frame") + 1]) if "--frame" in args else None
SAMPLES = int(args[args.index("--samples") + 1]) if "--samples" in args else 24

data = json.load(open(CAMS))
cams = data["cams"]
FPS = 30
# beats, timed to the user's narration (voice.wav, 11.4 s); frame = 30*t + 1
# 0.1 "Spoonie has one rule..." 1.8 "never get left behind." 3.3 "Tiny legs." 4.3 "Big dreams."
# 5.2 "Cardio..." 6.2 "was never his thing." 7.6 "So he found a shortcut." 9.1 "Never." 10.0 "Left." 10.9 "Behind."
TIRED, STOP, SPRINT, LEAP, HIT = 157, 205, 245, 274, 302
PLATE_END = HIT  # the camera "stops" when he lands on it: plate freezes from here
FC_START, FC_END = 61, 121  # face-cam insert panel, 2-4 s
END = 360  # 12 s, then the Short loops back to the opening sprint

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.frame_start, scene.frame_end = 1, END
scene.render.fps = FPS


def cam_frame(f):
    """World position and right/down/forward axes of the solved camera at frame f."""
    c = cams[min(f, PLATE_END) - 1]
    R = Matrix(c["R"])
    return Vector(c["C"]), Vector(R[0]), Vector(R[1]), Vector(R[2])


# ---------- camera ----------
F = data["K"][0][0]
cam_data = bpy.data.cameras.new("cam")
cam_data.sensor_fit = "VERTICAL"
cam_data.sensor_height = 36
cam_data.lens = F * 36 / data["height"]
cam_data.clip_start = 0.005
cam = bpy.data.objects.new("cam", cam_data)
scene.collection.objects.link(cam)
scene.camera = cam
for f in range(1, END + 1):
    C, right, down, fwd = cam_frame(f)
    cam.matrix_world = Matrix.Translation(C) @ Matrix((right, -down, -fwd)).transposed().to_4x4()
    cam.keyframe_insert("location", frame=f)
    cam.keyframe_insert("rotation_euler", frame=f)

# ---------- ground and overcast light ----------
bpy.ops.mesh.primitive_plane_add(size=80, location=(0, -4, 0))
ground = bpy.context.object
ground.data.materials.append(rig.mat("asphalt_bounce", (0.42, 0.42, 0.4), 0.9))
ground.is_shadow_catcher = True
world = bpy.data.worlds.new("world")
scene.world = world
world.use_nodes = True
# environment = the plate itself wrapped around him, so his glossy vinyl reflects the real trees, sky and path
env = world.node_tree.nodes.new("ShaderNodeTexEnvironment")
env.image = bpy.data.images.load(os.path.join(os.path.dirname(os.path.abspath(CAMS)), "plate", "p_0150.jpg"))
# only reflections see the plate; diffuse light stays the neutral overcast grey (else he turns olive green)
wn, wl = world.node_tree.nodes, world.node_tree.links
path = wn.new("ShaderNodeLightPath")
wmix = wn.new("ShaderNodeMix")
wmix.data_type = "RGBA"
wl.new(path.outputs["Is Glossy Ray"], wmix.inputs["Factor"])
[s for s in wmix.inputs if s.type == "RGBA"][0].default_value = (0.78, 0.82, 0.86, 1)
wl.new(env.outputs["Color"], [s for s in wmix.inputs if s.type == "RGBA"][1])
wl.new(wmix.outputs[2], wn["Background"].inputs["Color"])
wn["Background"].inputs["Strength"].default_value = 1.1
sky = bpy.data.lights.new("sky_soft", "AREA")
sky.energy, sky.size, sky.color = 60, 8, (0.95, 0.97, 1.0)
sky_obj = bpy.data.objects.new("sky_soft", sky)
scene.collection.objects.link(sky_obj)
sky_obj.location = (0, -2, 6)

# ---------- Spoonie, toy-sized (16 cm: at 10 cm he was a speck on a phone screen) ----------
TALL = 0.16
K_SIZE = TALL / 0.10  # the motion below was tuned for a 10 cm Spoonie
SCALE = TALL / 2.4
sp = rig.build_spoonie(scene, real=True, unit=SCALE)
sp["root"].scale = (SCALE,) * 3
HEAD_UP = 1.74 * SCALE  # head centre above the feet

# distance from the camera's ground point along its view direction; he is already sprinting in frame 1 (hook)
dist = Track(1.35).add(60, 1.65).add(TIRED, 2.2, "linear")  # close and big in frame 1, then falls behind


def ground_basis(f):
    C, right, down, fwd = cam_frame(f)
    g_fwd = Vector((fwd.x, fwd.y, 0)).normalized()
    g_right = Vector((right.x, right.y, 0)).normalized()
    return Vector((C.x, C.y, 0)), g_fwd, g_right


# world positions: tied to the camera while he keeps up, fixed once he stops
positions = {}
for f in range(1, LEAP + 1):
    G, g_fwd, g_right = ground_basis(f)
    if f <= TIRED:
        p = G + g_fwd * dist.at(f) + g_right * (0.05 + 0.04 * math.sin(f * 0.05))
    elif f <= STOP:
        t = (f - TIRED) / (STOP - TIRED)
        prev = positions[f - 1]
        speed = 0.8 * (1 - EASES["in"](t))  # slows down from the camera's walking speed
        step = (G - prev)
        step.z = 0
        p = prev + step.normalized() * speed / FPS
    elif f < SPRINT:
        p = positions[f - 1]  # stopped, panting
    else:
        prev = positions[f - 1]
        step = (G - prev)
        step.z = 0
        p = prev + step.normalized() * 1.6 / FPS  # run-up sprint
    positions[f] = Vector(p)

# leap: parabola from the take-off point to just in front of the lens
P0 = positions[LEAP]
C_hit, right_hit, down_hit, fwd_hit = cam_frame(HIT)
LENS = C_hit + fwd_hit * 0.06 * K_SIZE  # head centre lands here
for f in range(LEAP + 1, END + 1):
    if f <= HIT:
        t = (f - LEAP) / (HIT - LEAP)
        target = LENS - Vector((0, 0, HEAD_UP))  # root so that the head meets the lens
        p = P0.lerp(target, EASES["in"](t)) + Vector((0, 0, 0.45 * math.sin(math.pi * t) * (1 - t)))
    else:
        slide = EASES["in"](min(1, (f - HIT) / (END - HIT))) * 0.025 * K_SIZE
        p = LENS - Vector((0, 0, HEAD_UP)) + down_hit * slide
    positions[f] = Vector(p)

# ---------- performance ----------
FACE_TIMELINE = [(1, "panic"), (54, "shock"), (68, "panic"), (101, "smug"), (TIRED, "worried"),
                 (186, "panic"), (STOP + 8, "deadpan"), (227, "smug"), (LEAP, "shock"),
                 (HIT, "deadpan"), (326, "smug")]


def face_at(f):
    return [n for s, n in FACE_TIMELINE if s <= f][-1]


def ground_speed(f):
    if f <= 1 or f > LEAP:
        return 0.0
    d = positions[f] - positions[f - 1]
    d.z = 0
    return d.length * FPS


phase = 0.0
STUMBLE = 186  # "was never his thing": tired legs catch the ground, he nearly face-plants
steps, smooth_speed, prev_speed, last_contact = [], 0.0, 0.0, 0
BLINKS = [40, 140, 220, 262, HIT + 12]
REST = {1: (0, -0.08, 0), -1: (0, 0.08, 0)}
for f in range(1, END + 1):
    pos = positions[f]
    C, right, down, fwd = cam_frame(f)
    to_cam = Vector((C.x - pos.x, C.y - pos.y, 0))
    yaw = math.atan2(to_cam.x, -to_cam.y)  # front (-y) faces the camera
    speed = ground_speed(f)
    running = speed > 0.05
    stride = 0.09 * K_SIZE  # metres per full leg cycle at a sprint
    phase += 2 * math.pi * speed / stride / FPS
    amt = min(1.0, speed / 0.5)
    smooth_speed = 0.8 * smooth_speed + 0.2 * speed
    accel = (smooth_speed - prev_speed) * FPS  # m/s^2: drives lean and head lag
    prev_speed = smooth_speed
    contact = running and int(phase / math.pi) != last_contact  # a foot hits the ground
    if contact:
        last_contact = int(phase / math.pi)
        steps.append(f)
    name = face_at(f)

    flying = LEAP < f <= HIT
    on_lens = f > HIT
    lean = (0.28 * amt if running else 0.0) + max(-0.3, min(0.3, 0.12 * accel))  # brakes lean back
    trip = 0.0
    if 0 <= f - STUMBLE < 16:
        trip = math.sin(math.pi * (f - STUMBLE) / 16) * math.exp(-(f - STUMBLE) / 10)
        lean += 0.55 * trip
    pant = 0.0
    if STOP < f < SPRINT:  # panting: shoulders heave
        pant = 0.06 * abs(math.sin(f * 0.45))
    tilt_back = 0.0
    if on_lens:
        # face squashed on the glass, looking straight down the lens
        look = -fwd_hit
        yaw = math.atan2(look.x, -look.y)
        tilt_back = math.atan2(-fwd_hit.z, math.hypot(fwd_hit.x, fwd_hit.y))
    bounce = abs(math.sin(phase)) * 0.006 * K_SIZE * amt
    key(sp["root"], f, location=pos + Vector((0, 0, bounce)), rotation_euler=(lean - tilt_back, 0, yaw))

    squash = (1, 1, 1 + pant * 0.3)
    if contact and not (flying or on_lens):
        squash = (1.05, 1.05, 0.92)  # weight lands on the foot
    if f in range(HIT, HIT + 4):
        squash = (1.25, 0.45, 1.25)  # splat on the glass
    elif on_lens:
        squash = (1.12, 0.6, 1.12)
    elif flying:
        squash = (0.92, 0.92, 1.12)
    elif LEAP - 4 <= f <= LEAP:
        squash = (1.12, 1.12, 0.8)  # crouch before the jump
    key(sp["bob"], f, scale=squash, rotation_euler=(0, 0.08 * math.sin(phase) * amt, 0))

    for side in (-1, 1):
        swing = math.sin(phase + (0 if side > 0 else math.pi))
        key(sp["legs"][side], f, rotation_euler=(0.9 * swing * amt if not flying else -0.6, 0, 0))
        if trip > 0.05:
            arm = (-2.2 * trip - 0.4, -side * 1.2 * trip, 0)  # arms fling out to catch his balance
        elif flying or on_lens:
            arm = (-2.6, -side * 0.9, 0)  # arms spread like a flying squirrel
        elif running:
            arm = (-0.9 * swing * amt - 0.2, REST[side][1], 0)
        else:
            arm = add(REST[side], (pant * 2, 0, 0))
        key(sp["shoulder"][side], f, rotation_euler=add(arm, (0.03 * wobble(f, 0.08, side * 3), 0, 0)))

    blink = 1.0
    for b in BLINKS:
        if 0 <= f - b < 4:
            blink = (1.0, 0.15, 0.15, 0.6)[f - b]
    rig.pose_face(sp, f, name, look=(0, 0.1), blink=blink)
    jitter = (0.04 * wobble(f, 1.7), 0, 0.03 * wobble(f, 1.3, 2)) if name == "panic" else (0, 0, 0)
    head_lag = -max(-0.25, min(0.25, 0.1 * accel))  # head trails the body's speed changes
    droop = 0.0
    if TIRED < f < SPRINT:  # head hangs and nods with each breath
        droop = 0.18 * min(1, (f - TIRED) / 20) + (0.08 * math.sin(f * 0.45) if f > STOP else 0)
    key(sp["head"], f, rotation_euler=add((0.15 * amt + head_lag + droop - 0.3 * trip, 0, 0), jitter))
    amp = {"worried": 0.25, "panic": 0.45, "shock": 0.35}.get(name, 0.05)
    key(sp["sprout"], f, rotation_euler=(0.5 * amt, amp * wobble(f, 2.4 if amp > 0.1 else 0.15), 0))

# events for assemble.sh: footfalls sync the step SFX
os.makedirs(OUT, exist_ok=True)
json.dump({"steps": steps, "stumble": STUMBLE, "stop": STOP, "sprint": SPRINT, "leap": LEAP, "hit": HIT,
           "end": END}, open(os.path.join(OUT, "events.json"), "w"))

# overcast key light stays over his shoulder wherever he is, so the contact shadow never swings around
for f in range(1, END + 1):
    sky_obj.location = positions[f] + Vector((0.4, 0.6, 6))
    sky_obj.keyframe_insert("location", frame=f)

# ---------- render border follows Spoonie ----------
r = scene.render


def follow_spoonie(scn, *_):
    f = scn.frame_current
    pos = positions[min(max(f, 1), END)]
    e = 0.12 * K_SIZE
    pts = [pos + Vector((dx, dy, dz)) for dx in (-e, e) for dy in (-e, e) for dz in (0, 1.3 * TALL)]
    co = [world_to_camera_view(scn, cam, p) for p in pts]
    xs = [c.x for c in co if c.z > 0]
    ys = [c.y for c in co if c.z > 0]
    if not xs:
        r.border_min_x, r.border_max_x, r.border_min_y, r.border_max_y = 0, 0.01, 0, 0.01
        return
    pad = 0.04
    r.border_min_x, r.border_max_x = max(0, min(xs) - pad), min(1, max(xs) + pad)
    r.border_min_y, r.border_max_y = max(0, min(ys) - pad), min(1, max(ys) + pad)


bpy.app.handlers.frame_change_pre.append(follow_spoonie)

r.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
scene.cycles.max_bounces = 6
r.film_transparent = True
r.use_motion_blur = True
r.motion_blur_shutter = 0.5
r.resolution_x, r.resolution_y = data["width"], data["height"]
r.use_border, r.use_crop_to_border = True, False
r.image_settings.file_format = "PNG"
r.image_settings.color_mode = "RGBA"
scene.view_settings.view_transform = "Standard"
r.use_persistent_data = False
r.use_overwrite = False

if "--facecam" in args:
    # ep03 insert panel (2-4 s): a tiny camera runs just ahead of him, low and close, with handheld wobble
    fc_data = bpy.data.cameras.new("facecam")
    fc_data.lens, fc_data.clip_start = 20, 0.002
    fc = bpy.data.objects.new("facecam", fc_data)
    scene.collection.objects.link(fc)
    head = Vector((0, 0, 0.72 * TALL))
    for f in range(FC_START - 2, FC_END + 3):
        pos = positions[f]
        C = cam_frame(f)[0]
        ahead = Vector((C.x - pos.x, C.y - pos.y, 0)).normalized()
        side = Vector((ahead.y, -ahead.x, 0))
        wob = Vector((0.003 * math.sin(f * 0.9), 0, 0.003 * math.sin(f * 1.3 + 1)))
        fc.location = pos + head + 0.13 * ahead + 0.035 * side + Vector((0, 0, -0.01)) + wob
        look = (pos + head - Vector((0, 0, 0.025))) - fc.location
        fc.rotation_euler = look.to_track_quat("-Z", "Y").to_euler()
        fc.rotation_euler.rotate_axis("Z", 0.04 * math.sin(f * 0.7))  # roll
        fc.keyframe_insert("location", frame=f)
        fc.keyframe_insert("rotation_euler", frame=f)
    scene.camera = fc
    bpy.app.handlers.frame_change_pre.remove(follow_spoonie)
    r.use_border, r.use_motion_blur = False, False
    r.resolution_x = r.resolution_y = 640
    for f in range(FC_START, FC_END + 1):
        path = f"{OUT}/fc_{f:04d}.png"
        if os.path.exists(path):
            continue
        scene.frame_set(f)
        r.filepath = path
        bpy.ops.render.render(write_still=True)
elif FRAME:
    scene.frame_set(FRAME)
    follow_spoonie(scene)
    r.filepath = f"{OUT}/test_{FRAME:04d}.png"
    bpy.ops.render.render(write_still=True)
else:
    # one still per frame: an animation render ignores border changes made by the handler
    for f in range(1, END + 1):
        path = f"{OUT}/f_{f:04d}.png"
        if os.path.exists(path):
            continue  # resumable
        scene.frame_set(f)
        follow_spoonie(scene)
        r.filepath = path
        bpy.ops.render.render(write_still=True)
