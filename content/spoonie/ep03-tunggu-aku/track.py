"""Planar camera tracking for the reversed park plate.

Tracks ground features frame to frame (LK optical flow), chains RANSAC homographies from frame 1,
estimates the ground plane tilt from the long-baseline homography, then solves a camera pose per frame
with solvePnP against a grid of ground points. Writes cams.json (OpenCV world->camera R, t per frame).

World: ground is z=0 (metres), frame-1 camera sits at (0, 0, H) looking along +y, pitched down.
Run: python track.py PLATE_DIR OUT_JSON   (PLATE_DIR holds p_0001.jpg ...)
"""
import glob
import json
import math
import sys
import cv2
import numpy as np

PLATE, OUT = sys.argv[1], sys.argv[2]
frames = sorted(glob.glob(f"{PLATE}/p_*.jpg"))
W, H_PX = 1080, 1920
VFOV = math.radians(65)  # phone main camera, vertical video
F = (H_PX / 2) / math.tan(VFOV / 2)
K = np.array([[F, 0, W / 2], [0, F, H_PX / 2], [0, 0, 1]])
CAM_H = 1.15  # metres, from a ~2 m wide footpath
GROUND_ROW = 1000  # rows below this are path and lawn in every frame


def world_to_cam(pitch):
    s, c = math.sin(pitch), math.cos(pitch)
    return np.array([[1, 0, 0], [0, -s, -c], [0, c, -s]], float)  # rows: right, down, forward


def gray(i):
    return cv2.cvtColor(cv2.imread(frames[i]), cv2.COLOR_BGR2GRAY)


mask = np.zeros((H_PX, W), np.uint8)
mask[GROUND_ROW:, :] = 255

# 1) chained frame-to-frame homographies of the ground plane
Hs = [np.eye(3)]
prev = gray(0)
for i in range(1, len(frames)):
    cur = gray(i)
    pts = cv2.goodFeaturesToTrack(prev, 1500, 0.005, 12, mask=mask)
    nxt, st, _ = cv2.calcOpticalFlowPyrLK(prev, cur, pts, None, winSize=(31, 31), maxLevel=4)
    good = st.ravel() == 1
    h, inl = cv2.findHomography(pts[good], nxt[good], cv2.RANSAC, 2.0)
    Hs.append(h @ Hs[-1])
    prev = cur
    if i % 50 == 0:
        print(f"frame {i + 1}: {good.sum()} tracked, {int(inl.sum())} inliers", flush=True)

# 2) ground tilt from the long-baseline homography (frame 1 -> last)
Kinv = np.linalg.inv(K)
n_sols = cv2.decomposeHomographyMat(Hs[-1], K)
pitches = []
for n in n_sols[3]:
    n = n.ravel()
    if n[1] > 0:  # make the normal point up in camera coords (negative y)
        n = -n
    if n[1] < -0.5:
        pitches.append(math.atan2(-n[2], -n[1]))
horizon_guess = math.atan((H_PX / 2 - 640) / F)  # eyeballed horizon row 640
pitch = min(pitches, key=lambda p: abs(p - horizon_guess)) if pitches else horizon_guess
print(f"pitch from homography {math.degrees(pitch):.2f} deg (horizon guess {math.degrees(horizon_guess):.2f})")

# 3) frame-1 camera and a ground grid, then one PnP per frame
R1 = world_to_cam(pitch)
C1 = np.array([0, 0, CAM_H])
t1 = -R1 @ C1
gx, gy = np.meshgrid(np.linspace(-1.2, 1.2, 9), np.linspace(1.6, 9.0, 12))
X = np.stack([gx.ravel(), gy.ravel(), np.zeros(gx.size)], 1)
p1 = (K @ (R1 @ X.T + t1[:, None])).T
p1 = p1[:, :2] / p1[:, 2:]
keep = (p1[:, 1] > GROUND_ROW - 200) & (p1[:, 0] > -200) & (p1[:, 0] < W + 200)
X, p1 = X[keep], p1[keep]

cams, errs = [], []
rvec, tvec = cv2.Rodrigues(R1)[0], t1.reshape(3, 1)
for i, Hk in enumerate(Hs):
    pk = cv2.perspectiveTransform(p1.reshape(-1, 1, 2), Hk).reshape(-1, 2)
    ok, rvec, tvec = cv2.solvePnP(X, pk, K, None, rvec, tvec, useExtrinsicGuess=True,
                                  flags=cv2.SOLVEPNP_ITERATIVE)
    proj, _ = cv2.projectPoints(X, rvec, tvec, K, None)
    errs.append(float(np.sqrt(((proj.reshape(-1, 2) - pk) ** 2).sum(1).mean())))
    R = cv2.Rodrigues(rvec)[0]
    cams.append({"R": R.tolist(), "t": tvec.ravel().tolist(),
                 "C": (-R.T @ tvec).ravel().tolist()})

print(f"reprojection rms px: mean {np.mean(errs):.2f}, max {np.max(errs):.2f}")
print("camera path (m):", [tuple(round(v, 2) for v in cams[i]["C"]) for i in (0, len(cams) // 2, -1)])
json.dump({"K": K.tolist(), "width": W, "height": H_PX, "pitch": pitch, "cam_h": CAM_H, "cams": cams},
          open(OUT, "w"))
