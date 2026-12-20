#!/usr/bin/env python3
"""Membuat ikon aplikasi dari logo aplikasi (logo yang tersimpan di server). Seluruh logo selalu terlihat: logo diperkecil sampai lingkaran yang memuat seluruh bagian logo berdiameter 60% kanvas ikon
(zona aman ikon adaptif Android), sehingga tidak terpotong oleh bentuk topeng apa pun (lingkaran, squircle, kotak bulat).

Pemakaian: python3 make_icons.py <alamat /exec> <folder res> [logo_cadangan.png]
Urutan sumber logo: 1) server (?aksi=logo)  2) berkas logo cadangan  3) gambar bawaan.
"""
import base64, io, json, math, os, re, sys, urllib.request
from PIL import Image, ImageDraw

SKALA = 0.60   # logo menempati 60% kanvas ikon
FG = {'mdpi': 108, 'hdpi': 162, 'xhdpi': 216, 'xxhdpi': 324, 'xxxhdpi': 432}   # lapisan depan ikon adaptif (108dp)
LG = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}      # ikon biasa (48dp)


def dari_server(url):
    sep = '&' if '?' in url else '?'
    req = urllib.request.Request(url + sep + 'aksi=logo', headers={'User-Agent': 'PersatuanDukaBuild/1.0'})
    with urllib.request.urlopen(req, timeout=60) as r:
        j = json.loads(r.read().decode('utf-8'))
    d = j.get('logo') or ''
    m = re.match(r'^data:image/[a-z+.-]+;base64,(.+)$', d, re.S)
    if not m:
        raise ValueError('server belum menyimpan logo')
    return Image.open(io.BytesIO(base64.b64decode(m.group(1)))).convert('RGBA')


def bawaan():
    """Gambar bawaan bila logo tidak tersedia: lingkaran hijau tua dengan hati sederhana."""
    im = Image.new('RGBA', (512, 512), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse((16, 16, 496, 496), fill=(31, 78, 84, 255))
    d.ellipse((150, 160, 260, 270), fill=(255, 255, 255, 255))
    d.ellipse((252, 160, 362, 270), fill=(255, 255, 255, 255))
    d.polygon([(158, 230), (354, 230), (256, 370)], fill=(255, 255, 255, 255))
    return im


def warna_latar(im):
    env = os.environ.get('ICON_BG', '').strip()
    if re.match(r'^#?[0-9a-fA-F]{6}$', env):
        env = env.lstrip('#')
        return tuple(int(env[i:i + 2], 16) for i in (0, 2, 4))
    px = im.getpixel((0, 0))
    ada_transparan = im.getchannel('A').getextrema()[0] < 250
    if not ada_transparan:          # logo tanpa transparansi: pakai warna tepinya sebagai latar
        return px[:3]
    if luminans(im) > 0.80:         # logo hampir putih: latar putih membuatnya hilang, pakai warna gelap
        return (31, 78, 84)
    return (255, 255, 255)


def jari_jari(logo):
    """Jarak terjauh (piksel gambar) dari pusat logo ke piksel yang terlihat. Logo bulat: setengah lebar; logo kotak: setengah diagonal."""
    w, h = logo.size
    k = min(1.0, 160.0 / max(w, h))
    a = logo.getchannel('A').resize((max(1, int(w * k)), max(1, int(h * k))), Image.BILINEAR)
    aw, ah = a.size
    px = a.load()
    cx, cy = aw / 2.0, ah / 2.0
    r = 0.0
    for y in range(ah):
        for x in range(aw):
            if px[x, y] > 16:
                dx = max(abs(x - cx), abs(x + 1 - cx))
                dy = max(abs(y - cy), abs(y + 1 - cy))
                r = max(r, math.hypot(dx, dy))
    return max(r / k, 1.0)


def tempel(kanvas, logo, skala=SKALA):
    s = kanvas.size[0]
    f = (s * skala / 2.0) / jari_jari(logo)          # lingkaran pemuat logo = 60% kanvas
    w, h = logo.size
    nl = logo.resize((max(1, int(round(w * f))), max(1, int(round(h * f)))), Image.LANCZOS)
    kanvas.alpha_composite(nl, ((s - nl.size[0]) // 2, (s - nl.size[1]) // 2))
    return kanvas


def luminans(im):
    kecil = im.convert('RGBA').resize((64, 64))
    px = kecil.load()
    n, jumlah = 0, 0.0
    for y in range(64):
        for x in range(64):
            r, g, b, a = px[x, y]
            if a > 128:
                n += 1
                jumlah += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
    return jumlah / n if n else 0.0


def main():
    url, res = sys.argv[1], sys.argv[2]
    cadangan = sys.argv[3] if len(sys.argv) > 3 else ''
    logo, sumber = None, ''
    try:
        logo, sumber = dari_server(url), 'server'
    except Exception as e:
        print('Logo dari server tidak tersedia (%s).' % e)
    if logo is None and cadangan and os.path.exists(cadangan):
        logo, sumber = Image.open(cadangan).convert('RGBA'), 'berkas ' + cadangan
    if logo is None:
        logo, sumber = bawaan(), 'gambar bawaan'
    bg = warna_latar(logo)
    if logo.getchannel('A').getextrema()[0] < 250:      # buang tepi transparan agar bagian logo yang terlihat tepat 60%
        kotak = logo.getchannel('A').getbbox()
        if kotak:
            logo = logo.crop(kotak)
    print('Sumber logo: %s | ukuran %s | warna latar #%02x%02x%02x | skala logo %d%%' % (sumber, logo.size, bg[0], bg[1], bg[2], int(SKALA * 100)))
    for k, s in FG.items():
        d = os.path.join(res, 'mipmap-' + k); os.makedirs(d, exist_ok=True)
        tempel(Image.new('RGBA', (s, s), (0, 0, 0, 0)), logo).save(os.path.join(d, 'ic_launcher_foreground.png'))
    for k, s in LG.items():
        d = os.path.join(res, 'mipmap-' + k); os.makedirs(d, exist_ok=True)
        kotak = Image.new('RGBA', (s, s), (0, 0, 0, 0))
        ImageDraw.Draw(kotak).rounded_rectangle((0, 0, s - 1, s - 1), radius=int(s * 0.22), fill=bg + (255,))
        tempel(kotak, logo).save(os.path.join(d, 'ic_launcher.png'))
        bulat = Image.new('RGBA', (s, s), (0, 0, 0, 0))
        ImageDraw.Draw(bulat).ellipse((0, 0, s - 1, s - 1), fill=bg + (255,))
        tempel(bulat, logo).save(os.path.join(d, 'ic_launcher_round.png'))
    aset = os.path.join(os.path.dirname(res.rstrip('/')), 'assets'); os.makedirs(aset, exist_ok=True)
    k = min(1.0, 256.0 / max(logo.size))
    logo.resize((max(1, int(logo.size[0] * k)), max(1, int(logo.size[1] * k))), Image.LANCZOS).save(os.path.join(aset, 'logo.png'))
    v = os.path.join(res, 'values'); os.makedirs(v, exist_ok=True)
    open(os.path.join(v, 'ic_launcher_background.xml'), 'w').write(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#%02X%02X%02X</color>\n</resources>\n' % bg)
    print('Ikon dibuat di', res)


if __name__ == '__main__':
    main()
