"""
Предпросмотр навыка «Блок» от 1‑го лица (руки в защитной стойке). Числа должны совпадать с
client/skill/SkillPose.java (константы REST_*/GUARD_*, ANCHOR_*, BLADE_*).

  python tools/skill_block_preview.py [out.png]
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import fpview as fv  # noqa: E402

SCALE = 1.0
WIDTH = 0.62

ANCHOR_R = (0.38, -0.46, 0.10)
ANCHOR_L = (-0.38, -0.46, 0.10)
REST_R = (0.42, -0.50, -0.46)
REST_L = (-0.42, -0.50, -0.46)
GUARD_R = (-0.10, -0.04, -0.50)
GUARD_L = (0.12, -0.13, -0.47)
BLADE_R = (0.0, 0.7, -0.7)     # куда «смотрит» большой палец (крен предплечья)
BLADE_L = (0.0, 0.7, -0.7)
PUSH = 0.07                    # на сколько руки уходят вперёд при ударе


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def ease(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def frame(w, pulse=0.0):
    skin = fv.make_skin()
    k = ease(w)
    hr = np.array(lerp(REST_R, GUARD_R, k)) + np.array([0, 0, -PUSH * pulse])
    hl = np.array(lerp(REST_L, GUARD_L, k)) + np.array([0, 0, -PUSH * pulse])
    rend = fv.Renderer(640, 360)
    bs = []
    for hand, blade, anchor, right in ((hr, BLADE_R, ANCHOR_R, True), (hl, BLADE_L, ANCHOR_L, False)):
        batches, _top = fv.arm_batches(skin, hand, blade, anchor, right=right, slim=False, scale=SCALE, width=WIDTH)
        bs += batches
    return rend.render(bs)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/block_fp.png"
    frames = [frame(0.0), frame(0.4), frame(0.75), frame(1.0), frame(1.0, 1.0)]
    fv.sheet(frames, 3, label=["rest", "w=.4", "w=.75", "guard", "hit"], scale=0.6).save(out)
    print(out)


if __name__ == "__main__":
    main()
