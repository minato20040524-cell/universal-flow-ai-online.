"""Solves the plate camera from hand-picked mug landmarks (pixel coords in the 1080x1920 plate).

The mug is modelled as a frustum (cm): top radius RT, bottom radius RB, height H, base centred at the
origin on the table (z up). Fits focal length, camera distance/height, pitch, yaw, roll, a lateral
offset and the two mug radii by Nelder-Mead on the rim/base silhouette extremes. Prints the result as JSON for scene.py.
Run: python camera_fit.py
"""
import json
import numpy as np

W, H_PX = 1080, 1920
RT, RB, H = 4.3, 3.3, 10.0
LANDMARKS = {  # read from gridded zooms of frame 0
    "top_left": (265, 810), "top_right": (927, 825), "top_far": (600, 724), "top_near": (600, 902),
    "base_left": (415, 1500), "base_right": (765, 1505), "base_near": (600, 1527),
}
ring = np.linspace(0, 2 * np.pi, 720, endpoint=False)


def rot(pitch, yaw, roll):
    """World->camera rotation; camera looks along +y in world before pitch (down positive)."""
    cy, sy = np.cos(yaw), np.sin(yaw)
    cp, sp = np.cos(pitch), np.sin(pitch)
    cr, sr = np.cos(roll), np.sin(roll)
    Rz = np.array([[cy, -sy, 0], [sy, cy, 0], [0, 0, 1]])
    Rx = np.array([[1, 0, 0], [0, cp, sp], [0, -sp, cp]])
    Ry = np.array([[cr, 0, sr], [0, 1, 0], [-sr, 0, cr]])
    return Ry @ Rx @ Rz.T


def project(params, pts):
    f, dist, height, pitch, yaw, roll, lateral = params[:7]
    cam = np.array([lateral, -dist, height])
    R = rot(pitch, yaw, roll)
    p = (pts - cam) @ R.T  # camera axes: x right, y forward, z up
    u = W / 2 + f * p[:, 0] / p[:, 1]
    v = H_PX / 2 - f * p[:, 2] / p[:, 1]
    return u, v


def extremes(params, radius, z):
    pts = np.stack([radius * np.cos(ring), radius * np.sin(ring), np.full_like(ring, z)], 1)
    u, v = project(params, pts)
    return {"left": (u.min(), v[u.argmin()]), "right": (u.max(), v[u.argmax()]),
            "far": (u[v.argmin()], v.min()), "near": (u[v.argmax()], v.max())}


def loss(params):
    rt, rb = params[7], params[8]
    # the tea surface is visible, so the camera sits above the rim
    if params[1] < 5 or params[0] < 300 or params[2] < H + 0.5 or not (2.5 < rb < rt < 6.5):
        return 1e12
    t, b = extremes(params, rt, H), extremes(params, rb, 0)
    pred = {"top_left": t["left"], "top_right": t["right"], "top_far": t["far"], "top_near": t["near"],
            "base_left": b["left"], "base_right": b["right"], "base_near": b["near"]}
    err = 0.0
    for k, (u, v) in LANDMARKS.items():
        pu, pv = pred[k]
        # left/right extremes constrain u strongly, far/near constrain v
        err += (pu - u) ** 2 * (1 if "left" in k or "right" in k else 0.2) + (pv - v) ** 2
    return err


def nelder_mead(fn, x0, step, iters=6000):
    n = len(x0)
    simplex = [np.array(x0, float)] + [np.array(x0, float) + np.eye(n)[i] * step[i] for i in range(n)]
    vals = [fn(s) for s in simplex]
    for _ in range(iters):
        order = np.argsort(vals)
        simplex = [simplex[i] for i in order]
        vals = [vals[i] for i in order]
        centroid = np.mean(simplex[:-1], 0)
        refl = centroid + (centroid - simplex[-1])
        fr = fn(refl)
        if fr < vals[0]:
            exp = centroid + 2 * (centroid - simplex[-1])
            fe = fn(exp)
            simplex[-1], vals[-1] = (exp, fe) if fe < fr else (refl, fr)
        elif fr < vals[-2]:
            simplex[-1], vals[-1] = refl, fr
        else:
            con = centroid + 0.5 * (simplex[-1] - centroid)
            fc = fn(con)
            if fc < vals[-1]:
                simplex[-1], vals[-1] = con, fc
            else:
                simplex = [simplex[0] + 0.5 * (s - simplex[0]) for s in simplex]
                vals = [fn(s) for s in simplex]
    i = int(np.argmin(vals))
    return simplex[i], vals[i]


best = None
for f0 in (900, 1300, 1700):  # several starts to avoid a bad local minimum
    x0 = [f0, 25, 14, 0.25, 0.0, 0.0, 0.0, RT, RB]
    x, v = nelder_mead(loss, x0, [200, 5, 3, 0.1, 0.1, 0.03, 2, 0.5, 0.5])
    if best is None or v < best[1]:
        best = (x, v)
x, v = best
f, dist, height, pitch, yaw, roll, lateral, rt, rb = x
result = {"focal_px": f, "dist_cm": dist, "height_cm": height, "pitch_rad": pitch, "yaw_rad": yaw,
          "roll_rad": roll, "lateral_cm": lateral, "mug_top_r_cm": rt, "mug_base_r_cm": rb, "rms_px": float(np.sqrt(v / len(LANDMARKS))),
          "vfov_deg": float(np.degrees(2 * np.arctan(H_PX / 2 / f)))}
print(json.dumps(result, indent=1))
