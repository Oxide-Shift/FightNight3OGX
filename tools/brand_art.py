"""FightNight3OGX brand art: our own glove, lettering and ring scene. Usage: brand_art.py OUT_FOLDER. Writes SVG files;
render hero.svg (1920x1080), logo.svg (1941x556, transparent) and icon.svg (512x512) with a browser for android/assets/brand.
All shapes are drawn here by hand; nothing comes from the game, its disc or its fonts."""
import random, sys
from pathlib import Path
O = Path(sys.argv[1])
INK, DEEP, RED, ORANGE, AMBER, GOLD, CREAM = "#170604", "#7c1008", "#cf2a10", "#ee5a18", "#ff9a30", "#f5b43c", "#f6ead2"

# ---- the glove, upright, about 340 x 440, thumb on the right
MITT = "M84 306C46 262 24 196 34 136C44 66 100 18 172 14C246 10 306 54 312 122C315 160 304 196 286 226C268 256 254 280 250 306Z"
THUMB = "M176 262C168 214 196 176 240 164C288 152 330 172 336 212C342 254 314 288 272 300C234 311 184 306 176 262Z"
CUFF = "M88 322L250 322L268 424C222 442 118 442 70 424Z"
GLOVE = f'''
<g stroke-linejoin="round" stroke-linecap="round">
 <g fill="{INK}" stroke="{INK}" stroke-width="22"><path d="{MITT}"/><path d="{THUMB}"/><path d="{CUFF}"/><path d="M80 312H258"/></g>
 <path d="{CUFF}" fill="{RED}"/><path d="M196 322H250L268 424C250 431 228 435 204 437Z" fill="{DEEP}"/><path d="M88 322H112L98 433C88 431 78 428 70 424Z" fill="{ORANGE}"/>
 <path d="{MITT}" fill="{RED}"/>
 <path d="M84 306C62 280 46 246 38 210C70 262 120 282 176 280C184 292 190 300 198 306Z" fill="{DEEP}"/>
 <path d="M176 280C168 220 200 176 250 162C276 154 300 158 312 164C304 196 290 220 276 242C262 268 252 288 250 306H190Z" fill="{DEEP}"/>
 <path d="M50 190C34 104 92 34 172 30C232 27 280 56 294 100C258 70 214 66 180 80C196 90 206 100 210 114C170 104 138 116 120 140C132 144 140 152 144 164C104 160 72 168 50 190Z" fill="{ORANGE}"/>
 <path d="M66 140C68 88 112 48 172 44C196 42 218 46 236 56C196 54 168 62 146 78C154 82 160 88 164 96C126 94 90 108 66 140Z" fill="{AMBER}"/>
 <path d="{THUMB}" fill="{RED}" stroke="{INK}" stroke-width="11"/>
 <path d="M190 256C190 218 212 192 246 182C280 173 312 184 320 208C292 194 266 200 250 216C262 220 268 226 270 236C236 226 206 234 190 256Z" fill="{ORANGE}"/>
 <path d="M206 224C214 206 230 196 250 191C268 187 284 189 296 195C264 194 244 206 234 220C224 219 214 220 206 224Z" fill="{AMBER}"/>
 <path d="M196 284C222 300 252 298 276 291C304 282 324 262 330 236C336 268 306 292 270 299C236 306 212 304 196 284Z" fill="{DEEP}"/>
 <path d="M80 314C130 328 206 328 258 314" fill="none" stroke="{INK}" stroke-width="30"/><path d="M80 314C130 328 206 328 258 314" fill="none" stroke="{GOLD}" stroke-width="15"/>
 <path d="M72 424C120 440 218 440 266 424" fill="none" stroke="{INK}" stroke-width="28"/><path d="M72 424C120 440 218 440 266 424" fill="none" stroke="{GOLD}" stroke-width="13"/>
 <g fill="none" stroke-width="22" stroke="{INK}"><path d="M140 346L188 362M188 346L140 362M138 382L190 398M190 382L138 398"/></g>
 <g fill="none" stroke-width="10" stroke="{CREAM}"><path d="M140 346L188 362M188 346L140 362M138 382L190 398M190 382L138 398"/></g>
</g>'''

# ---- the same glove hanging upside down: lit from the cuff side, dark at the knuckles
def between(s, a, b): i = s.index(a); return s[:i], s[i:s.index(b, i)], s[s.index(b, i):]
HANG = GLOVE.replace(' <path d="M50 190C34', ' <!--cut--><path d="M50 190C34').replace(f' <path d="{THUMB}" fill="{RED}"', f' <!--end--><path d="{THUMB}" fill="{RED}"').replace(' <path d="M190 256C190', ' <!--cut2--><path d="M190 256C190').replace(' <path d="M80 314C130 328 206 328 258 314" fill="none" stroke="'+INK+'" stroke-width="30"', ' <!--end2--><path d="M80 314C130 328 206 328 258 314" fill="none" stroke="'+INK+'" stroke-width="30"')
a, _, b = between(HANG, "<!--cut-->", "<!--end-->")
a = a[:a.index(f' <path d="{MITT}" fill="{RED}"/>')] + f''' <path d="{MITT}" fill="{RED}"/>
 <path d="M34 136C44 66 100 18 172 14C246 10 306 54 312 122C314 146 311 170 304 192C296 130 240 92 172 98C112 102 62 128 40 176C34 162 32 148 34 136Z" fill="{DEEP}"/>
 <path d="M84 306C58 276 44 244 40 212C56 236 80 236 94 210C100 240 124 246 142 224C142 258 152 288 172 306Z" fill="{ORANGE}"/>
 <path d="M94 306C76 284 62 262 54 240C74 254 92 250 102 236C108 258 122 262 134 252C136 274 142 292 152 306Z" fill="{AMBER}"/>
'''
HANG = a + b
a, _, b = between(HANG, "<!--cut2-->", "<!--end2-->")
HANG = a + f'''<path d="M186 244C190 206 212 183 243 174C288 163 324 180 329 214C332 232 328 248 320 260C318 226 292 204 254 208C222 211 198 224 186 244Z" fill="{DEEP}"/>
 <path d="M192 276C218 294 250 294 276 287C302 279 320 262 326 240C308 256 288 258 270 246C262 266 240 270 222 258C216 272 206 278 192 276Z" fill="{ORANGE}"/>
 <path d="M214 280C236 288 258 286 278 279C292 274 304 266 312 256C298 262 286 262 274 256C264 272 244 276 230 270C226 276 220 280 214 280Z" fill="{AMBER}"/>
''' + b

# ---- lettering on a 100-high grid
L = {
 "F": (60, "M0 0H60V23H24V40H52V62H24V100H0Z"), "I": (24, "M0 0H24V100H0Z"),
 "G": (70, "M12 0H68V23H28L24 27V73L28 77H46V63H36V44H70V100H12L0 88V12Z"),
 "H": (66, "M0 0H24V38H42V0H66V100H42V61H24V100H0Z"), "T": (60, "M0 0H60V23H42V100H18V23H0Z"),
 "N": (64, "M0 0H23L41 46V0H64V100H42L23 53V100H0Z"),
 "3": (62, "M0 0H50L62 12V41L54 50L62 59V88L50 100H0V77H34L38 73V65L34 61H12V40H34L38 36V27L34 23H0Z"),
 "O": (62, "M12 0H50L62 12V88L50 100H12L0 88V12ZM28 23L24 27V73L28 77H34L38 73V27L34 23Z"),
 "X": (68, "M0 0H25L34 26L43 0H68L48 50L68 100H43L34 74L25 100H0L20 50Z")}
def word(t, gap=15):
    x, d = 0, ""
    for c in t:
        w, p = L[c]; d += f'<path transform="translate({x} 0)" d="{p}"/>'; x += w + gap
    return d, x - gap
def lettering(t, x, y, h, fill, depth):
    d, w = word(t); s = h / 100
    g = lambda dx, dy, f, e="": f'<g transform="translate({x+dx} {y+dy}) skewX(-9) scale({s})" fill="{f}" fill-rule="evenodd" {e}>{d}</g>'
    side = "".join(g(i, i, "#5d1208" if i < depth - 1 else INK) for i in range(depth, 0, -1))
    return g(0, 0, INK, f'stroke="{INK}" stroke-width="{13/s}" stroke-linejoin="round"') + g(depth, depth, INK, f'stroke="{INK}" stroke-width="{13/s}" stroke-linejoin="round"') + side + g(0, 0, fill), w * s

DEFS = f'''<linearGradient id="cream" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fffaf0"/><stop offset="1" stop-color="#e2cda6"/></linearGradient>
<linearGradient id="fire" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffb044"/><stop offset="1" stop-color="#ea4a14"/></linearGradient>'''
def logo():
    a, wa = lettering("FIGHTNIGHT", 566, 92, 206, "url(#cream)", 9)
    b, wb = lettering("3OGX", 528, 342, 160, "url(#fire)", 9)
    x0, x1 = 528 + wb + 34, 566 + wa - 40
    bar = lambda y, h, e: f"M{x0-(y-342)*.158-e:.1f} {y-e}H{x1-(y-342)*.158+e:.1f}l{-(h+2*e)*.158:.1f} {h+2*e}H{x0-(y-342)*.158-e-(h+2*e)*.158:.1f}Z"
    ropes = "".join(f'<path d="{bar(y,24,8)}" fill="{INK}"/><path d="{bar(y,24,0)}" fill="{c}"/>' for y, c in ((354, "#dd3315"), (410, CREAM), (466, GOLD)))
    W = int(566 + wa + 34)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="98 2 {W-98} 556" width="{(W-98)*2}" height="1112"><title>FightNight3OGX</title><defs>{DEFS}</defs><g transform="translate(150 -6) rotate(24 170 220) scale(1.18)">{GLOVE}</g>{a}{ropes}{b}</svg>', W

def scene(tall=False):   # tall: the 16:9 background for other launchers
    r = random.Random(84); W, H = 1200, 480; s = []
    T, B = (-105, 570) if tall else (0, H)          # top and bottom of the picture
    crowd = "".join(f'<circle cx="{r.uniform(300,1200):.0f}" cy="{r.uniform(150,262):.0f}" r="{r.uniform(2,7):.1f}" fill="{r.choice(["#ff9a30","#ffd9a0","#ee5a18","#c9402a"])}" opacity="{r.uniform(.10,.5):.2f}"/>' for _ in range(110))
    heads = "".join(f'<path d="M{x-26} 330V{y+30}Q{x-24} {y+12} {x-8} {y+10}A13 15 0 1 1 {x+8} {y+10}Q{x+24} {y+12} {x+26} {y+30}V330Z"/>' for x, y in ((i * 47 + r.uniform(-9, 9), r.uniform(188, 216)) for i in range(27)))
    dust = "".join(f'<circle cx="{r.gauss(880,170):.0f}" cy="{r.uniform(T+20,B-60):.0f}" r="{r.uniform(.8,2.6):.1f}" fill="#ffe2b0" opacity="{r.uniform(.2,.8):.2f}"/>' for _ in range(120))
    def rope(y, c, lo, hi):
        left, right = f"M900 {y}L-20 {y+ (y-250)*.42 + 26:.0f}", f"M900 {y}L1230 {y + (y-250)*.30 + 10:.0f}"
        out = ""
        for d in (left, right):
            out += f'<path d="{d}" stroke="#120504" stroke-width="25"/><path d="{d}" stroke="{lo}" stroke-width="18"/><path d="{d}" stroke="{c}" stroke-width="11" transform="translate(0 -3)"/><path d="{d}" stroke="{hi}" stroke-width="3" transform="translate(0 -6)"/>'
        return out
    ropes = rope(148, "#d9331a", "#7c1008", "#ff9a6a") + rope(250, "#efe0c2", "#9b8763", "#ffffff") + rope(352, "#d9331a", "#7c1008", "#ff9a6a")
    glove = lambda x, y, a, k, m=1: f'<g transform="translate({x} {y}) rotate({a}) scale({k*m} {k}) translate(-169 -430)">{HANG}</g>'
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 {T} {W} {B-T}" width="{1920 if tall else W}" height="{1080 if tall else H}"><defs>
<linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1c0d0b"/><stop offset=".6" stop-color="#2a100b"/><stop offset="1" stop-color="#0d0606"/></linearGradient>
<radialGradient id="glow" cx="76%" cy="38%" r="48%"><stop offset="0" stop-color="#ff8a34" stop-opacity=".85"/><stop offset=".45" stop-color="#c63a14" stop-opacity=".42"/><stop offset="1" stop-color="#c63a14" stop-opacity="0"/></radialGradient>
<linearGradient id="beam" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff0cf" stop-opacity=".55"/><stop offset="1" stop-color="#ffb766" stop-opacity="0"/></linearGradient>
<linearGradient id="mat" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8a4a2c"/><stop offset="1" stop-color="#2a120c"/></linearGradient>
<linearGradient id="pad" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#6d0f08"/><stop offset=".3" stop-color="#d9331a"/><stop offset=".55" stop-color="#a81c0e"/><stop offset="1" stop-color="#4a0905"/></linearGradient>
<linearGradient id="calm" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0c0505" stop-opacity=".97"/><stop offset=".34" stop-color="#0c0505" stop-opacity=".88"/><stop offset=".56" stop-color="#0c0505" stop-opacity="0"/></linearGradient>
<radialGradient id="edge" cx="70%" cy="42%" r="75%"><stop offset=".55" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".6"/></radialGradient>
<filter id="soft" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="14"/></filter><filter id="bk"><feGaussianBlur stdDeviation="1.2"/></filter></defs>
<rect y="{T}" width="{W}" height="{B-T}" fill="url(#bg)"/><rect y="{T}" width="{W}" height="{B-T}" fill="url(#glow)"/><g filter="url(#bk)">{crowd}</g><g fill="#1d0b08">{heads}</g>
<path d="M0 322L900 300L1200 316V{B}H0Z" fill="url(#mat)"/><ellipse cx="900" cy="410" rx="330" ry="66" fill="#ffb25e" opacity=".34" filter="url(#soft)"/>
<g filter="url(#soft)"><path d="M{700 if not tall else 690} {T-20}H760L1010 440H690Z" fill="url(#beam)"/><path d="M1080 {T-20}H1130L1060 440H760Z" fill="url(#beam)"/><path d="M890 {T-20}H930L1100 440H730Z" fill="url(#beam)" opacity=".8"/></g>
<g fill="none" stroke-linecap="butt">{ropes}</g>
<rect x="872" y="{T-10}" width="56" height="{432-T}" rx="8" fill="#120504"/><rect x="878" y="{T-10}" width="44" height="{426-T}" rx="6" fill="url(#pad)"/>
<g stroke="{CREAM}" stroke-width="7" fill="none" stroke-linecap="round"><path d="M893 62C866 78 826 96 806 122"/><path d="M907 62C938 76 990 84 1012 108"/><path d="M884 60H916"/></g>
{glove(1012, 104, 171, .74, -1)}{glove(806, 118, 189, .80)}
{dust}<rect y="{T}" width="{W}" height="{B-T}" fill="url(#calm)"/><rect y="{T}" width="{W}" height="{B-T}" fill="url(#edge)"/></svg>'''
l, W = logo()
(O / "logo.svg").write_text(l, encoding="utf-8"); (O / "scene.svg").write_text(scene(), encoding="utf-8")
(O / "hero.svg").write_text(scene(True), encoding="utf-8")
(O / "icon.svg").write_text(f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><radialGradient id="f" cx="50%" cy="38%" r="75%"><stop offset="0" stop-color="#8a2a12"/><stop offset=".55" stop-color="#3f130b"/><stop offset="1" stop-color="#1a0805"/></radialGradient></defs><rect width="512" height="512" fill="url(#f)"/>
<g stroke-width="26">{"".join(f'<path d="M-10 {y}L522 {y-46}" stroke="{INK}" stroke-width="30"/><path d="M-10 {y}L522 {y-46}" stroke="{c}" stroke-width="17"/>' for y, c in ((170, "#a92411"), (282, "#cdb68e"), (394, "#a92411")))}</g>
<g transform="translate(112 22) rotate(24 170 220) scale(.98)">{GLOVE}</g></svg>''', encoding="utf-8")
(O / "emblem.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 560 600" width="560" height="600"><g transform="translate(120 -6) rotate(24 170 220) scale(1.18)">{GLOVE}</g></svg>', encoding="utf-8")
print("logo", (W-98)*2, 1112)
(O / "preview.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" viewBox="0 0 1200 480" width="1200" height="480"><image href="scene.png" width="1200" height="480"/><image href="logo.png" x="46" y="34" width="540"/><text x="56" y="392" font-family="Bahnschrift,Arial" font-weight="700" font-size="230" fill="#f6ead2">84.9</text></svg>', encoding="utf-8")
