#!/usr/bin/env python3
"""Generates the DEV-ONLY sample catalogue: SQL, product illustrations and season banners.

Run from the repo root:  python3 tools/gen_sample.py
The products, prices and descriptions are placeholders. Brand names are used only so the
shop looks realistic while building; replace with your real, authorised stock before selling.
Illustrations are generic shapes, not brand packaging."""
import json, math, random, re, pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
IMG = ROOT / 'frontend/public/sample'
SQL = ROOT / 'backend/src/main/resources/db/sample/R__sample_data.sql'
IMG.mkdir(parents=True, exist_ok=True)

CATS = [('Skin care', 'skin-care'), ('Hair care', 'hair-care'), ('Body care', 'body-care'),
        ('Sun care', 'sun-care'), ('Health and vitamins', 'health')]

# brand colours for the generic bottle art
LO, LR, CE, GA, NW, CT, NE, DO = ('#2b2b2b', '#c9a24a'), ('#2c6db5', '#e8f1fb'), ('#1d5fa8', '#ffffff'), ('#3f9e45', '#f4d03f'), ('#b3202a', '#ffffff'), ('#f08a1c', '#1d5fa8'), ('#00a6b7', '#ffffff'), ('#6b8fb3', '#ffffff')

# (category, brand, title, descr, features, specs, kind, colours, variants[(sku, options, mrp, price, stock, grams)], collections)
P = [
 ('skin-care', "L'Oréal Paris", 'Revitalift Hyaluronic Acid Serum 30 ml', 'A lightweight daily face serum with hyaluronic acid.', ['Lightweight texture', 'Fragrance tested'], {'Size': '30 ml', 'Skin type': 'All'}, 'dropper', LO, [('LOR-SER-30', {}, 1099, 799, 40, 140)], ['autumn-repair-pack', 'best-sellers']),
 ('skin-care', "L'Oréal Paris", 'Glycolic Bright Day Cream SPF 17', 'A day cream for an even, bright-looking complexion.', ['SPF 17', 'Non-greasy'], {'Size': '50 g'}, 'jar', LO, [('LOR-DAY-50', {}, 599, 449, 30, 160)], ['summer-glow-pack']),
 ('hair-care', "L'Oréal Paris", 'Total Repair 5 Shampoo 650 ml', 'A daily shampoo for dry, damaged-looking hair.', ['For damaged-looking hair', 'Everyday use'], {'Size': '650 ml'}, 'shampoo', LO, [('LOR-SHA-650', {}, 699, 519, 50, 780)], ['autumn-repair-pack', 'winter-care-pack']),
 ('skin-care', 'La Roche-Posay', 'Effaclar Purifying Foaming Gel 200 ml', 'A gentle foaming gel cleanser for oily, sensitive skin.', ['Soap free', 'For oily skin'], {'Size': '200 ml'}, 'tube', LR, [('LRP-EFF-200', {}, 1699, 1399, 25, 260)], ['best-sellers']),
 ('skin-care', 'La Roche-Posay', 'Hyalu B5 Serum 30 ml', 'A hydrating face serum with hyaluronic acid and vitamin B5.', ['Hydrating', 'Fragrance free'], {'Size': '30 ml'}, 'dropper', LR, [('LRP-HYB5-30', {}, 3299, 2799, 18, 130)], ['autumn-repair-pack', 'gift-ideas']),
 ('sun-care', 'La Roche-Posay', 'Anthelios Ultra-Light Fluid SPF 50+ 50 ml', 'A very light, fast-absorbing facial sunscreen.', ['SPF 50+', 'Light fluid texture'], {'Size': '50 ml'}, 'tube', LR, [('LRP-ANT-50', {}, 1999, 1699, 35, 110)], ['summer-glow-pack', 'best-sellers']),
 ('body-care', 'La Roche-Posay', 'Lipikar Baume AP+M Body Balm 400 ml', 'A rich body balm for very dry skin.', ['Rich texture', 'Fragrance free'], {'Size': '400 ml'}, 'pump', LR, [('LRP-LIP-400', {}, 2799, 2399, 20, 520)], ['winter-care-pack', 'gift-ideas']),
 ('skin-care', 'Cetaphil', 'Gentle Skin Cleanser 250 ml', 'A mild, non-foaming cleanser for face and body.', ['Soap free', 'Fragrance free'], {'Size': '250 ml'}, 'pump', CE, [('CET-GSC-250', {}, 799, 639, 60, 320), ('CET-GSC-125', {'Size': '125 ml'}, 449, 359, 45, 180)], ['winter-care-pack', 'best-sellers']),
 ('body-care', 'Cetaphil', 'Moisturising Lotion 250 ml', 'A light daily body and face lotion for dry skin.', ['Non-greasy', 'Fragrance free'], {'Size': '250 ml'}, 'pump', CE, [('CET-LOT-250', {}, 899, 719, 45, 330)], ['winter-care-pack']),
 ('body-care', 'Cetaphil', 'Moisturising Cream 250 g', 'A thick cream for dry to very dry skin.', ['Rich cream', 'Fragrance free'], {'Size': '250 g'}, 'jar', CE, [('CET-CRM-250', {}, 1099, 899, 30, 340)], ['winter-care-pack', 'gift-ideas']),
 ('sun-care', 'Cetaphil', 'Sun SPF 50+ Light Gel 50 ml', 'A light gel sunscreen for daily use.', ['SPF 50+', 'Light gel'], {'Size': '50 ml'}, 'tube', CE, [('CET-SUN-50', {}, 1099, 899, 28, 100)], ['summer-glow-pack']),
 ('skin-care', 'Garnier', 'Bright Complete Vitamin C Serum 30 ml', 'A daily brightening serum with vitamin C.', ['Vitamin C', 'Daily use'], {'Size': '30 ml'}, 'dropper', GA, [('GAR-VC-30', {}, 599, 449, 70, 120)], ['autumn-repair-pack', 'best-sellers']),
 ('skin-care', 'Garnier', 'Micellar Cleansing Water 400 ml', 'A no-rinse micellar water to remove make-up and dirt.', ['No rinse', 'For all skin types'], {'Size': '400 ml'}, 'shampoo', GA, [('GAR-MIC-400', {}, 549, 429, 55, 450)], ['summer-glow-pack']),
 ('skin-care', 'Garnier', 'Bright Complete Face Wash 100 g', 'A daily face wash for a fresh, clean feel.', ['Daily use', 'Foaming'], {'Size': '100 g'}, 'tube', GA, [('GAR-FW-100', {}, 249, 189, 120, 130)], ['summer-glow-pack']),
 ('hair-care', 'Garnier', 'Fructis Hair Fall Control Shampoo 340 ml', 'A fortifying shampoo for hair that is prone to breakage.', ['Everyday shampoo', 'Fresh scent'], {'Size': '340 ml'}, 'shampoo', GA, [('GAR-FRU-340', {}, 399, 299, 80, 420)], ['autumn-repair-pack']),
 ('sun-care', 'Garnier', 'Skin Naturals Sun Serum SPF 50 40 ml', 'A lightweight sunscreen serum for the face.', ['SPF 50', 'Serum texture'], {'Size': '40 ml'}, 'dropper', GA, [('GAR-SUN-40', {}, 599, 449, 65, 110)], ['summer-glow-pack', 'best-sellers']),
 ('skin-care', 'Neutrogena', 'Hydro Boost Water Gel 50 g', 'An oil-free gel moisturiser with hyaluronic acid.', ['Oil free', 'Gel texture'], {'Size': '50 g'}, 'jar', NE, [('NEU-HB-50', {}, 1299, 999, 33, 140)], ['winter-care-pack', 'summer-glow-pack']),
 ('body-care', 'Dove', 'Deeply Nourishing Body Wash 400 ml', 'A creamy body wash that leaves skin feeling soft.', ['Creamy lather', 'Everyday use'], {'Size': '400 ml'}, 'pump', DO, [('DOV-BW-400', {}, 499, 389, 75, 480)], ['winter-care-pack']),
 ('health', 'NOW Foods', 'Vitamin D-3 2000 IU, 120 Softgels', 'A vitamin D3 dietary supplement.', ['120 softgels', 'Daily supplement'], {'Count': '120 softgels', 'Form': 'Softgel'}, 'supp', NW, [('NOW-D3-120', {}, 1499, 1199, 40, 130)], ['health-immunity', 'winter-care-pack']),
 ('health', 'NOW Foods', 'Omega-3 1000 mg, 100 Softgels', 'An omega-3 fish oil dietary supplement.', ['100 softgels', 'Daily supplement'], {'Count': '100 softgels', 'Form': 'Softgel'}, 'supp', NW, [('NOW-O3-100', {}, 1999, 1599, 30, 230)], ['health-immunity', 'best-sellers']),
 ('health', 'NOW Foods', 'Magnesium Citrate 200 mg, 100 Tablets', 'A magnesium dietary supplement.', ['100 tablets', 'Daily supplement'], {'Count': '100 tablets', 'Form': 'Tablet'}, 'supp', NW, [('NOW-MG-100', {}, 1799, 1449, 26, 200)], ['health-immunity']),
 ('health', 'NOW Foods', 'Vitamin C-1000, 100 Tablets', 'A vitamin C dietary supplement.', ['100 tablets', 'Daily supplement'], {'Count': '100 tablets', 'Form': 'Tablet'}, 'supp', NW, [('NOW-C-100', {}, 1699, 1349, 38, 220)], ['health-immunity', 'winter-care-pack']),
 ('health', 'Centrum', 'Multivitamin for Men, 30 Tablets', 'A daily multivitamin and multimineral tablet for men.', ['30 tablets', 'Daily multivitamin'], {'Count': '30 tablets', 'Form': 'Tablet'}, 'supp', CT, [('CEN-MEN-30', {}, 699, 559, 60, 120)], ['health-immunity', 'gift-ideas']),
 ('health', 'Centrum', 'Multivitamin for Women, 30 Tablets', 'A daily multivitamin and multimineral tablet for women.', ['30 tablets', 'Daily multivitamin'], {'Count': '30 tablets', 'Form': 'Tablet'}, 'supp', CT, [('CEN-WOM-30', {}, 699, 559, 55, 120)], ['health-immunity', 'gift-ideas']),
 ('health', 'Centrum', 'Silver Multivitamin for Adults 50+, 30 Tablets', 'A daily multivitamin tablet formulated for adults over 50.', ['30 tablets', 'Daily multivitamin'], {'Count': '30 tablets', 'Form': 'Tablet'}, 'supp', CT, [('CEN-SIL-30', {}, 749, 599, 35, 120)], ['health-immunity']),
]

def slug(s):
    s = s.lower().replace("'", '').replace('é', 'e').replace('é', 'e')
    return re.sub(r'[^a-z0-9]+', '-', s).strip('-')

def shade(hexc, f):
    h = hexc.lstrip('#'); r, g, b = (int(h[i:i+2], 16) for i in (0, 2, 4))
    return '#%02x%02x%02x' % tuple(max(0, min(255, int(v * f))) for v in (r, g, b))

def label(c2, x, y, w, h, c1):
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="6" fill="#fff" opacity=".93"/>'
            f'<rect x="{x+10}" y="{y+12}" width="{w*0.55:.0f}" height="8" rx="4" fill="{c1}"/>'
            f'<rect x="{x+10}" y="{y+28}" width="{w*0.8:.0f}" height="5" rx="2.5" fill="{c2}" opacity=".7"/>'
            f'<rect x="{x+10}" y="{y+40}" width="{w*0.4:.0f}" height="5" rx="2.5" fill="{c2}" opacity=".45"/>'
            f'<circle cx="{x+w-18}" cy="{y+h-16}" r="8" fill="{c2}" opacity=".85"/>')

def art(kind, c1, c2):
    sh = '<ellipse cx="200" cy="356" rx="86" ry="10" fill="#000" opacity=".12"/>'
    hi = lambda x, y, w, h, r=10: f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="#fff" opacity=".22"/>'
    if kind == 'pump':
        b = (f'<rect x="150" y="160" width="100" height="190" rx="20" fill="{c1}"/>' + hi(160, 172, 14, 160) + label(c2, 160, 232, 80, 78, c1) +
             f'<rect x="190" y="128" width="20" height="34" fill="#d9d9d9"/><rect x="165" y="104" width="70" height="26" rx="8" fill="{c2}"/><rect x="225" y="112" width="34" height="8" rx="4" fill="{c2}"/>')
    elif kind == 'tube':
        b = (f'<path d="M148 112 L252 112 L240 322 L160 322 Z" fill="{c1}"/><rect x="146" y="92" width="108" height="24" rx="4" fill="{shade(c1, .8)}"/>' +
             f'<path d="M158 124 L172 124 L166 316 L162 316 Z" fill="#fff" opacity=".22"/>' + label(c2, 160, 170, 80, 84, c1) +
             f'<rect x="164" y="320" width="72" height="34" rx="8" fill="{c2}"/>')
    elif kind == 'jar':
        b = (f'<rect x="118" y="190" width="164" height="40" rx="12" fill="{c2}"/><rect x="124" y="228" width="152" height="122" rx="22" fill="{c1}"/>' +
             hi(134, 238, 14, 100) + label(c2, 150, 250, 100, 84, c1))
    elif kind == 'dropper':
        b = (f'<rect x="156" y="200" width="88" height="150" rx="18" fill="{c1}"/>' + hi(166, 210, 12, 126) +
             f'<rect x="172" y="164" width="56" height="40" rx="6" fill="{c2}"/><ellipse cx="200" cy="130" rx="20" ry="38" fill="#2a2a2a"/>' +
             label(c2, 166, 240, 68, 80, c1))
    elif kind == 'shampoo':
        b = (f'<rect x="138" y="140" width="124" height="210" rx="30" fill="{c1}"/>' + hi(150, 154, 14, 176) +
             f'<rect x="174" y="100" width="52" height="42" rx="8" fill="{c2}"/><rect x="184" y="86" width="32" height="18" rx="5" fill="{shade(c2, .8)}"/>' +
             label(c2, 152, 206, 96, 100, c1))
    elif kind == 'supp':
        b = (f'<rect x="132" y="176" width="136" height="174" rx="24" fill="{c1}"/>' + hi(144, 188, 14, 148) +
             f'<rect x="142" y="120" width="116" height="58" rx="12" fill="#f4f4f4"/><rect x="142" y="120" width="116" height="10" rx="5" fill="#d8d8d8"/>' +
             f'<rect x="132" y="216" width="136" height="96" fill="{c2}" opacity=".95"/>' + label(c1, 146, 226, 108, 76, c1))
    else:  # box
        b = (f'<rect x="130" y="130" width="130" height="220" fill="{c1}"/><path d="M260 130 L286 146 L286 350 L260 350 Z" fill="{shade(c1, .75)}"/>' + label(c2, 144, 200, 102, 90, c1))
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="50 60 300 300" width="400" height="400">{sh}{b}</svg>'

def banner(theme):
    rnd = random.Random(theme)
    W, H = 1200, 520
    if theme == 'winter':
        a, b, extra = '#cfe4fb', '#f3f8ff', ''
        for _ in range(46):
            x, y, r = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(2, 7)
            extra += f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{r:.1f}" fill="#fff" opacity="{rnd.uniform(.5, .95):.2f}"/>'
        for _ in range(6):
            x, y, s = rnd.uniform(60, W - 60), rnd.uniform(40, H - 40), rnd.uniform(16, 30)
            arms = ''.join(f'<line x1="0" y1="{-s}" x2="0" y2="{s}" stroke="#fff" stroke-width="3" stroke-linecap="round" transform="rotate({k*60})"/>' for k in range(3))
            extra += f'<g transform="translate({x:.0f} {y:.0f})" opacity=".85">{arms}</g>'
        extra += f'<circle cx="1010" cy="260" r="230" fill="#fff" opacity=".45"/><circle cx="1010" cy="260" r="160" fill="#fff" opacity=".5"/>'
    elif theme == 'summer':
        a, b = '#ffe08a', '#ffc9a3'
        extra = '<circle cx="1000" cy="150" r="120" fill="#fff3b0" opacity=".9"/><circle cx="1000" cy="150" r="84" fill="#ffd54a"/>'
        for k in range(14):
            ang = k * math.pi / 7
            extra += f'<line x1="{1000+math.cos(ang)*140:.0f}" y1="{150+math.sin(ang)*140:.0f}" x2="{1000+math.cos(ang)*190:.0f}" y2="{150+math.sin(ang)*190:.0f}" stroke="#ffd54a" stroke-width="8" stroke-linecap="round" opacity=".7"/>'
        extra += '<path d="M0 430 Q300 380 600 430 T1200 420 L1200 520 L0 520Z" fill="#ffb98a" opacity=".55"/><path d="M0 470 Q300 430 600 470 T1200 465 L1200 520 L0 520Z" fill="#ff9f68" opacity=".5"/>'
    elif theme == 'autumn':
        a, b, extra = '#f9d3a8', '#f4a97d', ''
        cols = ['#c2571a', '#e08a2c', '#a63d1b', '#d9a441']
        for _ in range(16):
            x, y, s, rot = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(18, 40), rnd.uniform(0, 360)
            extra += f'<path transform="translate({x:.0f} {y:.0f}) rotate({rot:.0f})" d="M0 {-s} C{s} {-s/2} {s} {s/2} 0 {s} C{-s} {s/2} {-s} {-s/2} 0 {-s}Z" fill="{rnd.choice(cols)}" opacity="{rnd.uniform(.45, .85):.2f}"/>'
        extra += '<circle cx="1040" cy="270" r="210" fill="#fff" opacity=".22"/>'
    else:  # health
        a, b, extra = '#c9f0e1', '#e9faf4', ''
        for _ in range(9):
            x, y, r = rnd.uniform(0, W), rnd.uniform(0, H), rnd.uniform(26, 90)
            extra += f'<circle cx="{x:.0f}" cy="{y:.0f}" r="{r:.0f}" fill="#fff" opacity="{rnd.uniform(.25, .5):.2f}"/>'
        extra += '<circle cx="1030" cy="260" r="200" fill="#fff" opacity=".5"/>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" preserveAspectRatio="xMidYMid slice" width="{W}" height="{H}">'
            f'<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient></defs>'
            f'<rect width="{W}" height="{H}" fill="url(#g)"/>{extra}</svg>')

for t in ('winter', 'summer', 'autumn', 'health'):
    (IMG / f'banner-{t}.svg').write_text(banner(t))

q = lambda s: "'" + str(s).replace("'", "''") + "'"
out = ['-- DEV-ONLY sample data, generated by tools/gen_sample.py. Not loaded with the prod profile.',
       '-- Placeholders: replace with your real, authorised stock before selling. Brand names are for realism only.', '',
       '-- Retire the earlier home/desk samples and rebuild the collections',
       "update product set status = 'ARCHIVED' where handle in ('foldable-storage-box','spice-jar-set','steel-water-bottle','desk-organiser','spiral-notebook-pack','canvas-tote-bag');",
       'delete from collection_product;', '']
out.append('insert into category(name, handle) values\n ' + ',\n '.join(f'({q(n)},{q(h)})' for n, h in CATS) + '\non conflict (handle) do nothing;\n')

prod_rows, var_rows, img_rows, col_rows = [], [], [], []
for (cat, brand, title, descr, feats, specs, kind, (c1, c2), variants, cols) in P:
    h = slug(brand + ' ' + title)
    country = {'NOW Foods': 'USA', 'La Roche-Posay': 'France'}.get(brand, 'India')
    prod_rows.append(f"({q(cat)},{q(title)},{q(h)},{q(descr)},{q(brand)},{q(country)},{q(json.dumps(feats))},{q(json.dumps(specs))})")
    for sku, opt, mrp, price, stock, grams in variants:
        var_rows.append(f"({q(h)},{q(sku)},{q(json.dumps(opt))},{mrp},{price},{stock},{grams})")
    (IMG / f'p-{h}.svg').write_text(art(kind, c1, c2))
    img_rows.append(f"({q(h)},{q('/sample/p-' + h + '.svg')},{q(title)})")
    for pos, c in enumerate(cols):
        col_rows.append((c, h))

out.append('insert into product(category_id, title, handle, description, brand, country_of_origin, features, specifications, status)\n'
           "select c.id, v.title, v.handle, v.descr, v.brand, v.country, v.features::jsonb, v.specs::jsonb, 'ACTIVE'\nfrom (values\n " +
           ',\n '.join(prod_rows) + '\n) v(cat, title, handle, descr, brand, country, features, specs)\njoin category c on c.handle = v.cat\non conflict (handle) do update set\n'
           '  title = excluded.title, description = excluded.description, brand = excluded.brand, features = excluded.features,\n'
           "  specifications = excluded.specifications, category_id = excluded.category_id, status = 'ACTIVE';\n")
out.append('insert into variant(product_id, sku, options, mrp, price, stock, weight_grams)\nselect p.id, v.sku, v.options::jsonb, v.mrp, v.price, v.stock, v.grams\nfrom (values\n ' +
           ',\n '.join(var_rows) + '\n) v(handle, sku, options, mrp, price, stock, grams)\njoin product p on p.handle = v.handle\non conflict (sku) do nothing;\n')
out.append('insert into product_image(product_id, url, alt_text, position)\nselect p.id, v.url, v.alt, 0\nfrom (values\n ' +
           ',\n '.join(img_rows) + '\n) v(handle, url, alt)\njoin product p on p.handle = v.handle\nwhere not exists (select 1 from product_image i where i.product_id = p.id);\n')
COLS = [('Winter care pack', 'winter-care-pack'), ('Summer glow pack', 'summer-glow-pack'), ('Autumn repair pack', 'autumn-repair-pack'),
        ('Health and immunity', 'health-immunity'), ('Best sellers', 'best-sellers'), ('Gift ideas', 'gift-ideas'), ('Skin care in 4 steps', 'skin-routine')]
# a routine: cleanse, treat, moisturise, protect. The order here is the order shown.
for h in ['la-roche-posay-effaclar-purifying-foaming-gel-200-ml', 'garnier-bright-complete-vitamin-c-serum-30-ml',
          'cetaphil-moisturising-cream-250-g', 'garnier-skin-naturals-sun-serum-spf-50-40-ml']:
    col_rows.append(('skin-routine', h))
out.append('insert into collection(name, handle) values\n ' + ',\n '.join(f'({q(n)},{q(h)})' for n, h in COLS) + '\non conflict (handle) do update set name = excluded.name, active = true;\n')
out.append("update collection set active = false where handle in ('new-arrivals','back-to-desk');\n")
out.append('insert into collection_product(collection_id, product_id, position)\nselect c.id, p.id, v.pos\nfrom (values\n ' +
           ',\n '.join(f"({q(c)},{q(h)},{i})" for i, (c, h) in enumerate(col_rows)) + '\n) v(col, prod, pos)\njoin collection c on c.handle = v.col\njoin product p on p.handle = v.prod\non conflict do nothing;\n')
out.append("""-- Sample coupons for testing the cart
insert into coupon(code, type, value, min_order, max_discount, starts_at, ends_at, per_customer_limit) values
 ('WELCOME10','PERCENT',10,499,150, now() - interval '1 day', now() + interval '10 years', 1),
 ('FLAT100','FLAT',100,999,null,   now() - interval '1 day', now() + interval '10 years', 1)
on conflict (code) do nothing;
""")
SQL.write_text('\n'.join(out))
print(len(P), 'products,', len(COLS), 'collections')
