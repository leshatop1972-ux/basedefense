"""Блок, 3-е лицо: превью позы рук (те же числа, что в client/skill/SkillPose.java). python tools/skill_block_tp_preview.py [out.png]"""
import math, os, sys
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
import settler_preview as sp

# поза (рад): pitch, yaw, roll для правой и левой руки; наклон корпуса
R_ARM = (-1.10, -1.25, 0.0)
L_ARM = (-1.40, 1.25, 0.0)

def render_pose(w, view):
    skin = Image.open(os.path.join(os.path.dirname(__file__), "ref", "player_skin.png")).convert("RGBA")
    look = dict(female=False)
    for p in sp.PARTS:
        if p["name"] == "right_arm":
            p["rot"] = tuple(a * w for a in R_ARM)
        if p["name"] == "left_arm":
            p["rot"] = tuple(a * w for a in L_ARM)
    return sp.render(skin, look, view, scale=8, size=(220, 300))

def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/block_tp.png"
    cells = [(0.0, 0.0), (0.5, 0.0), (1.0, 0.0), (1.0, math.radians(35)), (1.0, math.radians(-70)), (1.0, math.pi)]
    sheet = Image.new("RGBA", (220 * 3, 300 * 2), (120, 160, 200, 255))
    for i, (w, v) in enumerate(cells):
        img = render_pose(w, v)
        sheet.alpha_composite(img, ((i % 3) * 220, (i // 3) * 300))
    sheet.convert("RGB").save(out)
    print(out)

main()
