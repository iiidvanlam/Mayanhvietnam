import os
import subprocess
import html
from pathlib import Path
from PIL import Image, ImageOps

SVG_DIR = Path("d:/MayAnh/bao_cao/so_do/svg")
PNG_DIR = Path("d:/MayAnh/bao_cao/so_do")
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"

SVG_DIR.mkdir(parents=True, exist_ok=True)
PNG_DIR.mkdir(parents=True, exist_ok=True)

FONT = "Segoe UI, Arial, sans-serif"

def esc(s):
    return html.escape(str(s), quote=True)

def svg_wrap(w, h, body, extra_defs=""):
    return f'''<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">
  <defs>
    <marker id="arrow-open" viewBox="0 0 12 10" refX="10" refY="5" markerWidth="9" markerHeight="9" orient="auto-start-reverse">
      <path d="M 1 1 L 10 5 L 1 9" fill="none" stroke="#222222" stroke-width="1.3"/>
    </marker>
    <marker id="arrow-solid" viewBox="0 0 12 10" refX="10" refY="5" markerWidth="9" markerHeight="9" orient="auto-start-reverse">
      <path d="M 1 1 L 10 5 L 1 9 Z" fill="#222222"/>
    </marker>
    <marker id="gen-hollow" viewBox="0 0 14 12" refX="13" refY="6" markerWidth="12" markerHeight="10" orient="auto-start-reverse">
      <path d="M 1 1 L 13 6 L 1 11 Z" fill="#FFFFFF" stroke="#222222" stroke-width="1.3"/>
    </marker>
    <marker id="comp-diamond" viewBox="0 0 16 10" refX="1" refY="5" markerWidth="13" markerHeight="9" orient="auto">
      <path d="M 1 5 L 8 1 L 15 5 L 8 9 Z" fill="#222222" stroke="#222222" stroke-width="1.1"/>
    </marker>
    <marker id="agg-diamond" viewBox="0 0 16 10" refX="1" refY="5" markerWidth="13" markerHeight="9" orient="auto">
      <path d="M 1 5 L 8 1 L 15 5 L 8 9 Z" fill="#FFFFFF" stroke="#222222" stroke-width="1.2"/>
    </marker>
    <!-- Crow's foot markers for ERD -->
    <marker id="cf-one" viewBox="0 0 14 14" refX="12" refY="7" markerWidth="11" markerHeight="11" orient="auto-start-reverse">
      <line x1="8" y1="2" x2="8" y2="12" stroke="#334155" stroke-width="1.5"/>
      <line x1="11" y1="2" x2="11" y2="12" stroke="#334155" stroke-width="1.5"/>
    </marker>
    <marker id="cf-zero-one" viewBox="0 0 18 14" refX="16" refY="7" markerWidth="14" markerHeight="11" orient="auto-start-reverse">
      <circle cx="5" cy="7" r="3.2" fill="#FFFFFF" stroke="#334155" stroke-width="1.4"/>
      <line x1="12" y1="2" x2="12" y2="12" stroke="#334155" stroke-width="1.5"/>
    </marker>
    <marker id="cf-many" viewBox="0 0 18 14" refX="16" refY="7" markerWidth="14" markerHeight="11" orient="auto-start-reverse">
      <circle cx="4.5" cy="7" r="3" fill="#FFFFFF" stroke="#334155" stroke-width="1.3"/>
      <line x1="9" y1="7" x2="16" y2="2" stroke="#334155" stroke-width="1.4"/>
      <line x1="9" y1="7" x2="16" y2="7" stroke="#334155" stroke-width="1.4"/>
      <line x1="9" y1="7" x2="16" y2="12" stroke="#334155" stroke-width="1.4"/>
    </marker>
    <marker id="cf-one-many" viewBox="0 0 18 14" refX="16" refY="7" markerWidth="14" markerHeight="11" orient="auto-start-reverse">
      <line x1="6" y1="2" x2="6" y2="12" stroke="#334155" stroke-width="1.5"/>
      <line x1="9" y1="7" x2="16" y2="2" stroke="#334155" stroke-width="1.4"/>
      <line x1="9" y1="7" x2="16" y2="7" stroke="#334155" stroke-width="1.4"/>
      <line x1="9" y1="7" x2="16" y2="12" stroke="#334155" stroke-width="1.4"/>
    </marker>
    {extra_defs}
  </defs>
  <rect x="0" y="0" width="{w}" height="{h}" fill="#FFFFFF"/>
  {body}
</svg>'''

def text_lines(x, y, lines, size=12, weight="normal", color="#111111", anchor="middle", line_h=16, italic=False):
    style = f'font-family="{FONT}" font-size="{size}" font-weight="{weight}" fill="{color}" text-anchor="{anchor}"'
    if italic:
        style += ' font-style="italic"'
    out = []
    start_y = y - (len(lines) - 1) * line_h / 2.0
    for i, ln in enumerate(lines):
        out.append(f'<text x="{x}" y="{start_y + i*line_h:.1f}" {style}>{esc(ln)}</text>')
    return "\n".join(out)

def stick_actor(cx, cy, label_lines):
    # Classic StarUML stick figure actor
    parts = [
        f'<circle cx="{cx}" cy="{cy - 24}" r="10" fill="#FFFCE8" stroke="#222222" stroke-width="1.35"/>',
        f'<line x1="{cx}" y1="{cy - 14}" x2="{cx}" y2="{cy + 10}" stroke="#222222" stroke-width="1.35"/>',
        f'<line x1="{cx - 16}" y1="{cy - 5}" x2="{cx + 16}" y2="{cy - 5}" stroke="#222222" stroke-width="1.35"/>',
        f'<line x1="{cx}" y1="{cy + 10}" x2="{cx - 13}" y2="{cy + 28}" stroke="#222222" stroke-width="1.35"/>',
        f'<line x1="{cx}" y1="{cy + 10}" x2="{cx + 13}" y2="{cy + 28}" stroke="#222222" stroke-width="1.35"/>',
        text_lines(cx, cy + 45 + (len(label_lines)-1)*6, label_lines, size=12.5, weight="bold", color="#111111", line_h=16)
    ]
    return "\n".join(parts)

def uc_ellipse(cx, cy, rx, ry, lines):
    return (
        f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="#FFFCE8" stroke="#222222" stroke-width="1.25"/>\n'
        + text_lines(cx, cy + 4, lines, size=11.5, weight="normal", color="#111111", line_h=15)
    )

def uml_frame(x, y, w, h, tag_text):
    tw = max(180, len(tag_text) * 7.4 + 28)
    return f'''
    <rect x="{x}" y="{y}" width="{w}" height="{h}" fill="#FFFFFF" stroke="#222222" stroke-width="1.3"/>
    <polygon points="{x},{y} {x+tw},{y} {x+tw},{y+16} {x+tw-10},{y+26} {x},{y+26}" fill="#F3F5F8" stroke="#222222" stroke-width="1.2"/>
    <text x="{x+10}" y="{y+17}" font-family="{FONT}" font-size="12" font-weight="bold" fill="#111111">{esc(tag_text)}</text>
    '''

def render_svg_to_png(svg_path: Path, png_path: Path, width: int, height: int, scale: float = 3.0):
    html_file = svg_path.with_suffix(".html")
    svg_text = svg_path.read_text(encoding="utf-8")
    html_content = f"""<!DOCTYPE html>
<html><head><meta charset="utf-8">
<style>
  html, body {{ margin: 0; padding: 0; background: #FFFFFF; width: {width}px; height: {height}px; overflow: hidden; }}
  svg {{ display: block; width: {width}px; height: {height}px; }}
</style></head>
<body>{svg_text}</body></html>"""
    html_file.write_text(html_content, encoding="utf-8")
    cmd = [
        CHROME,
        "--headless=new",
        "--disable-gpu",
        "--hide-scrollbars",
        f"--force-device-scale-factor={scale}",
        f"--window-size={width},{height}",
        f"--screenshot={str(png_path)}",
        html_file.as_uri()
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    html_file.unlink(missing_ok=True)
    if res.returncode != 0 or not png_path.exists():
        raise RuntimeError(f"Chrome render failed for {svg_path.name}: {res.stderr}")
    # Ensure exact clean white margin without extra blank strips
    img = Image.open(png_path).convert("RGB")
    img.save(png_path, dpi=(300, 300))
    print(f"Rendered {png_path.name}: {img.size[0]}x{img.size[1]} px")

# ============================================================================
# DIAGRAM 01: KIẾN TRÚC PHÂN TẦNG & TRIỂN KHAI HỆ THỐNG (UML DEPLOYMENT/LAYERED)
# ============================================================================
def build_01_architecture():
    W, H = 1240, 860
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "dep Kiến trúc phân tầng & Triển khai Phần mềm Desktop Máy Ảnh Việt Nam"))

    # Outer Windows Machine 3D UML Node
    nx, ny, nw, nh = 46, 62, W - 92, H - 96
    b.append(f'<polygon points="{nx},{ny} {nx+12},{ny-10} {nx+nw+12},{ny-10} {nx+nw},{ny}" fill="#E9EEF4" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<polygon points="{nx+nw},{ny} {nx+nw+12},{ny-10} {nx+nw+12},{ny+nh-10} {nx+nw},{ny+nh}" fill="#DCE3EC" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<rect x="{nx}" y="{ny}" width="{nw}" height="{nh}" fill="#FAFBFC" stroke="#222222" stroke-width="1.3"/>')
    b.append(text_lines(nx + nw/2, ny + 22, ["«device» Máy tính Windows (Vận hành 100% Offline)"], size=13, weight="bold", color="#111111"))

    # JVM Execution Environment Container
    jx, jy, jw, jh = 74, 104, W - 156, 476
    b.append(f'<rect x="{jx}" y="{jy}" width="{jw}" height="{jh}" fill="#FFFFFF" stroke="#334155" stroke-width="1.3" stroke-dasharray="none"/>')
    b.append(f'<rect x="{jx}" y="{jy}" width="{jw}" height="28" fill="#E6EEF7" stroke="#334155" stroke-width="1.2"/>')
    b.append(text_lines(jx + jw/2, jy + 18, ["«executionEnvironment» Java 17 Runtime (JVM) — Ứng dụng Desktop (desktop-app · 47 lớp Java)"], size=12.5, weight="bold", color="#111111"))

    def layer_box(x, y, w, h, title, cols):
        out = [
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="#FFFCE8" stroke="#222222" stroke-width="1.2"/>',
            f'<rect x="{x}" y="{y}" width="{w}" height="25" fill="#F4ECC8" stroke="#222222" stroke-width="1.1"/>',
            f'<text x="{x+12}" y="{y+17}" font-family="{FONT}" font-size="12" font-weight="bold" fill="#111111">{esc(title)}</text>'
        ]
        cw = (w - 20 - (len(cols)-1)*12) / len(cols)
        for i, (ctitle, citems) in enumerate(cols):
            cx = x + 10 + i*(cw + 12)
            cy = y + 34
            ch = h - 44
            out.append(f'<rect x="{cx}" y="{cy}" width="{cw}" height="{ch}" fill="#FFFFFF" stroke="#555555" stroke-width="1"/>')
            out.append(f'<text x="{cx+cw/2}" y="{cy+17}" font-family="{FONT}" font-size="11.5" font-weight="bold" fill="#111111" text-anchor="middle">{esc(ctitle)}</text>')
            out.append(f'<line x1="{cx}" y1="{cy+23}" x2="{cx+cw}" y2="{cy+23}" stroke="#888888" stroke-width="0.8"/>')
            for j, it in enumerate(citems):
                out.append(f'<text x="{cx+10}" y="{cy+40 + j*16}" font-family="{FONT}" font-size="11" fill="#222222">• {esc(it)}</text>')
        return "\n".join(out)

    # Layer 1: Presentation
    b.append(layer_box(jx + 18, jy + 40, jw - 36, 152,
        "1. Tầng Trình diễn (Presentation Layer — Thuần Java Swing + FlatLaf 3.5.4 + Java2D)",
        [
            ("Khung ứng dụng & Tiện ích đồ họa", [
                "DesktopApplication, MainFrame, ForgotPasswordDialog",
                "FeaturePanel, CrudPanel<T>, FormDialog",
                "Ui, NavIcons (vector), BarChart, QrCodeBox"
            ]),
            ("Phân hệ Mua sắm (Guest / Customer)", [
                "HomePanel (Banner, Flash Sale), ShopPanel",
                "ProductDetailDialog, CompareDialog (3 SP)",
                "CartPanel, OrderSuccessDialog, MyOrdersPanel"
            ]),
            ("Phân hệ Vận hành & Quản trị (Staff / Admin)", [
                "DashboardPanel (KPI + Biểu đồ 6/12 tháng)",
                "PosPanel (Bán tại quầy + In HĐ), OrderPanel",
                "ProductPanel, UsedUnitsPanel, Danh mục/Hãng/CN"
            ])
        ]))

    # Layer 2: Application & State
    b.append(layer_box(jx + 18, jy + 214, jw - 36, 110,
        "2. Tầng Điều phối & Trạng thái Ứng dụng (Application, Concurrency & Cache Layer)",
        [
            ("Điều phối bất đồng bộ (EDT Safe)", [
                "AppContext.runAsync() dùng SwingWorker",
                "Tách luồng truy vấn CSDL khỏi giao diện"
            ]),
            ("Trạng thái phiên & Mua sắm cục bộ", [
                "UserSession (guest/customer/staff/admin)",
                "StoreState (so sánh 3 SP, xem gần đây, giỏ)"
            ]),
            ("Giải mã & Cache ảnh đa luồng", [
                "ImageStore (LRU 64 ảnh / 128 icon, 4 luồng)",
                "TwelveMonkeys ImageIO (WebP / JPG / PNG)"
            ])
        ]))

    # Layer 3: Data Access
    b.append(layer_box(jx + 18, jy + 346, jw - 36, 114,
        "3. Tầng Truy cập Dữ liệu & Bảo mật (Data Access Layer — JDBC + PBKDF2 + Models)",
        [
            ("Cấu hình & Kết nối JDBC", [
                "DatabaseConfig (đọc local.properties)",
                "JDBC Driver: mysql-connector-j 8.4.0"
            ]),
            ("DatabaseClient (2.207 dòng · ACID)", [
                "PreparedStatement & CallableStatement",
                "Transaction (FOR UPDATE) + PBKDF2 / OTP"
            ]),
            ("Lớp Thực thể & JSON (Gson 2.11.0)", [
                "Product, ProductVariant, UsedUnit, Order",
                "OrderItem, CartItem, Customer, Category, Brand"
            ])
        ]))

    # Downward dependency arrows between layers
    for ay in [jy + 192, jy + 324]:
        for ax in [jx + 260, jx + jw/2, jx + jw - 260]:
            b.append(f'<line x1="{ax}" y1="{ay}" x2="{ax}" y2="{ay+22}" stroke="#222222" stroke-width="1.3" marker-end="url(#arrow-solid)"/>')

    # Bottom Node 1: MySQL / MariaDB
    dx, dy, dw, dh = 74, 636, 620, 178
    b.append(f'<rect x="{dx}" y="{dy}" width="{dw}" height="{dh}" fill="#FFFFFF" stroke="#222222" stroke-width="1.3"/>')
    b.append(f'<rect x="{dx}" y="{dy}" width="{dw}" height="28" fill="#DCE8F5" stroke="#222222" stroke-width="1.2"/>')
    b.append(text_lines(dx + dw/2, dy + 18, ["«database» XAMPP MariaDB 10.4 / MySQL (127.0.0.1:3307 — CSDL: mayanh_vietnam)"], size=12, weight="bold"))
    db_lines = [
        "• 13 Bảng chuẩn hóa InnoDB (utf8mb4_unicode_ci): users, categories, brands, branches,",
        "  products (101 SP / 77 bán), product_variants, used_units (83 máy / 73 sẵn),",
        "  wishlists, cart_items, orders, order_items, payment_transactions, password_resets.",
        "• 4 Triggers nghiệp vụ: trg_used_units_after_insert/update/delete,",
        "  trg_orders_enforce_deposit_before_shipping (chặn giao khi chưa nhận cọc).",
        "• 3 Stored Procedures: sp_sync_product_used_stats, sp_get_admin_dashboard_stats,",
        "  sp_confirm_order_deposit (ghi lịch sử giao dịch & cập nhật trạng thái đơn)."
    ]
    for i, ln in enumerate(db_lines):
        b.append(f'<text x="{dx+14}" y="{dy+48 + i*18}" font-family="{FONT}" font-size="11.2" fill="#1E293B">{esc(ln)}</text>')

    # Bottom Node 2: Local Assets Storage
    fx, fy, fw, fh = 730, 636, 428, 178
    b.append(f'<rect x="{fx}" y="{fy}" width="{fw}" height="{fh}" fill="#FFFFFF" stroke="#222222" stroke-width="1.3"/>')
    b.append(f'<rect x="{fx}" y="{fy}" width="{fw}" height="28" fill="#E8F0E5" stroke="#222222" stroke-width="1.2"/>')
    b.append(text_lines(fx + fw/2, fy + 18, ["«artifact» Kho Tài nguyên Cục bộ (Local Storage)"], size=12, weight="bold"))
    fs_lines = [
        "• desktop-app/assets/images/: 205 hình ảnh sản phẩm",
        "  thật (.webp / .jpg / .png) không phụ thuộc Internet.",
        "• desktop-app/assets/images/uploads/: Lưu ảnh mới",
        "  khi Quản trị viên tải ảnh từ máy tính trong ProductDialog.",
        "• local.properties: Cấu hình DB_HOST, DB_PORT,",
        "  DB_NAME, DB_USER, DB_PASSWORD linh hoạt.",
        "• start-app.bat / start-mysql.bat: Khởi chạy 1 chạm."
    ]
    for i, ln in enumerate(fs_lines):
        b.append(f'<text x="{fx+14}" y="{fy+48 + i*18}" font-family="{FONT}" font-size="11.2" fill="#1E293B">{esc(ln)}</text>')

    # Connectors from JVM to MySQL and Local Storage
    b.append(f'<line x1="384" y1="{jy+jh}" x2="384" y2="{dy}" stroke="#222222" stroke-width="1.4" marker-end="url(#arrow-solid)" marker-start="url(#arrow-solid)"/>')
    b.append(f'<rect x="244" y="{jy+jh+12}" width="280" height="32" fill="#FFFFFF" stroke="#94A3B8" stroke-width="0.9"/>')
    b.append(text_lines(384, jy+jh+28, ["TCP/IP · JDBC (jdbc:mysql://127.0.0.1:3307)", "PreparedStatement / CallableStatement / ACID"], size=10.5, color="#111111", line_h=13))

    b.append(f'<line x1="944" y1="{jy+jh}" x2="944" y2="{fy}" stroke="#222222" stroke-width="1.4" marker-end="url(#arrow-solid)" marker-start="url(#arrow-solid)"/>')
    b.append(f'<rect x="810" y="{jy+jh+12}" width="268" height="32" fill="#FFFFFF" stroke="#94A3B8" stroke-width="0.9"/>')
    b.append(text_lines(944, jy+jh+28, ["Local File I/O (java.nio.file + ImageIO)", "Đọc/Ghi ảnh cục bộ & tệp local.properties"], size=10.5, color="#111111", line_h=13))

    svg_path = SVG_DIR / "01_kien_truc_he_thong.svg"
    png_path = PNG_DIR / "01_kien_truc_he_thong.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

# ============================================================================
# DIAGRAM 02: SƠ ĐỒ USE CASE TỔNG QUÁT (4 ACTORS + SYSTEM BOUNDARY)
# ============================================================================
def build_02_usecase_overall():
    W, H = 1280, 860
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "uc Sơ đồ Use Case tổng quát — Hệ thống Desktop Máy Ảnh Việt Nam"))

    # System Boundary
    bx, by, bw, bh = 230, 62, 820, 760
    b.append(f'<rect x="{bx}" y="{by}" width="{bw}" height="{bh}" fill="#FFFFFF" stroke="#222222" stroke-width="1.4"/>')
    b.append(f'<rect x="{bx}" y="{by}" width="{bw}" height="30" fill="#F1F5F9" stroke="#222222" stroke-width="1.2"/>')
    b.append(text_lines(bx + bw/2, by + 20, ["Hệ thống Phần mềm Desktop Máy Ảnh Việt Nam (Java Swing + MySQL)"], size=13, weight="bold"))

    # 4 Actors
    # Left: Guest (top), Customer (bottom) -> Customer generalizes Guest
    ax_l = 96
    ay_guest = 230
    ay_cust = 610
    b.append(stick_actor(ax_l, ay_guest, ["Khách vãng lai", "(Guest)"]))
    b.append(stick_actor(ax_l, ay_cust, ["Khách hàng", "(Customer)"]))
    # Generalization arrow: Customer -> Guest
    b.append(f'<line x1="{ax_l}" y1="{ay_cust - 44}" x2="{ax_l}" y2="{ay_guest + 74}" stroke="#222222" stroke-width="1.35" marker-end="url(#gen-hollow)"/>')

    # Right: Staff (top), Admin (bottom) -> Admin generalizes Staff
    ax_r = 1184
    ay_staff = 230
    ay_admin = 610
    b.append(stick_actor(ax_r, ay_staff, ["Nhân viên", "(Staff)"]))
    b.append(stick_actor(ax_r, ay_admin, ["Quản trị viên", "(Admin)"]))
    b.append(f'<line x1="{ax_r}" y1="{ay_admin - 44}" x2="{ax_r}" y2="{ay_staff + 74}" stroke="#222222" stroke-width="1.35" marker-end="url(#gen-hollow)"/>')

    # Subtle section dividers inside system boundary (pure academic grouping)
    b.append(f'<line x1="{bx+bw/2}" y1="{by+30}" x2="{bx+bw/2}" y2="{by+bh}" stroke="#CBD5E1" stroke-width="1" stroke-dasharray="5,4"/>')
    b.append(text_lines(bx + bw*0.25, by + 50, ["Phân hệ Mua sắm (Shopper)"], size=11.5, weight="bold", color="#475569"))
    b.append(text_lines(bx + bw*0.75, by + 50, ["Phân hệ Bán hàng & Quản trị (Back-office)"], size=11.5, weight="bold", color="#475569"))

    # Left column Use Cases (Guest: top 6, Customer: bottom 4)
    cx_l = bx + 205
    uc_left_guest = [
        (145, ["Xem Trang chủ, Hero Banner", "& Flash Sale đếm ngược"]),
        (215, ["Tìm kiếm, lọc sản phẩm", "theo danh mục / hãng / giá"]),
        (285, ["Xem chi tiết SP, thông số,", "biến thể & máy cũ tại chi nhánh"]),
        (355, ["So sánh sản phẩm", "(tối đa 3 sản phẩm)"]),
        (425, ["Quản lý Giỏ hàng, Đặt hàng", "& Thanh toán cọc mã QR"]),
        (495, ["Xem danh sách chi nhánh", "cửa hàng Máy Ảnh Việt Nam"]),
    ]
    uc_left_cust = [
        (575, ["Đăng ký, Đăng nhập & Quên MK", "(PBKDF2-SHA256 & OTP 6 số)"]),
        (645, ["Quản lý Yêu thích & Giỏ hàng", "đồng bộ trên CSDL MySQL"]),
        (715, ["Theo dõi Đơn hàng, Trả cọc QR", "& Tự hủy đơn chờ xác nhận"]),
        (780, ["Cập nhật hồ sơ cá nhân", "& Đổi mật khẩu đăng nhập"]),
    ]

    # Right column Use Cases (Staff: top 5, Admin: bottom 5)
    cx_r = bx + 615
    uc_right_staff = [
        (145, ["Đăng nhập, Quên/Đổi mật khẩu", "& Cập nhật hồ sơ cá nhân"]),
        (215, ["Bán hàng tại quầy (POS)", "hàng mới/máy cũ & In hóa đơn"]),
        (285, ["Xử lý đơn hàng, Xác nhận cọc", "& Hủy đơn hoàn tồn kho"]),
        (355, ["Tra cứu kho Sản phẩm,", "Kho máy cũ & Khách hàng"]),
        (425, ["Xuất danh sách đơn hàng,", "sản phẩm, máy cũ ra CSV"]),
    ]
    uc_right_admin = [
        (510, ["Xem Dashboard Tổng quan,", "Biểu đồ doanh thu & Top 5"]),
        (580, ["Quản lý CRUD Sản phẩm,", "tải ảnh cục bộ & Biến thể"]),
        (650, ["Quản lý Kho máy cũ", "(Trigger đồng bộ SL & giá)"]),
        (715, ["Quản lý Danh mục cha-con,", "Thương hiệu & Chi nhánh"]),
        (780, ["Quản lý Khách/NS, Tạo TK,", "Phân quyền & Đặt lại mật khẩu"]),
    ]

    rx, ry = 152, 26
    # Draw lines first (under ellipses)
    for y, _ in uc_left_guest:
        b.append(f'<line x1="{ax_l+24}" y1="{ay_guest-4}" x2="{cx_l - rx}" y2="{y}" stroke="#333333" stroke-width="1.15"/>')
    for y, _ in uc_left_cust:
        b.append(f'<line x1="{ax_l+24}" y1="{ay_cust-4}" x2="{cx_l - rx}" y2="{y}" stroke="#333333" stroke-width="1.15"/>')
    for y, _ in uc_right_staff:
        b.append(f'<line x1="{ax_r-24}" y1="{ay_staff-4}" x2="{cx_r + rx}" y2="{y}" stroke="#333333" stroke-width="1.15"/>')
    for y, _ in uc_right_admin:
        b.append(f'<line x1="{ax_r-24}" y1="{ay_admin-4}" x2="{cx_r + rx}" y2="{y}" stroke="#333333" stroke-width="1.15"/>')

    # Draw ellipses on top
    for y, lines in uc_left_guest + uc_left_cust:
        b.append(uc_ellipse(cx_l, y, rx, ry, lines))
    for y, lines in uc_right_staff + uc_right_admin:
        b.append(uc_ellipse(cx_r, y, rx, ry, lines))

    svg_path = SVG_DIR / "02_usecase_tong_quat.svg"
    png_path = PNG_DIR / "02_usecase_tong_quat.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

# ============================================================================
# DIAGRAM 03: SƠ ĐỒ USE CASE CHI TIẾT («include» & «extend» NGHIỆP VỤ CHÍNH)
# ============================================================================
def build_03_usecase_detailed():
    W, H = 1360, 820
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "uc Sơ đồ Use Case chi tiết — Phân rã Mua sắm, Đặt cọc & Xử lý đơn hàng"))

    # Two clean side-by-side subsystem boundaries with generous channels for <<include>>/<<extend>>
    b.append(f'<rect x="165" y="64" width="490" height="718" fill="#FFFFFF" stroke="#222222" stroke-width="1.35"/>')
    b.append(f'<rect x="165" y="64" width="490" height="28" fill="#F1F5F9" stroke="#222222" stroke-width="1.2"/>')
    b.append(text_lines(410, 82, ["Phân hệ Mua sắm & Đặt hàng trực tuyến"], size=12.5, weight="bold"))

    b.append(f'<rect x="680" y="64" width="510" height="718" fill="#FFFFFF" stroke="#222222" stroke-width="1.35"/>')
    b.append(f'<rect x="680" y="64" width="510" height="28" fill="#F1F5F9" stroke="#222222" stroke-width="1.2"/>')
    b.append(text_lines(935, 82, ["Phân hệ POS, Xử lý đơn & Kho máy cũ"], size=12.5, weight="bold"))

    # Actors
    b.append(stick_actor(84, 390, ["Khách hàng /", "Khách vãng lai"]))
    b.append(stick_actor(1272, 260, ["Nhân viên", "(Staff)"]))
    b.append(stick_actor(1272, 590, ["Quản trị viên", "(Admin)"]))
    b.append(f'<line x1="1272" y1="546" x2="1272" y2="336" stroke="#222222" stroke-width="1.35" marker-end="url(#gen-hollow)"/>')

    def rel_arrow(x1, y1, x2, y2, stereotype, lx=None, ly=None):
        mx = lx if lx is not None else (x1 + x2) / 2
        my = ly if ly is not None else (y1 + y2) / 2 - 6
        return (
            f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="#333333" stroke-width="1.15" stroke-dasharray="5,4" marker-end="url(#arrow-open)"/>\n'
            f'<rect x="{mx-34}" y="{my-9}" width="68" height="14" fill="#FFFFFF" opacity="0.94"/>\n'
            f'<text x="{mx}" y="{my+2}" font-family="{FONT}" font-size="10.5" font-style="italic" fill="#334155" text-anchor="middle">{esc(stereotype)}</text>'
        )

    # --- LEFT SUBSYSTEM ---
    uc_view  = (280, 220, 92, 26)
    uc_order = (280, 550, 92, 26)
    uc_zoom  = (542, 145, 96, 23)
    uc_cmp   = (542, 220, 96, 23)
    uc_used  = (542, 295, 96, 23)
    uc_stock = (542, 445, 96, 24)
    uc_dep   = (542, 525, 96, 24)
    uc_qr    = (542, 615, 96, 24)
    uc_tx    = (542, 715, 96, 24)

    b.append(f'<line x1="108" y1="382" x2="{uc_view[0]-uc_view[2]}" y2="{uc_view[1]}" stroke="#333333" stroke-width="1.2"/>')
    b.append(f'<line x1="108" y1="398" x2="{uc_order[0]-uc_order[2]}" y2="{uc_order[1]}" stroke="#333333" stroke-width="1.2"/>')

    b.append(rel_arrow(uc_zoom[0]-uc_zoom[2], uc_zoom[1], uc_view[0]+uc_view[2]-4, uc_view[1]-10, "«extend»", 408, 174))
    b.append(rel_arrow(uc_cmp[0]-uc_cmp[2], uc_cmp[1], uc_view[0]+uc_view[2], uc_view[1], "«extend»", 409, 212))
    b.append(rel_arrow(uc_used[0]-uc_used[2], uc_used[1], uc_view[0]+uc_view[2]-4, uc_view[1]+10, "«extend»", 408, 266))

    b.append(rel_arrow(uc_order[0]+uc_order[2]-6, uc_order[1]-12, uc_stock[0]-uc_stock[2], uc_stock[1], "«include»", 408, 486))
    b.append(rel_arrow(uc_order[0]+uc_order[2], uc_order[1]-2, uc_dep[0]-uc_dep[2], uc_dep[1], "«include»", 409, 530))
    b.append(rel_arrow(uc_qr[0]-uc_qr[2], uc_qr[1], uc_order[0]+uc_order[2]-6, uc_order[1]+12, "«extend»", 408, 592))
    b.append(rel_arrow(uc_qr[0], uc_qr[1]+uc_qr[3], uc_tx[0], uc_tx[1]-uc_tx[3], "«include»", 580, 666))

    b.append(uc_ellipse(*uc_view, ["Xem chi tiết sản phẩm", "& chọn biến thể / giá kép"]))
    b.append(uc_ellipse(*uc_order, ["Đặt hàng từ Giỏ hàng", "(Transaction MySQL)"]))
    b.append(uc_ellipse(*uc_zoom, ["Phóng to ảnh & Xem", "Video đánh giá"]))
    b.append(uc_ellipse(*uc_cmp, ["Thêm vào So sánh", "(tối đa 3 sản phẩm)"]))
    b.append(uc_ellipse(*uc_used, ["Chọn mua Máy cũ", "theo từng chi nhánh"]))
    b.append(uc_ellipse(*uc_stock, ["Khóa dòng kiểm tra", "& trừ tồn kho (FOR UPDATE)"]))
    b.append(uc_ellipse(*uc_dep, ["Tính tiền cọc theo bậc", "(10% / 15% / 20%)"]))
    b.append(uc_ellipse(*uc_qr, ["Thanh toán cọc qua", "Mã QR nội bộ (Java2D)"]))
    b.append(uc_ellipse(*uc_tx, ["Ghi lịch sử thanh toán", "(sp_confirm_order_deposit)"]))

    # --- RIGHT SUBSYSTEM ---
    uc_pos = (1076, 185, 96, 25)
    uc_ord = (1076, 375, 96, 25)
    uc_man = (1076, 515, 96, 25)
    uc_inv = (1076, 675, 96, 25)

    uc_print  = (792, 145, 94, 23)
    uc_pos_db = (792, 225, 94, 23)
    uc_trg    = (792, 338, 94, 24)
    uc_cancel = (792, 425, 94, 24)
    uc_tx2    = (792, 515, 94, 24)
    uc_sync   = (792, 675, 94, 25)

    b.append(f'<line x1="1248" y1="252" x2="{uc_pos[0]+uc_pos[2]}" y2="{uc_pos[1]}" stroke="#333333" stroke-width="1.2"/>')
    b.append(f'<line x1="1248" y1="264" x2="{uc_ord[0]+uc_ord[2]}" y2="{uc_ord[1]}" stroke="#333333" stroke-width="1.2"/>')
    b.append(f'<line x1="1248" y1="274" x2="{uc_man[0]+uc_man[2]}" y2="{uc_man[1]}" stroke="#333333" stroke-width="1.2"/>')
    b.append(f'<line x1="1248" y1="590" x2="{uc_inv[0]+uc_inv[2]}" y2="{uc_inv[1]}" stroke="#333333" stroke-width="1.2"/>')

    b.append(rel_arrow(uc_print[0]+uc_print[2], uc_print[1], uc_pos[0]-uc_pos[2]+4, uc_pos[1]-10, "«extend»", 933, 152))
    b.append(rel_arrow(uc_pos[0]-uc_pos[2]+4, uc_pos[1]+10, uc_pos_db[0]+uc_pos_db[2], uc_pos_db[1], "«include»", 933, 218))
    b.append(rel_arrow(uc_ord[0]-uc_ord[2]+4, uc_ord[1]-8, uc_trg[0]+uc_trg[2], uc_trg[1], "«include»", 933, 347))
    b.append(rel_arrow(uc_cancel[0]+uc_cancel[2], uc_cancel[1], uc_ord[0]-uc_ord[2]+4, uc_ord[1]+10, "«extend»", 933, 412))
    b.append(rel_arrow(uc_man[0]-uc_man[2], uc_man[1], uc_tx2[0]+uc_tx2[2], uc_tx2[1], "«include»", 933, 506))
    b.append(rel_arrow(uc_inv[0]-uc_inv[2], uc_inv[1], uc_sync[0]+uc_sync[2], uc_sync[1], "«include»", 933, 666))

    b.append(uc_ellipse(*uc_pos, ["Lập hóa đơn bán hàng", "tại quầy (POS)"]))
    b.append(uc_ellipse(*uc_ord, ["Cập nhật trạng thái", "đơn hàng (OrderPanel)"]))
    b.append(uc_ellipse(*uc_man, ["Xác nhận đã nhận tiền cọc", "thủ công tại quầy"]))
    b.append(uc_ellipse(*uc_inv, ["Thêm/Sửa/Xóa Kho máy cũ", "& Sản phẩm (CRUD)"]))

    b.append(uc_ellipse(*uc_print, ["In hóa đơn bán hàng", "(JTextArea.print)"]))
    b.append(uc_ellipse(*uc_pos_db, ["Trừ kho hàng mới /", "đánh dấu máy cũ đã bán"]))
    b.append(uc_ellipse(*uc_trg, ["Kiểm tra đã cọc trước giao", "(Trigger BEFORE UPDATE)"]))
    b.append(uc_ellipse(*uc_cancel, ["Hủy đơn hàng & Tự động", "hoàn tồn kho / máy cũ"]))
    b.append(uc_ellipse(*uc_tx2, ["Thực thi Stored Procedure", "sp_confirm_order_deposit"]))
    b.append(uc_ellipse(*uc_sync, ["Trigger tự đồng bộ", "used_count & min_used_price"]))

    svg_path = SVG_DIR / "03_usecase_mua_hang_va_ban_hang.svg"
    png_path = PNG_DIR / "03_usecase_mua_hang_va_ban_hang.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

# ============================================================================
# DIAGRAM 09: SƠ ĐỒ LỚP CHI TIẾT (UML 2.5 CLASS DIAGRAM)
# ============================================================================
def class_box(x, y, w, stereotype, name, attrs, methods, hdr_fill="#FFF9DB", abstract=False):
    lh = 15.0
    h_hdr = 36 if stereotype else 26
    h_attr = max(12, len(attrs)*lh + 10) if attrs else 0
    h_meth = max(12, len(methods)*lh + 10) if methods else 0
    total_h = h_hdr + h_attr + h_meth
    out = [
        f'<rect x="{x}" y="{y}" width="{w}" height="{total_h}" fill="#FFFFFF" stroke="#222222" stroke-width="1.3"/>',
        f'<rect x="{x}" y="{y}" width="{w}" height="{h_hdr}" fill="{hdr_fill}" stroke="#222222" stroke-width="1.3"/>'
    ]
    if stereotype:
        out.append(f'<text x="{x+w/2}" y="{y+13.5}" font-family="{FONT}" font-size="10" fill="#475569" text-anchor="middle">{esc(stereotype)}</text>')
        italic_attr = ' font-style="italic"' if abstract else ''
        out.append(f'<text x="{x+w/2}" y="{y+29}" font-family="{FONT}" font-size="12.2" font-weight="bold"{italic_attr} fill="#111111" text-anchor="middle">{esc(name)}</text>')
    else:
        italic_attr = ' font-style="italic"' if abstract else ''
        out.append(f'<text x="{x+w/2}" y="{y+17.5}" font-family="{FONT}" font-size="12.2" font-weight="bold"{italic_attr} fill="#111111" text-anchor="middle">{esc(name)}</text>')
    cy = y + h_hdr
    if attrs:
        for i, a in enumerate(attrs):
            out.append(f'<text x="{x+7}" y="{cy + 14.5 + i*lh}" font-family="{FONT}" font-size="10.6" fill="#1E293B">{esc(a)}</text>')
        cy += h_attr
    if methods:
        out.append(f'<line x1="{x}" y1="{cy}" x2="{x+w}" y2="{cy}" stroke="#222222" stroke-width="1.1"/>')
        for i, m in enumerate(methods):
            out.append(f'<text x="{x+7}" y="{cy + 14.5 + i*lh}" font-family="{FONT}" font-size="10.6" fill="#1E293B">{esc(m)}</text>')
    return "\n".join(out), total_h

def build_09_class_diagram():
    W, H = 1480, 1050
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "class Sơ đồ Lớp chi tiết — Package com.mayanhvietnam.desktop (Java 17 Swing + JDBC)"))

    # Subtle tier lane titles
    b.append(f'<rect x="30" y="54" width="1420" height="298" fill="#FAFBFD" stroke="#CBD5E1" stroke-width="1" stroke-dasharray="5,4"/>')
    b.append(f'<text x="42" y="72" font-family="{FONT}" font-size="11.5" font-weight="bold" fill="#475569">Tầng Giao diện (Swing Presentation Layer)</text>')

    b.append(f'<rect x="30" y="366" width="1420" height="264" fill="#FDFDF9" stroke="#CBD5E1" stroke-width="1" stroke-dasharray="5,4"/>')
    b.append(f'<text x="42" y="384" font-family="{FONT}" font-size="11.5" font-weight="bold" fill="#475569">Tầng Dịch vụ, Trạng thái &amp; Truy cập CSDL (Service, State &amp; JDBC Layer)</text>')

    b.append(f'<rect x="30" y="644" width="1420" height="374" fill="#FAFBFD" stroke="#CBD5E1" stroke-width="1" stroke-dasharray="5,4"/>')
    b.append(f'<text x="42" y="662" font-family="{FONT}" font-size="11.5" font-weight="bold" fill="#475569">Tầng Thực thể Nghiệp vụ (Domain Entity Models)</text>')

    # --- TIER 1: UI ---
    c_app, _ = class_box(48, 86, 195, "«entry»", "DesktopApplication",
        [], ["+ main(args: String[]): void", "+ installModernTheme(): void"], "#E6EEF7")
    c_mf, _ = class_box(290, 86, 250, "«JFrame»", "MainFrame",
        ["- client: DatabaseClient", "- store: StoreState", "- session: UserSession", "- panels: Map<String, FeaturePanel>"],
        ["+ openWorkspace(): void", "+ runAsync(msg, task, ok): void", "+ navigate(screenKey: String): void", "+ openCompare(): void"], "#E6EEF7")
    c_ctx, _ = class_box(592, 86, 215, "«interface»", "AppContext",
        [], ["+ client(): DatabaseClient", "+ session(): UserSession", "+ store(): StoreState", "+ runAsync(...): void", "+ navigate(key: String): void", "+ dataChanged(): void"], "#E6EEF7", abstract=True)
    c_fp, h_fp = class_box(865, 86, 215, "«abstract · JPanel»", "FeaturePanel",
        ["# ctx: AppContext", "# stale: boolean"],
        ["+ onShown(): void", "+ markStale(): void", "# reload(): void"], "#E6EEF7", abstract=True)
    c_cp, h_cp = class_box(1135, 86, 290, "«abstract · FeaturePanel»", "CrudPanel<T>",
        ["# model: ListTableModel<T>", "# table: JTable", "# sorter: TableRowSorter"],
        ["# fetchRows(): List<T>", "# openEditor(item: T): void", "# deleteItem(item: T): void"], "#E6EEF7", abstract=True)

    # Concrete panels summary boxes in Row 1b
    c_shop_ui, _ = class_box(636, 246, 236, "«Swing Panels · Shopper & Auth»", "HomePanel / ShopPanel / CartPanel",
        ["+ MyOrdersPanel, StoreBranchesPanel", "+ ProductDetailDialog, CompareDialog", "+ OrderSuccessDialog, ForgotPasswordDialog"],
        ["+ calculateDeposit(total: long): long"], "#FFFCE8")
    c_ops_ui, _ = class_box(886, 246, 250, "«Swing Panels · Ops & Admin»", "DashboardPanel / PosPanel / OrderPanel",
        ["+ ProductPanel, ProductDialog", "+ UsedUnitsPanel, CustomerPanel", "+ BarChart (Java2D), NavIcons"],
        ["+ reload(): void"], "#FFFCE8")
    c_crud_ui, _ = class_box(1152, 246, 282, "«CrudPanel Subclasses»", "CategoryPanel / BrandPanel / BranchPanel",
        ["+ FormDialog (hộp thoại nhập liệu)", "+ Ui (RoundedPanel, PillLabel, Money)"],
        ["+ fetchRows(): List<T>", "+ openEditor(item: T): void"], "#FFFCE8")

    # Tier 1 Relationships
    b.append(f'<line x1="243" y1="120" x2="290" y2="120" stroke="#222222" stroke-width="1.2" stroke-dasharray="5,3" marker-end="url(#arrow-open)"/>')
    # MainFrame implements AppContext
    b.append(f'<line x1="540" y1="145" x2="592" y2="145" stroke="#222222" stroke-width="1.2" stroke-dasharray="5,3" marker-end="url(#gen-hollow)"/>')
    # FeaturePanel uses AppContext
    b.append(f'<line x1="865" y1="145" x2="807" y2="145" stroke="#222222" stroke-width="1.2" marker-end="url(#arrow-open)"/>')
    # CrudPanel extends FeaturePanel
    b.append(f'<line x1="1135" y1="145" x2="1080" y2="145" stroke="#222222" stroke-width="1.2" marker-end="url(#gen-hollow)"/>')
    # Subclasses extend FeaturePanel & CrudPanel (exact border Y!)
    fp_bot = 86 + h_fp
    cp_bot = 86 + h_cp
    b.append(f'<polyline points="772,246 772,226 972,226 972,{fp_bot}" fill="none" stroke="#222222" stroke-width="1.2" marker-end="url(#gen-hollow)"/>')
    b.append(f'<polyline points="1018,246 1018,226 972,226" fill="none" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<line x1="1280" y1="246" x2="1280" y2="{cp_bot}" stroke="#222222" stroke-width="1.2" marker-end="url(#gen-hollow)"/>')

    # --- TIER 2: SERVICE / STATE / JDBC ---
    c_cfg, _ = class_box(48, 405, 240, "«record»", "DatabaseConfig",
        ["+ host: String, port: int", "+ database: String, user: String", "+ assetsBaseDir: Path"],
        ["+ load(): DatabaseConfig", "+ jdbcUrl(): String", "+ resolveAssetPath(p: String): Path"], "#FFF9DB")

    c_dbc, _ = class_box(340, 386, 390, "«service · JDBC»", "DatabaseClient",
        ["- config: DatabaseConfig", "- session: UserSession", "- gson: Gson", "- PBKDF2_ITERATIONS = 65536"],
        ["+ signIn / signUp / changePassword(...)", "+ requestPasswordReset / resetPasswordWithOtp(...)", "+ adminCreateUser / adminResetUserPassword(...)", "+ loadActiveProducts() / saveProduct(p): void", "+ placeOrder / createPosOrder [ACID Transaction]", "+ confirmQrDeposit(code, token): DepositStatusResult", "+ updateOrderStatus / cancelMyOrder [Hoàn kho]", "+ loadDashboardStats(): DashboardStats [SP]"], "#FFF9DB")

    c_ses, _ = class_box(780, 405, 200, "«record»", "UserSession",
        ["+ userId: String", "+ email: String", "+ fullName: String", "+ role: String"],
        ["+ guest(): UserSession", "+ isAdmin() / isStaff(): boolean", "+ isShopper(): boolean"], "#FFF9DB")

    c_st, _ = class_box(1015, 405, 205, "«state»", "StoreState",
        ["- compareIds: List<Long>", "- recentlyViewedIds: List<Long>", "- guestWishlist: Set<Long>", "- guestCart: List<CartItem>"],
        ["+ toggleCompare(id): boolean", "+ recordViewed(id): void", "+ addGuestCartNew/Used(...): void"], "#FFF9DB")

    c_img, _ = class_box(1242, 405, 192, "«cache»", "ImageStore",
        ["- RAW_CACHE: LRU(64)", "- ICON_CACHE: LRU(128)", "- MAX_DECODED_EDGE = 480", "- POOL: ExecutorService(4)"],
        ["+ load(url, cb): void", "+ tableThumb(url, sz, cb)", "+ downscaleIfLarge(src)"], "#FFF9DB")

    # Tier 1 <-> Tier 2 connections
    b.append(f'<line x1="340" y1="470" x2="288" y2="470" stroke="#222222" stroke-width="1.2" marker-end="url(#arrow-open)"/>')
    b.append(f'<line x1="730" y1="470" x2="780" y2="470" stroke="#222222" stroke-width="1.2" marker-end="url(#arrow-open)"/>')
    # MainFrame -> DatabaseClient, UserSession, StoreState
    b.append(f'<polyline points="415,246 415,392" fill="none" stroke="#222222" stroke-width="1.2" marker-end="url(#arrow-open)"/>')
    b.append(f'<text x="422" y="340" font-family="{FONT}" font-size="10" fill="#334155">1</text>')

    # --- TIER 3: ENTITIES ---
    c_cat, _ = class_box(48, 678, 175, "«entity»", "Category",
        ["+ id: long", "+ parentId: Long", "+ name: String", "+ slug: String", "+ isActive: boolean"], [], "#FFFFFF")
    c_brd, _ = class_box(48, 825, 175, "«entity»", "Brand",
        ["+ id: long", "+ name: String", "+ slug: String", "+ country: String", "+ isActive: boolean"], [], "#FFFFFF")
    c_prd, _ = class_box(275, 678, 250, "«entity»", "Product",
        ["+ id: long, sku: String", "+ name: String, slug: String", "+ categoryId: long, brandId: long", "+ productType: String, subType: String", "+ officialPrice / importPrice: long", "+ cashDiscount: long, stockQuantity: int", "+ usedCount: int, minUsedPrice: long", "+ specsJson: Map<String, String>", "+ galleryUrls: List<String>"],
        ["+ effectivePrice(): long", "+ effectiveImportPrice(): long", "+ hasImportPrice(): boolean"], "#FFFFFF")
    c_var, _ = class_box(575, 678, 200, "«entity»", "ProductVariant",
        ["+ id: long, productId: long", "+ label: String", "+ colorHex: String", "+ priceOverride: long", "+ stockQuantity: int"], [], "#FFFFFF")
    c_usd, _ = class_box(575, 818, 200, "«entity»", "UsedUnit",
        ["+ id: long, productId: long", "+ branchId: long", "+ conditionGrade: String", "+ serialNumber: String", "+ shutterCount: String", "+ price: long, isAvailable: boolean"], [], "#FFFFFF")
    c_brn, _ = class_box(822, 832, 185, "«entity»", "Branch",
        ["+ id: long, name: String", "+ city: String", "+ address: String", "+ phone: String", "+ openingHours: String"], [], "#FFFFFF")
    c_crt, _ = class_box(822, 678, 185, "«entity»", "CartItem",
        ["+ id: long, userId: String", "+ productId: long", "+ variantId / usedUnitId: Long", "+ itemType / pricingTier: String", "+ quantity: int"],
        ["+ lineTotal(): long"], "#FFFFFF")
    c_ord, h_ord = class_box(1032, 678, 194, "«entity»", "Order",
        ["+ id: long, orderCode: String", "+ userId: String", "+ customerName / Phone: String", "+ paymentMethod: String", "+ totalAmount: long", "+ depositAmount: long", "+ paymentStatus / status: String"],
        ["+ countsAsRevenue(): boolean"], "#FFFFFF")
    c_oit, _ = class_box(1272, 678, 166, "«entity»", "OrderItem",
        ["+ id: long, orderId: long", "+ productId: Long", "+ productNameSnapshot", "+ itemType: String", "+ unitPrice: long", "+ quantity: int", "+ lineTotal: long"], [], "#FFFFFF")
    c_cus, _ = class_box(1032, 912, 406, "«entity»", "Customer (Bảng MySQL users)",
        ["+ id: String (UUID)   + email: String   + fullName: String", "+ phone: String   + salutation: String   + defaultAddress: String", "+ role: String (customer | staff | admin)   + createdAt: String"], [], "#FFFFFF")

    # Entity relationships
    # Category 1 -- 0..* Product
    b.append(f'<line x1="223" y1="735" x2="275" y2="735" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<text x="230" y="728" font-family="{FONT}" font-size="9.5">1</text><text x="252" y="728" font-family="{FONT}" font-size="9.5">0..*</text>')
    # Brand 1 -- 0..* Product
    b.append(f'<line x1="223" y1="870" x2="275" y2="870" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<text x="230" y="863" font-family="{FONT}" font-size="9.5">1</text><text x="252" y="863" font-family="{FONT}" font-size="9.5">0..*</text>')
    # Product 1 ◆-- 0..* ProductVariant
    b.append(f'<line x1="525" y1="735" x2="575" y2="735" stroke="#222222" stroke-width="1.2" marker-start="url(#comp-diamond)"/>')
    b.append(f'<text x="550" y="728" font-family="{FONT}" font-size="9.5">0..*</text>')
    # Product 1 ◇-- 0..* UsedUnit
    b.append(f'<line x1="525" y1="875" x2="575" y2="875" stroke="#222222" stroke-width="1.2" marker-start="url(#agg-diamond)"/>')
    b.append(f'<text x="550" y="868" font-family="{FONT}" font-size="9.5">0..*</text>')
    # Branch 1 -- 0..* UsedUnit
    b.append(f'<line x1="822" y1="885" x2="775" y2="885" stroke="#222222" stroke-width="1.2"/>')
    b.append(f'<text x="808" y="878" font-family="{FONT}" font-size="9.5">1</text><text x="780" y="878" font-family="{FONT}" font-size="9.5">0..*</text>')
    # Order 1 ◆-- 1..* OrderItem
    b.append(f'<line x1="1226" y1="745" x2="1272" y2="745" stroke="#222222" stroke-width="1.2" marker-start="url(#comp-diamond)"/>')
    b.append(f'<text x="1250" y="736" font-family="{FONT}" font-size="9.5">1..*</text>')
    # Customer 1 -- 0..* Order
    ord_bot = 678 + h_ord
    b.append(f'<line x1="1130" y1="912" x2="1130" y2="{ord_bot}" stroke="#222222" stroke-width="1.25"/>')
    b.append(f'<text x="1138" y="{ord_bot + 14}" font-family="{FONT}" font-size="10">0..*</text><text x="1138" y="905" font-family="{FONT}" font-size="10">0..1</text>')
    # DatabaseClient manages Entities (clean dashed dependency arrow down)
    b.append(f'<line x1="400" y1="620" x2="400" y2="678" stroke="#475569" stroke-width="1.25" stroke-dasharray="5,4" marker-end="url(#arrow-open)"/>')
    b.append(f'<text x="408" y="657" font-family="{FONT}" font-size="10" font-style="italic" fill="#475569">«CRUD / map»</text>')

    # Append all class boxes on top of connectors
    for box in [c_app, c_mf, c_ctx, c_fp, c_cp, c_shop_ui, c_ops_ui, c_crud_ui,
                c_cfg, c_dbc, c_ses, c_st, c_img,
                c_cat, c_brd, c_prd, c_var, c_usd, c_brn, c_crt, c_ord, c_oit, c_cus]:
        b.append(box)

    svg_path = SVG_DIR / "09_class_diagram.svg"
    png_path = PNG_DIR / "09_class_diagram.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

# ============================================================================
# DIAGRAM 10: ERD / LƯỢC ĐỒ QUAN HỆ 12 BẢNG MYSQL (MYSQL WORKBENCH EER STYLE)
# ============================================================================
def erd_table(x, y, w, name, subtitle, cols):
    # cols: list of (badge, col_name, col_type) where badge in ('PK', 'FK', 'PFK', 'UQ', '')
    hdr_h = 36
    row_h = 16.5
    body_h = len(cols) * row_h + 8
    total_h = hdr_h + body_h
    out = [
        f'<rect x="{x}" y="{y}" width="{w}" height="{total_h}" fill="#FFFFFF" stroke="#334155" stroke-width="1.4"/>',
        f'<rect x="{x}" y="{y}" width="{w}" height="{hdr_h}" fill="#D9E5F3" stroke="#334155" stroke-width="1.4"/>',
        f'<text x="{x+10}" y="{y+16}" font-family="{FONT}" font-size="13.5" font-weight="bold" fill="#0F172A">{esc(name)}</text>',
        f'<text x="{x+10}" y="{y+30}" font-family="{FONT}" font-size="10.2" fill="#334155">{esc(subtitle)}</text>'
    ]
    for i, (badge, cname, ctype) in enumerate(cols):
        ry = y + hdr_h + 4 + i * row_h
        if badge in ("PK", "PFK"):
            out.append(f'<rect x="{x+1}" y="{ry-2}" width="{w-2}" height="{row_h}" fill="#FFFBEB"/>')
        if badge:
            bcol = "#B45309" if "PK" in badge else ("#1D4ED8" if badge == "FK" else "#475569")
            out.append(f'<text x="{x+8}" y="{ry+11.5}" font-family="{FONT}" font-size="10.2" font-weight="bold" fill="{bcol}">{esc(badge)}</text>')
        weight = "bold" if "PK" in badge else "normal"
        out.append(f'<text x="{x+38}" y="{ry+11.5}" font-family="{FONT}" font-size="11.6" font-weight="{weight}" fill="#111111">{esc(cname)}</text>')
        out.append(f'<text x="{x+w-8}" y="{ry+11.5}" font-family="{FONT}" font-size="10.6" fill="#334155" text-anchor="end">{esc(ctype)}</text>')
    return "\n".join(out), total_h

def build_10_erd_mysql():
    # Tỷ lệ khung hình rộng 1.60:1 (khớp sát khổ A4 ngang 25.5 x 14.4 cm) để chữ in cực to và sắc nét
    W, H = 1820, 1140
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "erd Lược đồ Thực thể Kết hợp & Quan hệ CSDL MySQL — mayanh_vietnam (13 Bảng InnoDB, 4 Triggers, 3 Procedures)"))

    TW = 372
    C1, C2, C3, C4 = 54, 484, 914, 1344
    R1, R2, R3 = 62, 318, 674

    tables_spec = {
        # ROW 1
        "categories": (C1, R1, TW, "categories", "Danh mục cha-con (24 bản ghi)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "parent_id", "BIGINT NULL"),
            ("", "name", "VARCHAR(150)"),
            ("UQ", "slug", "VARCHAR(191)"),
            ("", "description", "TEXT"),
            ("", "sort_order", "INT"),
            ("", "is_active", "TINYINT(1)"),
            ("", "created_at", "DATETIME"),
        ]),
        "brands": (C2, R1, TW, "brands", "Thương hiệu / Hãng SX (41 bản ghi)", [
            ("PK", "id", "BIGINT AI"),
            ("", "name", "VARCHAR(120)"),
            ("UQ", "slug", "VARCHAR(191)"),
            ("", "country", "VARCHAR(80)"),
            ("", "sort_order", "INT"),
            ("", "is_active", "TINYINT(1)"),
            ("", "created_at", "DATETIME"),
        ]),
        "branches": (C3, R1, TW, "branches", "Chi nhánh cửa hàng (5 bản ghi)", [
            ("PK", "id", "BIGINT AI"),
            ("", "name", "VARCHAR(160)"),
            ("", "city", "VARCHAR(80)"),
            ("", "address", "VARCHAR(255)"),
            ("", "phone / zalo_phone", "VARCHAR(40)"),
            ("", "opening_hours", "VARCHAR(120)"),
            ("", "maps_url", "VARCHAR(500)"),
            ("", "sort_order / is_active", "INT / TINYINT(1)"),
        ]),
        "users": (C4, R1, TW, "users", "Tài khoản KH / NV / Admin (5 bản ghi)", [
            ("PK", "id", "CHAR(36) UUID"),
            ("UQ", "email", "VARCHAR(191)"),
            ("", "password_hash", "VARCHAR(255)"),
            ("", "full_name", "VARCHAR(150)"),
            ("", "phone / salutation", "VARCHAR(30/20)"),
            ("", "default_address", "TEXT NULL"),
            ("", "role", "ENUM(cust,staff,admin)"),
            ("", "created_at / updated_at", "DATETIME"),
        ]),

        # ROW 2
        "product_variants": (C1, R2, TW, "product_variants", "Biến thể màu / kit (8 bản ghi)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "product_id", "BIGINT NOT NULL"),
            ("", "label", "VARCHAR(120)"),
            ("", "color_hex", "VARCHAR(20)"),
            ("", "price_override", "BIGINT"),
            ("", "stock_quantity", "INT"),
            ("", "thumbnail_url", "VARCHAR(500)"),
            ("", "sort_order", "INT"),
        ]),
        "products": (C2, R2, TW, "products", "Sản phẩm (101 SP · 77 đang bán)", [
            ("PK", "id", "BIGINT AI"),
            ("UQ", "sku / slug", "VARCHAR(100/191)"),
            ("", "name", "VARCHAR(255)"),
            ("FK", "category_id", "BIGINT NOT NULL"),
            ("FK", "brand_id", "BIGINT NOT NULL"),
            ("", "product_type / sub_type", "VARCHAR(40/60)"),
            ("", "official_price / import_price", "BIGINT"),
            ("", "original_price / cash_discount", "BIGINT"),
            ("", "stock_quantity / warranty_m", "INT"),
            ("", "is_featured / is_flash_sale", "TINYINT(1)"),
            ("", "specs_json / gallery_urls", "MEDIUMTEXT"),
            ("", "used_count / min_used_price", "INT / BIGINT [Trg]"),
            ("", "thumbnail_url / is_active", "VARCHAR / TINYINT"),
        ]),
        "used_units": (C3, R2, TW, "used_units", "Kho máy cũ (83 máy · 73 sẵn hàng)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "product_id", "BIGINT NOT NULL"),
            ("FK", "branch_id", "BIGINT NOT NULL"),
            ("", "condition_grade", "VARCHAR(80)"),
            ("", "serial_number", "VARCHAR(100)"),
            ("", "shutter_count", "VARCHAR(60)"),
            ("", "price", "BIGINT"),
            ("", "warranty_months / test_days", "INT"),
            ("", "included_accessories / notes", "TEXT"),
            ("", "is_available", "TINYINT(1)"),
            ("", "created_at", "DATETIME"),
        ]),
        "wishlists": (C4, R2, TW, "wishlists", "Sản phẩm yêu thích (Khóa phức hợp)", [
            ("PFK", "user_id", "CHAR(36) NOT NULL"),
            ("PFK", "product_id", "BIGINT NOT NULL"),
            ("", "created_at", "DATETIME"),
        ]),
        "password_resets": (C4, 446, TW, "password_resets", "Mã OTP khôi phục mật khẩu (5 phút)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "user_id", "CHAR(36) NOT NULL"),
            ("", "otp_hash", "VARCHAR(255)"),
            ("", "attempts", "INT (tối đa 5)"),
            ("", "expires_at / used_at", "DATETIME"),
            ("", "created_at", "DATETIME"),
        ]),

        # ROW 3
        "order_items": (C1, R3, TW, "order_items", "Chi tiết đơn hàng (13 bản ghi)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "order_id", "BIGINT NOT NULL"),
            ("FK", "product_id", "BIGINT NULL"),
            ("FK", "variant_id", "BIGINT NULL"),
            ("FK", "used_unit_id", "BIGINT NULL"),
            ("", "product_name_snapshot", "VARCHAR(255)"),
            ("", "item_type", "ENUM('new','used')"),
            ("", "condition_label", "VARCHAR(255)"),
            ("", "unit_price / discount_amt", "BIGINT"),
            ("", "quantity / line_total", "INT / BIGINT"),
        ]),
        "cart_items": (C2, R3, TW, "cart_items", "Giỏ hàng người dùng đăng nhập", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "user_id", "CHAR(36) NOT NULL"),
            ("FK", "product_id", "BIGINT NOT NULL"),
            ("FK", "variant_id", "BIGINT NULL"),
            ("FK", "used_unit_id", "BIGINT NULL"),
            ("", "item_type", "ENUM('new','used')"),
            ("", "pricing_tier", "ENUM('official','import')"),
            ("", "quantity", "INT"),
            ("", "created_at", "DATETIME"),
        ]),
        "orders": (C3, R3, TW, "orders", "Đơn đặt hàng & POS (11 đơn mẫu)", [
            ("PK", "id", "BIGINT AI"),
            ("UQ", "order_code", "VARCHAR(60)"),
            ("FK", "user_id", "CHAR(36) NULL"),
            ("", "customer_name / phone / email", "VARCHAR"),
            ("", "shipping_address / note", "TEXT"),
            ("", "payment_method", "VARCHAR(40)"),
            ("", "subtotal / discount_total", "BIGINT"),
            ("", "total / deposit / remaining", "BIGINT"),
            ("", "payment_status", "VARCHAR(40)"),
            ("", "status [Trigger cọc]", "ENUM(5 trạng thái)"),
            ("", "payment_access_token", "VARCHAR(120)"),
            ("", "created_at / paid_at", "DATETIME"),
        ]),
        "payment_transactions": (C4, R3, TW, "payment_transactions", "Lịch sử giao dịch cọc / POS (4 GD)", [
            ("PK", "id", "BIGINT AI"),
            ("FK", "order_id", "BIGINT NOT NULL"),
            ("UQ", "transaction_code", "VARCHAR(80)"),
            ("", "method", "VARCHAR(40)"),
            ("", "amount", "BIGINT"),
            ("", "status", "VARCHAR(30)"),
            ("FK", "confirmed_by (→ users.id)", "CHAR(36) NULL"),
            ("", "note", "VARCHAR(255)"),
            ("", "created_at", "DATETIME"),
        ]),
    }

    # Precompute boxes & heights
    rendered_tables = {}
    heights = {}
    for k, spec in tables_spec.items():
        svg_t, th = erd_table(*spec)
        rendered_tables[k] = svg_t
        heights[k] = th

    # Helper to draw orthogonal Crow's Foot relationship lines BEFORE tables
    def fk_path(pts, start_marker="cf-one", end_marker="cf-many", color="#334155", label=None, lx=0, ly=0):
        pstr = " ".join(f"{x},{y}" for x, y in pts)
        out = f'<polyline points="{pstr}" fill="none" stroke="{color}" stroke-width="1.45" marker-start="url(#{start_marker})" marker-end="url(#{end_marker})"/>'
        if label:
            tw = len(label)*6.4 + 10
            out += f'\n<rect x="{lx-tw/2}" y="{ly-10}" width="{tw}" height="14" fill="#FFFFFF" opacity="0.92"/>'
            out += f'\n<text x="{lx}" y="{ly+1}" font-family="{FONT}" font-size="10.2" fill="#1E293B" text-anchor="middle">{esc(label)}</text>'
        return out

    # 1. categories self-referencing FK (parent_id -> id) on left margin
    b.append(fk_path([(C1, R1+48), (28, R1+48), (28, R1+66), (C1, R1+66)], "cf-zero-one", "cf-many", "#475569"))
    b.append(f'<text x="35" y="{R1+38}" font-family="{FONT}" font-size="9.4" fill="#475569" text-anchor="middle">cha-con</text>')

    # 2. categories (1) -> products (0..*)
    b.append(fk_path([(C1+TW-40, R1+heights["categories"]), (C1+TW-40, 266), (C2+70, 266), (C2+70, R2)], "cf-one", "cf-many", "#1E40AF", "category_id", 448, 259))

    # 3. brands (1) -> products (0..*)
    b.append(fk_path([(C2+TW/2, R1+heights["brands"]), (C2+TW/2, R2)], "cf-one", "cf-many", "#1E40AF", "brand_id", C2+TW/2+38, 266))

    # 4. products (1) -> product_variants (0..*) [CASCADE]
    b.append(fk_path([(C2, R2+58), (C1+TW, R2+58)], "cf-one", "cf-many", "#0F766E", "CASCADE", (C1+TW+C2)/2, R2+47))

    # 5. products (1) -> used_units (0..*) [RESTRICT]
    b.append(fk_path([(C2+TW, R2+60), (C3, R2+60)], "cf-one", "cf-many", "#B45309", "product_id", (C2+TW+C3)/2, R2+49))

    # 6. branches (1) -> used_units (0..*) [RESTRICT]
    b.append(fk_path([(C3+TW/2, R1+heights["branches"]), (C3+TW/2, R2)], "cf-one", "cf-many", "#B45309", "branch_id", C3+TW/2+40, 276))

    # 7. users (1) -> wishlists (0..*) [CASCADE]
    b.append(fk_path([(C4+TW/2, R1+heights["users"]), (C4+TW/2, R2)], "cf-one", "cf-many", "#6D28D9", "CASCADE", C4+TW/2+38, 276))

    # 8. products (1) -> wishlists (0..*) via channel y=300
    b.append(fk_path([(C2+TW-35, R2), (C2+TW-35, 300), (C4+60, 300), (C4+60, R2)], "cf-one", "cf-many", "#6D28D9", "product_id (CASCADE)", 1205, 293))

    # 9. users (1) -> orders (0..*) [SET NULL] via channel x=1316
    b.append(fk_path([(C4+26, R1+heights["users"]), (C4+26, 272), (1316, 272), (1316, 624), (C3+TW-45, 624), (C3+TW-45, R3)], "cf-zero-one", "cf-many", "#1D4ED8", "user_id (SET NULL)", 1236, 616))

    # 10. users (1) -> cart_items (0..*) [CASCADE] via channel x=1302 & y=602
    b.append(fk_path([(C4+80, R1+heights["users"]), (C4+80, 286), (1302, 286), (1302, 602), (C2+TW-30, 602), (C2+TW-30, R3)], "cf-one", "cf-many", "#0369A1", "user_id (CASCADE)", 1185, 594))

    # 11. products (1) -> cart_items (0..*) [CASCADE]
    b.append(fk_path([(C2+150, R2+heights["products"]), (C2+150, R3)], "cf-one", "cf-many", "#0369A1", "product_id", C2+190, 622))

    # 12. product_variants (0..1) -> cart_items (0..*)
    b.append(fk_path([(C1+TW-40, R2+heights["product_variants"]), (C1+TW-40, 618), (C2+50, 618), (C2+50, R3)], "cf-zero-one", "cf-many", "#0F766E", "variant_id", 448, 610))

    # 13. used_units (0..1) -> cart_items (0..*)
    b.append(fk_path([(C3+60, R2+heights["used_units"]), (C3+60, 636), (C2+TW-85, 636), (C2+TW-85, R3)], "cf-zero-one", "cf-many", "#B45309"))

    # 14. orders (1) -> order_items (1..*) [CASCADE] via bottom channel y=942
    b.append(fk_path([(C3+100, R3+heights["orders"]), (C3+100, 942), (C1+TW/2, 942), (C1+TW/2, R3+heights["order_items"])], "cf-one", "cf-one-many", "#DC2626", "order_id (ON DELETE CASCADE)", 620, 934))

    # 15. products (0..1) -> order_items (0..*) [SET NULL]
    b.append(fk_path([(C2+48, R2+heights["products"]), (C2+48, 648), (C1+TW-65, 648), (C1+TW-65, R3)], "cf-zero-one", "cf-many", "#475569", "product_id", 448, 640))

    # 16. product_variants (0..1) -> order_items (0..*) [SET NULL]
    b.append(fk_path([(C1+105, R2+heights["product_variants"]), (C1+105, R3)], "cf-zero-one", "cf-many", "#0F766E", "variant_id", C1+142, 595))

    # 17. used_units (0..1) -> order_items (0..*) [SET NULL] via channel y=662
    b.append(fk_path([(C3+130, R2+heights["used_units"]), (C3+130, 662), (C1+TW-20, 662), (C1+TW-20, R3)], "cf-zero-one", "cf-many", "#B45309", "used_unit_id", 710, 654))

    # 18. orders (1) -> payment_transactions (0..*) [CASCADE]
    b.append(fk_path([(C3+TW, R3+66), (C4, R3+66)], "cf-one", "cf-many", "#DC2626", "order_id", (C3+TW+C4)/2, R3+55))

    # 19. users (0..1) -> payment_transactions.confirmed_by (0..*) [SET NULL] along far-right channel x=1776
    b.append(fk_path([(C4+TW, R1+70), (1776, R1+70), (1776, R3+148), (C4+TW, R3+148)], "cf-zero-one", "cf-many", "#6D28D9"))
    b.append(f'<text x="1768" y="750" font-family="{FONT}" font-size="10" fill="#6D28D9" transform="rotate(-90 1768 750)" text-anchor="middle">confirmed_by (SET NULL)</text>')

    # 20. users (1) -> password_resets (0..*) [CASCADE] along right channel x=1746
    b.append(fk_path([(C4+TW, R1+112), (1746, R1+112), (1746, 492), (C4+TW, 492)], "cf-one", "cf-many", "#0F766E"))
    b.append(f'<text x="1738" y="278" font-family="{FONT}" font-size="9.8" fill="#0F766E" transform="rotate(-90 1738 278)" text-anchor="middle">user_id (OTP CASCADE)</text>')

    # Draw all 13 tables ON TOP of lines
    for k in tables_spec:
        b.append(rendered_tables[k])

    # Bottom Summary Panel: Legend + 4 Triggers + 3 Stored Procedures
    ly = 970
    b.append(f'<rect x="54" y="{ly}" width="1662" height="136" fill="#F8FAFC" stroke="#334155" stroke-width="1.3"/>')
    b.append(f'<line x1="480" y1="{ly}" x2="480" y2="{ly+136}" stroke="#CBD5E1" stroke-width="1.1"/>')
    b.append(f'<line x1="1120" y1="{ly}" x2="1120" y2="{ly+136}" stroke="#CBD5E1" stroke-width="1.1"/>')

    # Col 1: Legend
    b.append(f'<text x="70" y="{ly+25}" font-family="{FONT}" font-size="12.8" font-weight="bold" fill="#0F172A">Chú giải ký hiệu (Crow\'s Foot / InnoDB)</text>')
    leg = [
        "• PK: Khóa chính (Primary Key) · PFK: Khóa chính phức hợp",
        "• FK: Khóa ngoại (Foreign Key) · UQ: Chỉ mục duy nhất (UNIQUE)",
        "• || — 1 và chỉ 1  |  o| — 0 hoặc 1  |  o< — 0 hoặc nhiều  |  |< — 1+",
        "• Toàn bộ 13 bảng dùng Engine InnoDB, Charset utf8mb4_unicode_ci."
    ]
    for i, ln in enumerate(leg):
        b.append(f'<text x="70" y="{ly+48 + i*21}" font-family="{FONT}" font-size="11.2" fill="#1E293B">{esc(ln)}</text>')

    # Col 2: 4 Triggers
    b.append(f'<text x="498" y="{ly+25}" font-family="{FONT}" font-size="12.8" font-weight="bold" fill="#0F172A">4 Triggers nghiệp vụ tự động trên MySQL</text>')
    trgs = [
        "1. trg_used_units_after_insert (AFTER INSERT ON used_units): Gọi sp_sync_product_used_stats",
        "2. trg_used_units_after_update (AFTER UPDATE ON used_units): Đồng bộ used_count & min_used_price",
        "3. trg_used_units_after_delete (AFTER DELETE ON used_units): Cập nhật lại thống kê sau khi xóa",
        "4. trg_orders_enforce_deposit_before_shipping (BEFORE UPDATE ON orders): Chặn giao khi chưa cọc"
    ]
    for i, ln in enumerate(trgs):
        b.append(f'<text x="498" y="{ly+48 + i*21}" font-family="{FONT}" font-size="11.2" fill="#1E293B">{esc(ln)}</text>')

    # Col 3: 3 Stored Procedures
    b.append(f'<text x="1138" y="{ly+25}" font-family="{FONT}" font-size="12.8" font-weight="bold" fill="#0F172A">3 Stored Procedures trên MySQL</text>')
    sps = [
        "1. sp_sync_product_used_stats(p_product_id): Đồng bộ SL & giá máy cũ",
        "2. sp_get_admin_dashboard_stats(): Trả 5 chỉ số KPI màn hình Dashboard",
        "3. sp_confirm_order_deposit(code, method, by, note): Xác nhận cọc & ghi GD",
        "• Kết hợp ACID Transaction (FOR UPDATE) trong DatabaseClient bảo toàn kho."
    ]
    for i, ln in enumerate(sps):
        b.append(f'<text x="1138" y="{ly+48 + i*21}" font-family="{FONT}" font-size="11.2" fill="#1E293B">{esc(ln)}</text>')

    svg_path = SVG_DIR / "10_erd_csdl_mysql.svg"
    png_path = PNG_DIR / "10_erd_csdl_mysql.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

# ============================================================================
# DIAGRAM 05: SƠ ĐỒ HOẠT ĐỘNG PHÂN LUỒNG — XÁC NHẬN CỌC, TRIGGER & HỦY ĐƠN HOÀN KHO
# ============================================================================
def build_05_activity_order_processing():
    W, H = 1240, 1060
    b = []
    b.append(uml_frame(16, 16, W - 32, H - 32, "act Sơ đồ Hoạt động — Xác nhận cọc, Kiểm tra Trigger giao hàng & Hủy đơn hoàn kho"))

    # 3 Swimlanes
    y_top, y_bot = 58, 1026
    lanes = [
        (34, 330, "Nhân viên / Quản trị viên"),
        (364, 380, "Ứng dụng Java Swing"),
        (744, 462, "CSDL MySQL & Triggers"),
    ]
    for lx, lw, ltitle in lanes:
        b.append(f'<rect x="{lx}" y="{y_top}" width="{lw}" height="{y_bot - y_top}" fill="#FFFFFF" stroke="#334155" stroke-width="1.25"/>')
        b.append(f'<rect x="{lx}" y="{y_top}" width="{lw}" height="32" fill="#EEF2F7" stroke="#334155" stroke-width="1.25"/>')
        b.append(text_lines(lx + lw/2, y_top + 20, [ltitle], size=12.5, weight="bold", color="#0F172A"))

    def act_box(x, y, w, h, lines, fill="#FFFCE8"):
        return (
            f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="10" ry="10" fill="{fill}" stroke="#222222" stroke-width="1.25"/>\n'
            + text_lines(x + w/2, y + h/2 + 4, lines, size=11.2, color="#111111", line_h=15.5)
        )

    def diamond(cx, cy, rx, ry, lines=None):
        pts = f"{cx},{cy-ry} {cx+rx},{cy} {cx},{cy+ry} {cx-rx},{cy}"
        out = f'<polygon points="{pts}" fill="#FFFFFF" stroke="#222222" stroke-width="1.25"/>'
        if lines:
            out += "\n" + text_lines(cx, cy + 4, lines, size=10.8, weight="bold", color="#111111", line_h=14)
        return out

    def arrow(pts, label=None, lx=0, ly=0, anchor="middle"):
        pstr = " ".join(f"{x},{y}" for x, y in pts)
        out = f'<polyline points="{pstr}" fill="none" stroke="#222222" stroke-width="1.25" marker-end="url(#arrow-open)"/>'
        if label:
            tw = len(label) * 6.0 + 10
            bx = lx - tw/2 if anchor == "middle" else (lx - 4 if anchor == "start" else lx - tw + 4)
            out += f'\n<rect x="{bx}" y="{ly-10}" width="{tw}" height="14" fill="#FFFFFF" opacity="0.92"/>'
            out += f'\n<text x="{lx}" y="{ly+1}" font-family="{FONT}" font-size="10.2" font-weight="bold" fill="#334155" text-anchor="{anchor}">{esc(label)}</text>'
        return out

    # Start node in Lane 1
    b.append('<circle cx="199" cy="112" r="9.5" fill="#111111"/>')
    b.append(arrow([(199, 122), (199, 142)]))

    # Step 1: Open OrderPanel
    b.append(act_box(64, 142, 270, 48, ["Mở màn hình Quản lý đơn hàng", "(OrderPanel) & chọn một đơn cần xử lý"]))
    b.append(arrow([(199, 190), (199, 210)]))

    # Decision 1: Manual deposit?
    b.append(diamond(199, 234, 96, 24, ["Khách nộp cọc thủ công?"]))

    # [Có] branch -> Confirm manual deposit
    b.append(arrow([(199, 258), (199, 282)], "[Có]", 218, 270, "start"))
    b.append(act_box(76, 282, 246, 40, ['Bấm "Xác nhận đã nhận cọc"']))
    b.append(arrow([(322, 302), (410, 302)]))
    b.append(act_box(410, 278, 288, 48, ["Gọi confirmManualDeposit(orderCode)", "trên luồng nền SwingWorker"]))
    b.append(arrow([(698, 302), (790, 302)]))
    b.append(act_box(790, 270, 376, 62, [
        "Thực thi Stored Procedure sp_confirm_order_deposit(...)",
        "Cập nhật orders (payment_status='deposit_paid',",
        "status='confirmed') & ghi payment_transactions"
    ]))
    b.append(arrow([(978, 332), (978, 372), (698, 372)]))
    b.append(act_box(410, 350, 288, 44, ["Làm mới bảng đơn hàng (Đã đặt cọc)"]))
    b.append(arrow([(410, 372), (212, 372)]))

    # [Không] branch -> straight down left margin to Merge M1
    b.append(arrow([(103, 234), (50, 234), (50, 372), (186, 372)], "[Không]", 78, 224, "middle"))
    b.append(diamond(199, 372, 13, 13))

    # Step 2: Change order status
    b.append(arrow([(199, 385), (199, 412)]))
    b.append(act_box(64, 412, 270, 48, ["Chọn chuyển trạng thái đơn hàng", "(Giao hàng / Hoàn tất / Hủy đơn)"]))
    b.append(arrow([(334, 436), (410, 436)]))
    b.append(act_box(410, 412, 288, 48, ["Gọi updateOrderStatus(orderId, newStatus)", "trong Transaction JDBC"]))
    b.append(arrow([(698, 436), (790, 436)]))
    b.append(act_box(790, 408, 376, 56, [
        "Bắt đầu Transaction (setAutoCommit = false)",
        "Khóa dòng: SELECT status FROM orders FOR UPDATE"
    ]))

    # Decision 2: Is newStatus == 'cancelled'?
    b.append(arrow([(978, 464), (978, 490)]))
    b.append(diamond(978, 516, 114, 26, ["Trạng thái mới = 'cancelled'?"]))

    # LEFT BRANCH: Cancel & Restore Inventory
    b.append(arrow([(864, 516), (852, 516), (852, 566)], "[Có — Hủy đơn]", 810, 505, "middle"))
    b.append(act_box(756, 566, 200, 92, [
        "UPDATE orders SET status='cancelled'",
        "Gọi restoreInventoryForOrder():",
        "Hoàn tồn kho & mở lại máy cũ",
        "(Trigger tự đồng bộ used_count)"
    ]))
    b.append(arrow([(856, 658), (856, 682)]))
    b.append(act_box(782, 682, 148, 38, ["COMMIT Transaction"]))
    b.append(arrow([(782, 701), (702, 701)]))
    b.append(act_box(406, 678, 296, 46, ["Thông báo hủy đơn & hoàn tồn kho", "thành công, cập nhật lại bảng đơn"]))

    # RIGHT BRANCH: Shipping / Completed -> Trigger BEFORE UPDATE
    b.append(arrow([(1092, 516), (1096, 516), (1096, 566)], "[Không — Giao / Hoàn tất]", 1122, 505, "middle"))
    b.append(act_box(982, 566, 212, 66, [
        "UPDATE orders SET status=newStatus",
        "Kích hoạt Trigger BEFORE UPDATE",
        "trg_orders_enforce_deposit..."
    ]))
    b.append(arrow([(1088, 632), (1088, 662)]))
    b.append(diamond(1088, 692, 98, 30, ["Cần cọc nhưng", "chưa nhận cọc?"]))

    # Violation branch -> SIGNAL 45000 & ROLLBACK (at y=774, below COMMIT row y=701!)
    b.append(arrow([(990, 692), (966, 692), (966, 782), (950, 782)], "[Vi phạm]", 966, 738, "middle"))
    b.append(act_box(762, 754, 188, 56, [
        "SIGNAL SQLSTATE '45000'",
        "Hủy câu lệnh & ROLLBACK"
    ], fill="#FEF2F2"))
    b.append(arrow([(762, 782), (702, 782)]))
    b.append(act_box(406, 752, 296, 60, [
        "Hiển thị cảnh báo lỗi từ MySQL:",
        '"Đơn hàng chưa nhận tiền cọc nên chưa',
        'thể chuyển sang Đang giao / Hoàn tất"'
    ], fill="#FEF2F2"))

    # Valid branch -> COMMIT & Refresh Dashboard (at y=868, completely below Error row!)
    b.append(arrow([(1088, 722), (1088, 846)], "[Hợp lệ]", 1118, 784, "start"))
    b.append(act_box(1004, 846, 168, 42, ["COMMIT Transaction"], fill="#F0FDF4"))
    b.append(arrow([(1004, 867), (702, 867)]))
    b.append(act_box(406, 844, 296, 46, ["Cập nhật trạng thái đơn thành công", "& làm mới KPI trên Dashboard"], fill="#F0FDF4"))

    # Clean merge into single Activity Final in Lane 2
    b.append(arrow([(406, 701), (382, 701), (382, 944), (540, 944)]))
    b.append('<polyline points="406,782 382,782" fill="none" stroke="#222222" stroke-width="1.25"/>')
    b.append(arrow([(554, 890), (554, 931)]))
    b.append(diamond(554, 944, 13, 13))
    b.append(arrow([(554, 957), (554, 982)]))
    # Activity Final bullseye
    b.append('<circle cx="554" cy="995" r="11" fill="#FFFFFF" stroke="#111111" stroke-width="1.6"/>')
    b.append('<circle cx="554" cy="995" r="6.5" fill="#111111"/>')

    svg_path = SVG_DIR / "05_activity_ban_hang_pos_va_huy_don.svg"
    png_path = PNG_DIR / "05_activity_ban_hang_pos_va_huy_don.png"
    svg_path.write_text(svg_wrap(W, H, "\n".join(b)), encoding="utf-8")
    render_svg_to_png(svg_path, png_path, W, H, scale=3.0)

if __name__ == "__main__":
    build_01_architecture()
    build_02_usecase_overall()
    build_03_usecase_detailed()
    build_05_activity_order_processing()
    build_09_class_diagram()
    build_10_erd_mysql()
    print("All 5 StarUML/Workbench SVG+PNG diagrams generated successfully!")
