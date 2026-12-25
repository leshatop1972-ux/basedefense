"""
Блочная рука игрока из двух брусков (плечо + предплечье) со скином игрока и сгибом в локте — как у обычного Minecraft‑игрока,
только локоть гнётся. Та же математика — в Java client/skill/BlockyArm.java (правь оба файла вместе).

px: CAP — над плечом (верх руки), UP — плечо→локоть, FORE — локоть→конец кулака. Скин руки — 12 строк: 0..6 плечо, 6..12 предплечье.
"""
import math

import numpy as np

CAP, UP, FORE = 2.0, 4.0, 6.0
CR = ((1, 1), (1, -1), (-1, -1), (-1, 1))


def nrm(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-9 else v


def perp(v, u, fallback):
    p = v - u * np.dot(v, u)
    if np.linalg.norm(p) < 1e-4:
        p = fallback - u * np.dot(fallback, u)
        if np.linalg.norm(p) < 1e-4:
            p = np.cross(u, [0.0, 0.0, 1.0])
            if np.linalg.norm(p) < 1e-4:
                p = np.cross(u, [1.0, 0.0, 0.0])
    return nrm(p)


def rot_axis(axis, ang):
    x, y, z = nrm(np.asarray(axis, float))
    c, s = math.cos(ang), math.sin(ang)
    C = 1 - c
    return np.array([[c + x * x * C, x * y * C - z * s, x * z * C + y * s],
                     [y * x * C + z * s, c + y * y * C, y * z * C - x * s],
                     [z * x * C - y * s, z * y * C + x * s, c + z * z * C]])


def rot_to(a, b):
    ax = np.cross(a, b)
    s = np.linalg.norm(ax)
    c = float(np.dot(a, b))
    if s < 1e-6:
        if c > 0:
            return np.eye(3)
        p = np.cross(a, [1.0, 0, 0])
        if np.linalg.norm(p) < 1e-4:
            p = np.cross(a, [0, 1.0, 0])
        return rot_axis(p, math.pi)
    return rot_axis(ax / s, math.atan2(s, c))


def solve(S, T, pole, unit, lm=1.0, forward=(0, 0, -1), wrist=0.0):
    """Плечо S, цель T (конец кулака), pole — куда смотрит локоть → dict(S, E, T, k)."""
    S, T, pole = (np.asarray(x, float) for x in (S, T, pole))
    a0, b0 = UP * lm * unit, FORE * lm * unit
    d = T - S
    forward = np.asarray(forward, float)
    dist = float(np.linalg.norm(d))
    k = 1.0
    a, b = a0, b0
    limit = math.sqrt(a*a+b*b+2*a*b*math.cos(math.radians(145)))
    dc = max(limit, min(dist, (a + b) * 0.999))
    dn = d / dist if dist >= 1e-6 else forward
    ca = max(-1.0, min(1.0, (a * a + dc * dc - b * b) / (2 * a * dc)))
    sa = math.sqrt(max(0.0, 1 - ca * ca))
    aim = rot_to(forward, dn)
    bend = aim @ perp(pole, forward, np.array([1., 0., 0.]))
    steer = nrm(pole)
    p = nrm(bend + .72 * (steer - dn * np.dot(dn, steer)))
    E = S + dn * (a * ca) + p * (a * sa)
    return dict(S=S, E=E, T=S + dn * dc, k=k, a=a, b=b, aim=aim, dn=dn, wrist=np.clip(wrist,-math.radians(48),math.radians(48)))


def flat(c, u, s, hw, hd):
    t = np.cross(u, s)
    return [c + s * hw * x + t * hd * y for x, y in CR]


def mesh(sol, outer, unit, right, wscale=1.0, lm=1.0, slim=False, infl=0.0, sleeve=False):
    """Список граней (4 вершины, 4 UV в пикселях текстуры 64×64) — как Java BlockyArm.render."""
    S, E, T = sol["S"], sol["E"], sol["T"]
    u1 = nrm(E - S)
    u2v = T - E
    fl = float(np.linalg.norm(u2v))
    u2 = nrm(u2v)
    side = sol["aim"] @ np.asarray(outer, float)
    s1 = rot_to(sol["dn"], u1) @ side
    s2 = rot_axis(u2, sol["wrist"]) @ rot_to(sol["dn"], u2) @ side
    hw = ((1.5 if slim else 2.0) * wscale + infl) * unit
    hd = (2.0 * wscale + infl) * unit
    mid = nrm(u1 + u2)
    sm = rot_axis(mid, sol["wrist"]*.5) @ rot_to(sol["dn"], mid) @ side
    rings = [
        (flat(S - u1 * (CAP * lm * unit), u1, s1, hw, hd), 0.0),
        (flat(E, u1, s1, hw, hd), 5.75),
        (flat(E, mid, sm, hw, hd), 6.0),
        (flat(E, u2, s2, hw, hd), 6.25),
        (flat(E + u2 * fl, u2, s2, hw, hd), 12.0),
    ]
    segs = [(0, 1), (1, 2), (2, 3), (3, 4)]
    w = 3 if slim else 4
    if right:
        bx, by = 40, (32 if sleeve else 16)
    else:
        bx, by = (48 if sleeve else 32), 48
    first, front, third, back = (bx, bx + 4), (bx + 4, bx + 4 + w), (bx + 4 + w, bx + 8 + w), (bx + 8 + w, bx + 8 + 2 * w)
    cols = [first, front, third, back] if right else [third, back, first, front]
    out = []
    for a_i, b_i in segs:
        a, ra = rings[a_i]
        b, rb = rings[b_i]
        for i in range(4):
            i2 = (i + 1) % 4
            c0, c1 = cols[i]
            va, vb = by + 4 + ra, by + 4 + rb
            out.append(([a[i], a[i2], b[i2], b[i]], [(c0, va), (c1, va), (c1, vb), (c0, vb)]))
    y0, y1 = by, by + 4
    a = rings[0][0]
    out.append(([a[0], a[3], a[2], a[1]], [(bx + 4, y0), (bx + 4 + w, y0), (bx + 4 + w, y1), (bx + 4, y1)]))
    b = rings[4][0]
    out.append(([b[0], b[1], b[2], b[3]], [(bx + 4 + w, y0), (bx + 4 + 2 * w, y0), (bx + 4 + 2 * w, y1), (bx + 4 + w, y1)]))
    return out
