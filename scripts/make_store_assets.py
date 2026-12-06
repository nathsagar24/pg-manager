import os, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math, os
FONT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res', 'font', 'plus_jakarta.ttf')
import sys
SHOTS = sys.argv[1] if len(sys.argv) > 1 else '/tmp/ci/e2e-out/shots'
SAGE = (61, 107, 90); SAGE_D = (44, 82, 68); SAND = (243, 239, 228); GOLD = (217, 185, 138); INK = (31, 42, 37); BG = (245, 246, 242)

def font(size, weight=700):
    f = ImageFont.truetype(FONT, size)
    try: f.set_variation_by_axes([weight])
    except Exception: pass
    return f

def quad(p0, p1, p2, n=60):
    return [((1-t)**2*p0[0] + 2*(1-t)*t*p1[0] + t*t*p2[0], (1-t)**2*p0[1] + 2*(1-t)*t*p1[1] + t*t*p2[1]) for t in [i/n for i in range(n+1)]]

def draw_logo(d, ox, oy, s):
    """The launcher icon's foreground (108-unit viewport) at scale s."""
    P = lambda x, y: (ox + x*s, oy + y*s)
    d.polygon([P(54,28), P(74,45), P(74,62), P(34,62), P(34,45)], fill=SAND)
    d.rounded_rectangle([P(49,48), P(59,62)], radius=3*s, fill=SAGE)
    for (a, b, c, w) in [((26,58),(54,90),(82,58),4), ((31,66),(54,84),(77,66),3), ((36,73),(54,82),(72,73),3)]:
        d.line([P(*q) for q in quad(a, b, c)], fill=GOLD, width=max(2, int(w*s)), joint='curve')

# 1) Hi-res icon 512x512 (Play applies its own rounded mask)
icon = Image.new('RGB', (512, 512), SAGE)
draw_logo(ImageDraw.Draw(icon), -0.0, 0, 512/108)
icon.save('icon-512.png')

# 2) Feature graphic 1024x500
fg = Image.new('RGB', (1024, 500), SAGE)
d = ImageDraw.Draw(fg)
badge = Image.new('RGBA', (170, 170), (0, 0, 0, 0)); bd = ImageDraw.Draw(badge)
bd.rounded_rectangle([0, 0, 169, 169], radius=40, fill=(255, 255, 255, 38))
draw_logo(bd, -10, -8, 170/90)
fg.paste(badge, (64, 70), badge)
d.text((64, 268), "RentNest", font=font(76, 800), fill=(255, 255, 255))
d.text((66, 360), "Run your PG or hostel from your phone", font=font(30, 600), fill=SAND)
d.text((66, 404), "Admissions · UPI rent · Complaints · Vacancies", font=font(24, 500), fill=(200, 222, 210))
phone = Image.open(f'{SHOTS}/41-demo-dashboard.png').convert('RGB')
ph = phone.resize((300, int(300 * phone.height / phone.width)))
mask = Image.new('L', ph.size, 0); ImageDraw.Draw(mask).rounded_rectangle([0, 0, ph.width-1, ph.height-1], radius=34, fill=255)
shadow = Image.new('RGBA', (ph.width+60, ph.height+60), (0,0,0,0)); ImageDraw.Draw(shadow).rounded_rectangle([30,30,ph.width+30,ph.height+30], radius=34, fill=(0,0,0,90))
shadow = shadow.filter(ImageFilter.GaussianBlur(16))
fg.paste(shadow, (650, 26), shadow)
fg.paste(ph, (680, 46), mask)
fg.save('feature-graphic-1024x500.png')

# 3) Phone screenshots 1080x1920 (9:16) with captions
shots = [
    ('41-demo-dashboard.png', 'Everything that needs you,', 'on one calm dashboard'),
    ('10-admission-signed.png', 'Paperless admissions', 'ID proofs, rules & signatures'),
    ('15-resident-home.png', 'Residents see what they owe', 'and pay rent by UPI'),
    ('16-resident-pay.png', 'Scan & pay', 'works with every UPI app'),
    ('43-demo-resident-dues.png', 'A clear ledger per resident', 'rent, late fees, deposits'),
    ('47-demo-issue-detail.png', 'Complaints, sorted', 'reply and track to resolution'),
    ('28-checkout-waived.png', 'Fair, quick checkouts', 'checklist & deposit refund'),
    ('44-demo-rooms.png', 'Rooms & vacancies at a glance', 'list free beds, take bookings'),
]
os.makedirs('screenshots', exist_ok=True)
for i, (f, l1, l2) in enumerate(shots, 1):
    canvas = Image.new('RGB', (1080, 1920), SAGE if i % 2 else SAGE_D)
    d = ImageDraw.Draw(canvas)
    f1, f2 = font(64, 800), font(40, 500)
    w1 = d.textlength(l1, font=f1); w2 = d.textlength(l2, font=f2)
    d.text(((1080-w1)/2, 92), l1, font=f1, fill=(255, 255, 255))
    d.text(((1080-w2)/2, 182), l2, font=f2, fill=SAND)
    sh = Image.open(f'{SHOTS}/{f}').convert('RGB')
    tw = 700; th = int(tw * sh.height / sh.width)
    sh = sh.resize((tw, th), Image.LANCZOS)
    top = 290
    mask = Image.new('L', sh.size, 0); ImageDraw.Draw(mask).rounded_rectangle([0, 0, tw-1, th-1], radius=48, fill=255)
    shadow = Image.new('RGBA', (tw+100, th+100), (0,0,0,0)); ImageDraw.Draw(shadow).rounded_rectangle([50,50,tw+50,th+50], radius=48, fill=(0,0,0,110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(22))
    canvas.paste(shadow, ((1080-tw)//2 - 50, top - 30), shadow)
    canvas.paste(sh, ((1080-tw)//2, top), mask)
    canvas.save(f'screenshots/{i:02d}.png')
print('ok')
