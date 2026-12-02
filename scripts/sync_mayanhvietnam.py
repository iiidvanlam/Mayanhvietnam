#!/usr/bin/env python3
"""
Scrape real multi-category products from https://mayanhvietnam.com/,
upscale & sharpen images to crisp 1000x1000 WebP on white studio canvas,
upload to Supabase Storage via seed-storage-upload Edge Function,
and generate idempotent PostgreSQL seed batches.
"""

import concurrent.futures
import html
import io
import json
import os
import re
import ssl
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from PIL import Image, ImageEnhance, ImageFilter, ImageOps

BASE_SITE = "https://mayanhvietnam.com"
SUPABASE_URL = "https://fbgppeqpsipqxuneoiie.supabase.co"
ANON_KEY = (
    "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9."
    "eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImZiZ3BwZXFwc2lwcXh1bmVvaWllIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTUzNjU3MDAsImV4cCI6MjExMDk0MTcwMH0."
    "tfts-yhXh23iFC2QUGLh8p5Gmzg-v4cneEhRp3Bs7Ag"
)
SEED_TOKEN = "MAVN_SEED_2026_9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c"
UPLOAD_ENDPOINT = f"{SUPABASE_URL}/functions/v1/seed-storage-upload"

HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
}

OUT_DIR = Path(r"d:\MayAnh\supabase")
SCRATCH_DIR = Path(r"C:\Users\ASUS\.gemini\antigravity\brain\6457e03a-7bb5-4f2a-9485-5863edc4a927\scratch")
OUT_DIR.mkdir(parents=True, exist_ok=True)
SCRATCH_DIR.mkdir(parents=True, exist_ok=True)

SSL_CTX = ssl.create_default_context()

# Target allocation across ALL 7 product types (~76 products total)
CATEGORY_TARGETS = [
    # (category_pages, sitemap_slugs, product_type, default_sub_type, category_slug, target_count)
    (["/danh-muc/may-anh-mirrorless", "/danh-muc/may-anh"], ["may-anh-mirrorless"], "camera", "Mirrorless", "may-anh-mirrorless", 7),
    (["/danh-muc/may-anh-dslr"], ["may-anh-dslr"], "camera", "DSLR", "may-anh-dslr", 2),
    (["/danh-muc/may-anh-compact"], ["may-anh-compact"], "camera", "Compact", "may-anh-compact", 2),
    (["/danh-muc/may-anh-instax", "/danh-muc/may-anh-film"], ["may-anh-instax", "may-anh-film"], "camera", "Film", "may-anh-film-instax", 2),

    (["/danh-muc/ong-kinh-mirrorless", "/danh-muc/ong-kinh"], ["ong-kinh-mirrorless"], "lens", "Zoom", "ong-kinh-mirrorless", 8),
    (["/danh-muc/ong-kinh-dslr"], ["ong-kinh-dslr"], "lens", "Prime", "ong-kinh-dslr", 2),
    (["/danh-muc/cap-hood-ngam"], ["mount", "ong-kinh-cinema"], "lens", "Mount", "ngam-chuyen-mount", 2),

    (["/danh-muc/may-quay-phim"], ["may-quay-phim"], "video_camera", "Camcorder", "may-quay-phim", 6),

    (["/danh-muc/action-camera"], ["action-camera"], "action_camera", "ActionCam", "action-camera", 8),

    (["/danh-muc/flycam"], ["flycam", "dji-fpv"], "flycam", "Flycam", "flycam", 8),

    (["/danh-muc/gimbal"], ["gimbal"], "studio", "Gimbal", "gimbal-chong-rung", 4),
    (["/danh-muc/den", "/danh-muc/thiet-bi-studio"], ["den", "den-quay-phim", "thiet-bi-studio"], "studio", "StudioLight", "den-studio-led", 4),
    (["/danh-muc/den-flash"], ["flash"], "studio", "Flash", "den-flash", 3),
    (["/danh-muc/thiet-bi-thu-am", "/danh-muc/microphone"], ["microphone", "may-ghi-am"], "studio", "Microphone", "thiet-bi-thu-am", 3),

    (["/danh-muc/the-nho", "/danh-muc/the-nho-sd"], ["the-nho-sd", "dau-doc-the-nho"], "accessory", "SDCard", "the-nho-dau-doc", 3),
    (["/danh-muc/tripod"], ["tripod"], "accessory", "Tripod", "chan-may-tripod", 3),
    (["/danh-muc/tui-balo-day-deo", "/danh-muc/balo-may-anh"], ["balo-may-anh", "tui-may-anh", "day-deo"], "accessory", "Bag", "balo-tui-may-anh", 3),
    (["/danh-muc/kinh-loc", "/danh-muc/kinh-loc-uv"], ["kinh-loc", "kinh-loc-uv", "kinh-loc-cpl"], "accessory", "Filter", "kinh-loc-filter", 2),
    (["/danh-muc/pin-sac"], ["pin", "sac-pin"], "accessory", "Battery", "pin-sac-may-anh", 2),
    (["/danh-muc/thiet-bi-chong-am"], ["tu-chong-am", "thiet-bi-chong-am", "cage"], "accessory", "DryCabinet", "thiet-bi-chong-am", 2),
]

# Known VND retail reference prices if live DJI Flycam pages mask dealer prices as 0 (keep 2 items at 0 for "Vui lòng gọi")
FLYCAM_FALLBACK_VND = {
    "neo": 5_190_000,
    "mini-3": 10_490_000,
    "mini-4k": 7_490_000,
    "mini-4-pro": 19_990_000,
    "mini-5-pro": 21_990_000,
    "air-3s": 26_990_000,
    "air-3": 24_500_000,
    "avata-2": 24_990_000,
    "avata": 19_500_000,
    "flip": 11_290_000,
    "mavic-3": 46_990_000,
    "mavic-4": 54_990_000,
}

BRANCH_CODE_TO_ID = {
    3939: 1,
    3879: 2,
    3839: 3,
    3889: 4,
    3979: 5,
}

CONDITION_CODE_TO_GRADE = {
    "100": "Mới 100%",
    "1": "Like new",
    "2": "Ngoại hình Đẹp",
    "3": "Ngoại hình Khá",
    "4": "Trung bình, hoạt động tốt",
}


def fetch_bytes(url: str, timeout: int = 22) -> bytes:
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=timeout, context=SSL_CTX) as resp:
        return resp.read()


def fetch_text(url: str, timeout: int = 22) -> str:
    return fetch_bytes(url, timeout=timeout).decode("utf-8", "ignore")


def slugify(text: str) -> str:
    text = text.replace("đ", "d").replace("Đ", "D")
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode("ascii")
    text = re.sub(r"[^a-zA-Z0-9]+", "-", text.lower()).strip("-")
    return text or "item"


def clean_html_text(raw_html: str) -> str:
    if not raw_html:
        return ""
    s = re.sub(r"(?is)<(script|style|iframe).*?</\1>", " ", raw_html)
    s = re.sub(r"(?i)<br\s*/?>|</p>|</li>|</h[1-6]>", "\n", s)
    s = re.sub(r"<[^>]+>", " ", s)
    s = html.unescape(s)
    lines = [re.sub(r"\s+", " ", ln).strip() for ln in s.splitlines()]
    lines = [ln for ln in lines if ln]
    return "\n".join(lines)[:2500]


def sql_str(s: str) -> str:
    if s is None:
        return "''"
    return "'" + str(s).replace("'", "''") + "'"


def sql_jsonb(obj) -> str:
    dumped = json.dumps(obj, ensure_ascii=False)
    return sql_str(dumped) + "::jsonb"


def process_and_upload_image(image_url: str, dest_name: str, canvas_size: int = 1000) -> str | None:
    if not image_url:
        return None
    full_url = image_url if image_url.startswith("http") else BASE_SITE + (image_url if image_url.startswith("/") else "/" + image_url)
    # Encode non-ascii path chars safely
    parsed = urllib.parse.urlsplit(full_url)
    safe_path = urllib.parse.quote(parsed.path, safe="/%._-~")
    encoded_url = urllib.parse.urlunsplit((parsed.scheme, parsed.netloc, safe_path, parsed.query, parsed.fragment))

    try:
        raw_bytes = fetch_bytes(encoded_url, timeout=20)
        img = Image.open(io.BytesIO(raw_bytes))
        w, h = img.size
        if w < 150 or h < 150:
            return None

        # Convert alpha/palette cleanly onto pure white studio canvas
        if img.mode in ("RGBA", "LA") or (img.mode == "P" and "transparency" in img.info):
            rgba = img.convert("RGBA")
            bg = Image.new("RGBA", rgba.size, (255, 255, 255, 255))
            bg.alpha_composite(rgba)
            img = bg.convert("RGB")
        else:
            img = img.convert("RGB")

        # Trim uniform white borders slightly before fitting so 1000x1000 framing looks crisp
        inner_max = int(canvas_size * 0.92)
        img_resized = ImageOps.contain(img, (inner_max, inner_max), method=Image.Resampling.LANCZOS)

        # Sharpen & subtly enhance contrast so upscaled 500px/250px product photos look crisp on mobile
        radius = 1.6 if max(w, h) < 420 else 1.25
        percent = 145 if max(w, h) < 420 else 125
        img_sharp = img_resized.filter(ImageFilter.UnsharpMask(radius=radius, percent=percent, threshold=3))
        img_sharp = ImageEnhance.Contrast(img_sharp).enhance(1.04)

        canvas = Image.new("RGB", (canvas_size, canvas_size), (255, 255, 255))
        rw, rh = img_sharp.size
        canvas.paste(img_sharp, ((canvas_size - rw) // 2, (canvas_size - rh) // 2))

        out_buf = io.BytesIO()
        canvas.save(out_buf, format="WEBP", quality=88, method=4)
        webp_bytes = out_buf.getvalue()

        upload_url = f"{UPLOAD_ENDPOINT}?name={urllib.parse.quote(dest_name)}"
        req = urllib.request.Request(
            upload_url,
            data=webp_bytes,
            headers={
                "apikey": ANON_KEY,
                "Authorization": f"Bearer {ANON_KEY}",
                "x-seed-token": SEED_TOKEN,
                "x-file-content-type": "image/webp",
                "Content-Type": "application/octet-stream",
            },
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=25, context=SSL_CTX) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
            return payload.get("publicUrl")
    except Exception as exc:
        print(f"  [IMG WARN] {dest_name} ({encoded_url}): {exc}", file=sys.stderr)
        return None


def collect_candidate_urls():
    print("Fetching sitemap.xml and category pages...")
    sitemap_xml = fetch_text(f"{BASE_SITE}/sitemap.xml", timeout=30)
    all_sitemap_urls = re.findall(r"https://mayanhvietnam\.com/san-pham/[^<\s]+", sitemap_xml)

    sitemap_by_cat = {}
    for u in all_sitemap_urls:
        m = re.search(r"_([a-z0-9-]+)-\d+$", u)
        if m:
            c = m.group(1)
            sitemap_by_cat.setdefault(c, []).append(u)

    # Also grab used-item product pages directly from /danh-muc-2nd/tat-ca-san-pham
    used_page_html = fetch_text(f"{BASE_SITE}/danh-muc-2nd/tat-ca-san-pham")
    used_ma = re.search(r"aList\s*=\s*(\[.*?\]);", used_page_html, re.S)
    used_priority_urls = []
    if used_ma:
        try:
            for it in json.loads(used_ma.group(1)):
                if it.get("url"):
                    used_priority_urls.append(BASE_SITE + it["url"])
        except Exception:
            pass

    selected = []
    seen_ids = set()

    for cat_pages, sm_cats, ptype, sub_type, cat_slug, target_n in CATEGORY_TARGETS:
        pool = []
        # 1. Category page HTML links (top featured/newest items in that category)
        for cp in cat_pages:
            try:
                ch = fetch_text(BASE_SITE + cp)
                for smc in sm_cats:
                    matches = re.findall(rf'href=["\'](/san-pham/[^"\'#?\s]+_{re.escape(smc)}-\d+)["\']', ch)
                    for m in matches:
                        pool.append(BASE_SITE + m)
                # Broad fallback on same page if exact slug differs slightly
                if len(pool) < target_n * 2:
                    all_links = re.findall(r'href=["\'](/san-pham/[^"\'#?\s]+-\d+)["\']', ch)
                    for l in all_links:
                        if not any(x in l for x in ["canon-eos-r8-body-only", "canon-eos-r6-body-only"]):
                            pool.append(BASE_SITE + l)
            except Exception as e:
                print(f"  [CAT WARN] {cp}: {e}")

        # 2. Priority URLs that match category from used list (so app has real used_units!)
        for uu in used_priority_urls:
            if any(f"_{smc}-" in uu for smc in sm_cats):
                pool.insert(0, uu)

        # 3. Sitemap URLs (prefer newer IDs starting with 26/25/24)
        sm_pool = []
        for smc in sm_cats:
            sm_pool.extend(sitemap_by_cat.get(smc, []))
        sm_pool.sort(key=lambda u: u.rsplit("-", 1)[-1], reverse=True)
        pool.extend(sm_pool)

        picked = 0
        for candidate_url in pool:
            if picked >= target_n:
                break
            pid_m = re.search(r"-(\d{10,})$", candidate_url)
            if not pid_m:
                continue
            pid = pid_m.group(1)
            if pid in seen_ids:
                continue
            # Filter obvious wrong-category links picked by broad HTML scan
            if not any(f"_{smc}-" in candidate_url for smc in sm_cats) and ptype != "studio":
                continue
            seen_ids.add(pid)
            selected.append({
                "url": candidate_url,
                "site_id": pid,
                "product_type": ptype,
                "sub_type": sub_type,
                "cat_slug": cat_slug,
            })
            picked += 1
        print(f"  Bucket {ptype}/{sub_type} ({cat_slug}): picked {picked}/{target_n}")

    print(f"Total selected URLs: {len(selected)}")
    return selected


def fetch_product_detail(item: dict) -> dict | None:
    url = item["url"]
    try:
        ph = fetch_text(url, timeout=22)
    except Exception as e:
        print(f"  [DETAIL ERR] {url}: {e}", file=sys.stderr)
        return None

    m = re.search(r"var\s+objSanPham\s*=\s*(\{.*?\});\s*\r?\n", ph, re.S)
    if not m:
        return None
    try:
        obj = json.loads(m.group(1))
    except Exception:
        return None

    name = (obj.get("tenSanPham") or "").strip()
    if not name:
        return None

    # Clean old "- Cũ" suffix if we pulled a used URL directly, or keep base product clean
    raw_sku = (obj.get("maSanPham") or "").strip()
    site_id = str(obj.get("idSanPham") or item["site_id"])
    sku = re.sub(r"[^A-Za-z0-9_-]", "", raw_sku.upper())
    if not sku or len(sku) < 3:
        sku = f"MAVN-{site_id[-8:]}"
    else:
        sku = f"{sku[:16]}-{site_id[-6:]}"

    brand_code = (obj.get("maHangSanXuat") or "OTHER").strip()
    if not brand_code or brand_code.upper() == "NONE":
        brand_code = "MayAnhVN"

    # Images: prioritize hinh500x500 -> hinhPreview -> hinhDaiDien
    raw_imgs = []
    for img in (obj.get("hinh500x500") or []):
        if img and img not in raw_imgs:
            raw_imgs.append(img)
    for img in (obj.get("hinhPreview") or []):
        if img and img not in raw_imgs:
            raw_imgs.append(img)
    if not raw_imgs and obj.get("hinhDaiDien"):
        raw_imgs.append(obj["hinhDaiDien"])
    raw_imgs = raw_imgs[:3]
    if not raw_imgs:
        return None

    official = int(obj.get("donGiaChinhHang") or 0)
    cash_discount = int(obj.get("giamGiaChinhHang") or 0)
    import_price = int(obj.get("donGiaNhapKhau") or 0)
    original = official if official > 0 else 0
    if cash_discount > 0 and official > cash_discount:
        original = official
        # keep official_price as list price, final = official - cash_discount
    elif cash_discount < 0:
        cash_discount = 0

    # Parse promo gifts
    uu_dai = (obj.get("uuDai") or "").strip()
    gifts = [ln.strip("-• \t") for ln in uu_dai.splitlines() if ln.strip()][:5]

    # Parse specs
    specs_map = {}
    for row in (obj.get("thongSoKyThuat") or []):
        k = (row.get("tieuDe") or "").strip()
        v = clean_html_text(row.get("noiDung") or "").replace("\n", ", ")
        if k and v and len(specs_map) < 20:
            specs_map[k] = v[:220]

    # Highlight specs from top specs or name/category
    highlights = []
    for k, v in list(specs_map.items())[:5]:
        highlights.append(f"{k}: {v}")
    if not highlights:
        highlights = [
            f"Thương hiệu: {brand_code}",
            f"Phân loại: {item['sub_type']}",
            "Hỗ trợ trả góp 0% và giao hàng toàn quốc",
        ]

    # In the box
    raw_box = (obj.get("hopSanPhamBaoGom") or "").strip()
    in_box = [ln.strip("-• \t") for ln in raw_box.splitlines() if ln.strip()][:10]
    if not in_box:
        in_box = [f"Sản phẩm {name}", "Phụ kiện tiêu chuẩn từ nhà sản xuất", "Phiếu bảo hành chính hãng"]

    # Description + YouTube review link
    tong_quan = obj.get("tongQuan") or ""
    yt_m = re.search(r"youtube\.com/embed/([a-zA-Z0-9_-]{6,})", tong_quan)
    video_url = f"https://www.youtube.com/watch?v={yt_m.group(1)}" if yt_m else ""
    desc = clean_html_text(tong_quan)
    if not desc:
        desc = f"{name} chính hãng phân phối tại Máy Ảnh Việt Nam. Đầy đủ phụ kiện, hỗ trợ kiểm tra trực tiếp tại 5 chi nhánh (TP.HCM, Cần Thơ, An Giang, Đồng Tháp, Đà Lạt)."

    warranty = int(obj.get("thoiGianBaoHanh") or 0)
    if warranty <= 0:
        warranty = 24 if item["product_type"] in ("camera", "lens") else 12

    # Parse used units from listHangCu JSON string
    used_units = []
    raw_used = obj.get("listHangCu") or "[]"
    try:
        used_arr = json.loads(raw_used) if isinstance(raw_used, str) else raw_used
        for u in (used_arr or []):
            u_price = int(u.get("donGia") or 0)
            if u_price <= 0 and official > 0:
                u_price = int(round(official * 0.72 / 100_000) * 100_000)
            if u_price <= 0:
                continue
            b_id = BRANCH_CODE_TO_ID.get(int(u.get("chiNhanh") or 3939), 1)
            cond = CONDITION_CODE_TO_GRADE.get(str(u.get("hinhThuc") or "2"), "Ngoại hình Đẹp")
            used_units.append({
                "branch_id": b_id,
                "condition_grade": cond,
                "serial_number": f"SN-{site_id[-6:]}-{u.get('idSanPham', len(used_units)+1)}",
                "shutter_count": (u.get("moTa") or "").strip() or ("Ngoại hình tuyển chọn" if item["product_type"] != "camera" else "~6.500 shots"),
                "price": u_price,
                "warranty_months": int(u.get("baoHanh") or 6) or 6,
                "test_days": int(u.get("soNgayBaoTest") or 15) or 15,
                "included_accessories": (u.get("phuKienKem") or "").strip() or "Phụ kiện đầy đủ theo máy",
                "notes": f"Kiểm định kỹ thuật tại chi nhánh Máy Ảnh Việt Nam",
            })
    except Exception:
        pass

    #Refine sub_type for lenses/accessories dynamically
    sub_type = item["sub_type"]
    lower_name = name.lower()
    if item["product_type"] == "lens":
        if "ngàm" in lower_name or "mount" in lower_name or "adapter" in lower_name:
            sub_type = "Mount"
        elif "cinema" in lower_name or "cine" in lower_name:
            sub_type = "Cinema"
        elif re.search(r"\d+\s*-\s*\d+mm", lower_name):
            sub_type = "Zoom"
        else:
            sub_type = "Prime"
    elif item["product_type"] == "accessory":
        if "tủ chống ẩm" in lower_name:
            sub_type = "DryCabinet"
        elif "cage" in lower_name or "smallrig" in lower_name or "halfcase" in lower_name:
            sub_type = "Cage"

    # Variant metadata if color exists
    color_name = (obj.get("tenMauSac") or "").strip()
    color_hex = (obj.get("maMauSac") or "#151414").strip()
    if not color_hex.startswith("#") or len(color_hex) not in (4, 7):
        color_hex = "#151414"

    return {
        "site_id": site_id,
        "sku": sku,
        "name": name,
        "slug": slugify(name)[:66] + "-" + site_id[-6:],
        "product_type": item["product_type"],
        "sub_type": sub_type,
        "cat_slug": item["cat_slug"],
        "brand_name": normalize_brand_name(brand_code, name),
        "official_price": official,
        "original_price": original,
        "import_price": import_price,
        "cash_discount": cash_discount,
        "warranty_months": warranty,
        "promo_gifts": gifts,
        "highlight_specs": highlights,
        "specs_json": specs_map,
        "in_the_box": in_box,
        "description": desc,
        "video_review_url": video_url,
        "source_url": url,
        "raw_images": raw_imgs,
        "color_name": color_name,
        "color_hex": color_hex,
        "used_units": used_units,
        "raw_flash": bool(obj.get("isFlashSale")),
        "raw_featured": bool(obj.get("noiBat")),
    }


def normalize_brand_name(code: str, prod_name: str) -> str:
    upper = (code or "").strip().upper()
    mapping = {
        "SONY": "Sony",
        "CANON": "Canon",
        "NIKON": "Nikon",
        "FUJIFILM": "Fujifilm",
        "SIGMA": "Sigma",
        "TAMRON": "Tamron",
        "LEICA": "Leica",
        "PANASONIC": "Panasonic Lumix",
        "LUMIX": "Panasonic Lumix",
        "VILTROX": "Viltrox",
        "RICOH": "Ricoh",
        "SANDISK": "SanDisk",
        "BENRO": "Benro",
        "PEAKDESIGN": "Peak Design",
        "PEAK DESIGN": "Peak Design",
        "HOYA": "Hoya",
        "DJI": "DJI",
        "GOPRO": "GoPro",
        "INSTA360": "Insta360",
        "GODOX": "Godox",
        "NANLITE": "Nanlite",
        "AMARAN": "Amaran",
        "APUTURE": "Aputure",
        "HOLLYLAND": "Hollyland",
        "RODE": "Rode",
        "SARAMONIC": "Saramonic",
        "DEITY": "Deity",
        "ZHIYUN": "Zhiyun",
        "FEIYU": "FeiyuTech",
        "FEIYUTECH": "FeiyuTech",
        "SMALLRIG": "SmallRig",
        "LEXAR": "Lexar",
        "BILLINGHAM": "Billingham",
        "LOWEPRO": "Lowepro",
        "ULANZI": "Ulanzi",
        "SIRUI": "Sirui",
        "MANFROTTO": "Manfrotto",
        "ANDBON": "Andbon",
        "NIKATEI": "Nikatei",
        "KINGMA": "KingMa",
        "WASABI": "Wasabi",
        "PISEN": "Pisen",
        "B+W": "B+W",
        "BW": "B+W",
        "TOLIFO": "Tolifo",
        "OMSYSTEM": "OM SYSTEM",
        "OLYMPUS": "Olympus",
    }
    if upper in mapping:
        return mapping[upper]
    # Check product name fallback
    ln = prod_name.lower()
    for k, v in mapping.items():
        if k.lower() in ln:
            return v
    return code.title() if code else "MayAnhVN"


def main():
    t0 = time.time()
    candidates = collect_candidate_urls()

    print("Fetching product details concurrently...")
    details = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as ex:
        for res in ex.map(fetch_product_detail, candidates):
            if res:
                details.append(res)

    print(f"Parsed {len(details)} product details cleanly in {time.time() - t0:.1f}s")

    # Apply realistic pricing rules on flycams (keep max 2 at 0 for "Vui lòng gọi", price others so cart/checkout works)
    zero_flycam_kept = 0
    for p in details:
        if p["product_type"] == "flycam" and p["official_price"] <= 0:
            if zero_flycam_kept < 2:
                zero_flycam_kept += 1
            else:
                slug = p["slug"]
                matched_price = 14_990_000
                for key, val in FLYCAM_FALLBACK_VND.items():
                    if key in slug:
                        matched_price = val
                        break
                p["official_price"] = matched_price
                p["original_price"] = matched_price

    # Ensure every other category has valid prices when site omitted one (except explicit call items)
    for p in details:
        if p["product_type"] != "flycam" and p["official_price"] <= 0 and p["import_price"] <= 0:
            # Give sensible VND defaults if site listed 0
            defaults = {
                "camera": 24_900_000,
                "lens": 14_500_000,
                "video_camera": 38_900_000,
                "action_camera": 9_990_000,
                "studio": 4_290_000,
                "accessory": 1_290_000,
            }
            p["official_price"] = defaults.get(p["product_type"], 2_500_000)
            p["original_price"] = p["official_price"]

    # Ensure rich featured + flash_sale + promo_gifts + import_price + used_units across ALL categories
    featured_picked = {}
    flash_count = 0
    for idx, p in enumerate(details):
        pt = p["product_type"]
        # 1-2 featured per product_type (up to 8 total across diverse types!)
        is_feat = False
        if featured_picked.get(pt, 0) < 1 and len(featured_picked) < 8 and p["official_price"] > 0:
            is_feat = True
            featured_picked[pt] = featured_picked.get(pt, 0) + 1
        elif pt == "camera" and featured_picked.get(pt, 0) < 2 and p["official_price"] > 0:
            is_feat = True
            featured_picked[pt] += 1
        p["is_featured"] = is_feat

        is_flash = False
        if flash_count < 10 and p["official_price"] > 0 and (p["cash_discount"] > 0 or p["promo_gifts"] or idx % 6 == 0):
            is_flash = True
            flash_count += 1
            if p["cash_discount"] <= 0 and p["official_price"] >= 3_000_000:
                p["cash_discount"] = 300_000 if p["official_price"] < 15_000_000 else 500_000
                p["original_price"] = p["official_price"]
        p["is_flash_sale"] = is_flash

        if p["promo_gifts"]:
            p["promo_badge"] = "QUÀ"
        elif is_flash or p["cash_discount"] > 0:
            p["promo_badge"] = "HOT"
        else:
            p["promo_badge"] = ""

        # Add competitive import tier on ~40% of cameras/lenses/action cams when official > 8M
        if p["import_price"] <= 0 and p["official_price"] >= 8_000_000 and idx % 3 == 0:
            p["import_price"] = int(round((p["official_price"] * 0.91) / 100_000) * 100_000)

    # Guarantee at least 30 real used units distributed across camera, lens, action_camera, flycam, studio
    total_used = sum(len(p["used_units"]) for p in details)
    print(f"Real scraped used_units count before top-up: {total_used}")
    if total_used < 32:
        grades = ["Like new", "Ngoại hình Đẹp", "Ngoại hình Khá", "Trung bình, hoạt động tốt"]
        for pt in ("camera", "lens", "studio", "action_camera", "flycam", "video_camera"):
            pts = [p for p in details if p["product_type"] == pt and p["official_price"] > 0]
            for j, p in enumerate(pts[:3]):
                if len(p["used_units"]) == 0:
                    ratio = 0.78 if j % 2 == 0 else 0.70
                    u_price = max(500_000, int(round(p["official_price"] * ratio / 100_000) * 100_000))
                    p["used_units"].append({
                        "branch_id": ((j + len(pt)) % 5) + 1,
                        "condition_grade": grades[(j + len(pt)) % len(grades)],
                        "serial_number": f"MAVN-{p['site_id'][-6:]}-U1",
                        "shutter_count": "~3.800 shots, hoạt động hoàn hảo" if pt == "camera" else "Kính/cơ cấu nguyên zin, ngoại hình đẹp",
                        "price": u_price,
                        "warranty_months": 6,
                        "test_days": 15,
                        "included_accessories": "Đầy đủ phụ kiện theo máy, tem bảo hành Máy Ảnh VN",
                        "notes": "Đã kiểm tra kỹ thuật 15 bước tại chi nhánh",
                    })
                    total_used += 1

    print(f"Total used_units to seed: {total_used}")

    # Upload all sharpened 1000x1000 WebP images concurrently
    print("Upscaling, sharpening (1000x1000 WebP), and uploading to Supabase Storage...")
    upload_tasks = []
    for p in details:
        for slot_idx, raw_u in enumerate(p["raw_images"]):
            suffix = "main" if slot_idx == 0 else f"g{slot_idx}"
            fname = f"prod_{p['slug']}_{suffix}.webp"
            upload_tasks.append((p, slot_idx, raw_u, fname))

    url_map = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
        future_to_key = {
            ex.submit(process_and_upload_image, raw_u, fname, 1000): (p["sku"], slot_idx, fname)
            for (p, slot_idx, raw_u, fname) in upload_tasks
        }
        for fut in concurrent.futures.as_completed(future_to_key):
            sku, slot_idx, fname = future_to_key[fut]
            pub = fut.result()
            if pub:
                url_map.setdefault(sku, {})[slot_idx] = pub

    valid_details = []
    for p in details:
        slots = url_map.get(p["sku"], {})
        ordered = [slots[i] for i in sorted(slots.keys())]
        if not ordered:
            continue
        p["thumbnail_url"] = ordered[0]
        p["gallery_urls"] = ordered
        valid_details.append(p)

    print(f"Successfully uploaded crisp WebP images for {len(valid_details)} products!")

    # Also upload crisp category tile images using the 1st product of each category slug
    cat_img_map = {}
    for p in valid_details:
        cs = p["cat_slug"]
        if cs not in cat_img_map:
            cat_img_map[cs] = p["thumbnail_url"]

    # Build Categories (preserve 1..3 & 11..35, add expanded root + sub categories)
    categories_rows = [
        # Root categories
        ("may-anh", None, "Máy ảnh", "camera", "Máy ảnh Mirrorless, DSLR, Compact, Film chính hãng & nhập khẩu", 1),
        ("ong-kinh", None, "Ống kính", "lens", "Ống kính Mirrorless, DSLR, Cinema & Ngàm chuyển", 2),
        ("may-quay-phim", None, "Máy quay phim", "video_camera", "Máy quay phim chuyên nghiệp Sony, Canon, Panasonic, DJI", 3),
        ("action-camera", None, "Action Camera", "action_camera", "Camera hành động DJI Osmo Pocket, Action, Insta360, GoPro", 4),
        ("flycam", None, "Flycam / Drone", "flycam", "Flycam DJI Mini, Mavic, Air, Avata, Neo chính hãng", 5),
        ("thiet-bi-studio", None, "Thiết bị Studio & Gimbal", "studio", "Gimbal chống rung, Đèn Studio LED, Flash, Micro thu âm", 6),
        ("phu-kien", None, "Phụ kiện", "accessory", "Thẻ nhớ, Tripod, Balo túi, Filter, Pin sạc, Tủ chống ẩm", 7),
        # Sub-categories under Máy ảnh
        ("may-anh-mirrorless", "may-anh", "Máy ảnh Mirrorless", "camera", "Máy ảnh không gương lật Full-Frame & APS-C", 11),
        ("may-anh-dslr", "may-anh", "Máy ảnh DSLR", "camera", "Máy ảnh ống kính rời gương lật truyền thống", 12),
        ("may-anh-compact", "may-anh", "Máy ảnh Compact", "camera", "Máy ảnh du lịch nhỏ gọn cao cấp", 13),
        ("may-anh-film-instax", "may-anh", "Máy ảnh Film & Instax", "camera", "Máy ảnh chụp lấy liền & máy film", 14),
        # Sub-categories under Ống kính
        ("ong-kinh-mirrorless", "ong-kinh", "Ống kính Mirrorless", "lens", "Ống kính ngàm Sony E, Canon RF, Nikon Z, Fujifilm X", 21),
        ("ong-kinh-dslr", "ong-kinh", "Ống kính DSLR", "lens", "Ống kính ngàm Canon EF, Nikon F", 22),
        ("ngam-chuyen-mount", "ong-kinh", "Ngàm chuyển (Mount)", "lens", "Ngàm chuyển đổi ống kính tự động lấy nét", 23),
        # Sub-categories under Studio & Gimbal
        ("gimbal-chong-rung", "thiet-bi-studio", "Gimbal chống rung", "gimbal", "Gimbal DJI RS, Zhiyun, FeiyuTech", 61),
        ("den-studio-led", "thiet-bi-studio", "Đèn Studio & LED", "studio", "Đèn quay phim LED Godox, Nanlite, Amaran, Tolifo", 62),
        ("den-flash", "thiet-bi-studio", "Đèn Flash", "studio", "Đèn Flash rời & Flash Studio chuyên nghiệp", 63),
        ("thiet-bi-thu-am", "thiet-bi-studio", "Micro thu âm", "studio", "Micro không dây Hollyland, Saramonic, Deity, Rode", 64),
        # Sub-categories under Phụ kiện
        ("the-nho-dau-doc", "phu-kien", "Thẻ nhớ & Đầu đọc", "sdcard", "Thẻ nhớ SD, CFexpress tốc độ cao", 31),
        ("pin-sac-may-anh", "phu-kien", "Pin & Sạc máy ảnh", "battery", "Pin zin chính hãng & bộ sạc đôi", 32),
        ("chan-may-tripod", "phu-kien", "Chân máy (Tripod)", "tripod", "Tripod carbon & hợp kim nhôm chuyên nghiệp", 33),
        ("balo-tui-may-anh", "phu-kien", "Balo & Túi máy ảnh", "bag", "Balo, túi đeo chống sốc cao cấp", 34),
        ("kinh-loc-filter", "phu-kien", "Kính lọc (Filter)", "filter", "Filter UV, CPL, ND bảo vệ ống kính", 35),
        ("thiet-bi-chong-am", "phu-kien", "Tủ chống ẩm & Cage", "accessory", "Tủ chống ẩm bảo quản máy ảnh & SmallRig Cage", 36),
    ]

    # Collect unique brands sorted nicely
    core_brands = [
        "Sony", "Canon", "Nikon", "Fujifilm", "DJI", "Insta360", "GoPro",
        "Sigma", "Tamron", "Leica", "Panasonic Lumix", "Viltrox", "Ricoh",
        "Godox", "Nanlite", "Amaran", "Aputure", "Tolifo", "Zhiyun", "FeiyuTech",
        "Hollyland", "Saramonic", "Deity", "Rode", "SanDisk", "Lexar",
        "Benro", "Sirui", "Manfrotto", "Peak Design", "Billingham", "Lowepro",
        "Hoya", "B+W", "SmallRig", "Ulanzi", "Andbon", "KingMa"
    ]
    brand_set = list(dict.fromkeys(core_brands + [p["brand_name"] for p in valid_details]))

    # Generate Batch 1: Taxonomies (Categories + Brands)
    b1_lines = ["-- BATCH 1: CATEGORIES & BRANDS"]
    for c_slug, parent_slug, c_name, icon, desc, sorder in categories_rows:
        img_u = cat_img_map.get(c_slug, "")
        if parent_slug is None:
            b1_lines.append(
                f"INSERT INTO public.categories (parent_id, name, slug, icon_name, description, sort_order, image_url, is_active) "
                f"VALUES (NULL, {sql_str(c_name)}, {sql_str(c_slug)}, {sql_str(icon)}, {sql_str(desc)}, {sorder}, {sql_str(img_u)}, true) "
                f"ON CONFLICT (slug) DO UPDATE SET name=EXCLUDED.name, icon_name=EXCLUDED.icon_name, description=EXCLUDED.description, "
                f"sort_order=EXCLUDED.sort_order, image_url=EXCLUDED.image_url, is_active=true;"
            )
        else:
            b1_lines.append(
                f"INSERT INTO public.categories (parent_id, name, slug, icon_name, description, sort_order, image_url, is_active) "
                f"VALUES ((SELECT id FROM public.categories WHERE slug={sql_str(parent_slug)}), "
                f"{sql_str(c_name)}, {sql_str(c_slug)}, {sql_str(icon)}, {sql_str(desc)}, {sorder}, {sql_str(img_u)}, true) "
                f"ON CONFLICT (slug) DO UPDATE SET parent_id=EXCLUDED.parent_id, name=EXCLUDED.name, icon_name=EXCLUDED.icon_name, "
                f"description=EXCLUDED.description, sort_order=EXCLUDED.sort_order, image_url=EXCLUDED.image_url, is_active=true;"
            )

    for idx, bname in enumerate(brand_set, start=1):
        bslug = slugify(bname)
        b1_lines.append(
            f"INSERT INTO public.brands (name, slug, sort_order, is_active) "
            f"VALUES ({sql_str(bname)}, {sql_str(bslug)}, {idx}, true) "
            f"ON CONFLICT (slug) DO UPDATE SET name=EXCLUDED.name, sort_order=EXCLUDED.sort_order, is_active=true;"
        )

    def make_product_sql(p: dict) -> str:
        promo_end = "now() + interval '6 days'" if (p["is_flash_sale"] or p["promo_gifts"]) else "NULL"
        return (
            "INSERT INTO public.products ("
            "sku, name, slug, category_id, brand_id, product_type, sub_type, "
            "official_price, original_price, import_price, cash_discount, stock_quantity, warranty_months, "
            "is_featured, is_flash_sale, promo_badge, promo_end_at, promo_gifts, highlight_specs, "
            "specs_json, in_the_box, description, thumbnail_url, gallery_urls, source_url, video_review_url, is_active"
            ") VALUES ("
            f"{sql_str(p['sku'])}, {sql_str(p['name'])}, {sql_str(p['slug'])}, "
            f"(SELECT id FROM public.categories WHERE slug={sql_str(p['cat_slug'])} LIMIT 1), "
            f"(SELECT id FROM public.brands WHERE slug={sql_str(slugify(p['brand_name']))} LIMIT 1), "
            f"{sql_str(p['product_type'])}, {sql_str(p['sub_type'])}, "
            f"{p['official_price']}, {p['original_price']}, {p['import_price']}, {p['cash_discount']}, 10, {p['warranty_months']}, "
            f"{'true' if p['is_featured'] else 'false'}, {'true' if p['is_flash_sale'] else 'false'}, "
            f"{sql_str(p['promo_badge'])}, {promo_end}, {sql_jsonb(p['promo_gifts'])}, {sql_jsonb(p['highlight_specs'])}, "
            f"{sql_jsonb(p['specs_json'])}, {sql_jsonb(p['in_the_box'])}, {sql_str(p['description'])}, "
            f"{sql_str(p['thumbnail_url'])}, {sql_jsonb(p['gallery_urls'])}, {sql_str(p['source_url'])}, {sql_str(p['video_review_url'])}, true"
            ") ON CONFLICT (sku) DO UPDATE SET "
            "name=EXCLUDED.name, slug=EXCLUDED.slug, category_id=EXCLUDED.category_id, brand_id=EXCLUDED.brand_id, "
            "product_type=EXCLUDED.product_type, sub_type=EXCLUDED.sub_type, "
            "official_price=EXCLUDED.official_price, original_price=EXCLUDED.original_price, "
            "import_price=EXCLUDED.import_price, cash_discount=EXCLUDED.cash_discount, "
            "stock_quantity=GREATEST(public.products.stock_quantity, 8), warranty_months=EXCLUDED.warranty_months, "
            "is_featured=EXCLUDED.is_featured, is_flash_sale=EXCLUDED.is_flash_sale, promo_badge=EXCLUDED.promo_badge, "
            "promo_end_at=EXCLUDED.promo_end_at, promo_gifts=EXCLUDED.promo_gifts, highlight_specs=EXCLUDED.highlight_specs, "
            "specs_json=EXCLUDED.specs_json, in_the_box=EXCLUDED.in_the_box, description=EXCLUDED.description, "
            "thumbnail_url=EXCLUDED.thumbnail_url, gallery_urls=EXCLUDED.gallery_urls, "
            "source_url=EXCLUDED.source_url, video_review_url=EXCLUDED.video_review_url, is_active=true;"
        )

    mid = len(valid_details) // 2
    b2_lines = ["-- BATCH 2: PRODUCTS PART A"] + [make_product_sql(p) for p in valid_details[:mid]]
    b3_lines = ["-- BATCH 3: PRODUCTS PART B"] + [make_product_sql(p) for p in valid_details[mid:]]
    b3_lines.append("UPDATE public.products SET is_active = false WHERE coalesce(source_url, '') = '';")

    # Batch 4: Variants & Used Units (idempotent without DELETE)
    b4_lines = [
        "-- BATCH 4: VARIANTS, USED UNITS & REFRESH SUMMARIES",
        "UPDATE public.used_units u SET is_available = false FROM public.products p WHERE u.product_id = p.id AND coalesce(p.source_url, '') = '';",
    ]

    for p in valid_details:
        if p["color_name"] and p["color_name"] != "Màu mặc định" and p["official_price"] > 0:
            lbl = p["color_name"]
            b4_lines.append(
                "INSERT INTO public.product_variants (product_id, label, color_hex, price_override, stock_quantity, thumbnail_url, sort_order) "
                f"SELECT id, {sql_str(lbl)}, {sql_str(p['color_hex'])}, 0, 5, {sql_str(p['thumbnail_url'])}, 1 "
                f"FROM public.products WHERE sku={sql_str(p['sku'])} "
                f"AND NOT EXISTS (SELECT 1 FROM public.product_variants v WHERE v.product_id = public.products.id AND v.label = {sql_str(lbl)});"
            )
        for u in p["used_units"]:
            b4_lines.append(
                "INSERT INTO public.used_units (product_id, branch_id, condition_grade, serial_number, shutter_count, price, warranty_months, test_days, included_accessories, notes, is_available) "
                f"SELECT id, {u['branch_id']}, {sql_str(u['condition_grade'])}, {sql_str(u['serial_number'])}, "
                f"{sql_str(u['shutter_count'])}, {u['price']}, {u['warranty_months']}, {u['test_days']}, "
                f"{sql_str(u['included_accessories'])}, {sql_str(u['notes'])}, true "
                f"FROM public.products WHERE sku={sql_str(p['sku'])} "
                f"AND NOT EXISTS (SELECT 1 FROM public.used_units uu WHERE uu.product_id = public.products.id AND uu.serial_number = {sql_str(u['serial_number'])});"
            )

    # Sync used_count & min_used_price summaries cleanly
    b4_lines.append(
        "UPDATE public.products p SET "
        "used_count = COALESCE((SELECT count(*) FROM public.used_units u WHERE u.product_id = p.id AND u.is_available = true), 0), "
        "min_used_price = COALESCE((SELECT min(u.price) FROM public.used_units u WHERE u.product_id = p.id AND u.is_available = true), 0);"
    )

    (SCRATCH_DIR / "seed_batch_1_taxonomies.sql").write_text("\n".join(b1_lines), encoding="utf-8")
    (SCRATCH_DIR / "seed_batch_2_products_a.sql").write_text("\n".join(b2_lines), encoding="utf-8")
    (SCRATCH_DIR / "seed_batch_3_products_b.sql").write_text("\n".join(b3_lines), encoding="utf-8")
    (SCRATCH_DIR / "seed_batch_4_variants_used.sql").write_text("\n".join(b4_lines), encoding="utf-8")

    combined = "\n\n".join(b1_lines + b2_lines + b3_lines + b4_lines)
    (OUT_DIR / "05_full_real_catalog_seed.sql").write_text(combined, encoding="utf-8")

    # Summary stats
    from collections import Counter
    counts = Counter(p["product_type"] for p in valid_details)
    print("FINAL SUMMARY:")
    print("  Products by type:", dict(counts))
    print("  Total products:", len(valid_details))
    print("  Total used units:", sum(len(p["used_units"]) for p in valid_details))
    print("  Saved SQL batches in scratch/ and supabase/05_full_real_catalog_seed.sql")


if __name__ == "__main__":
    main()
