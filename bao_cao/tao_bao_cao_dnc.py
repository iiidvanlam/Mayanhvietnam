# -*- coding: utf-8 -*-
"""
Trình tạo Báo cáo Đồ án chuẩn Quyết định 309/QĐ-ĐHNCT - Trường Đại học Nam Cần Thơ (DNC)
Tích hợp trực tiếp engine định dạng & logo chính thức từ C:\\Users\\ASUS\\admin_tool_dnc-main\\admin_tool_dnc-main.
Hỗ trợ:
  - Trang bìa chuẩn QĐ 309 cho nhóm 2 sinh viên (bỏ trang giảng viên đánh giá -> đi thẳng tới Mục lục).
  - Tự động cập nhật số trang thực tế 100% cho Mục lục, Danh sách Bảng, Danh sách Hình qua Word PAGEREF.
  - Nhúng đầy đủ 10 sơ đồ phân tích thiết kế (StarUML / MySQL Workbench) và 10 ảnh giao diện thực tế Java Swing (15 hình rộng đặt trên khổ A4 ngang).
  - Xuất đồng thời 3 định dạng: .docx, .doc (Word 97-2003) và .pdf chất lượng cao.
"""

import os
import sys
import re
from pathlib import Path
from PIL import Image

# Tích hợp trực tiếp công cụ chuẩn DNC tại C:\Users\ASUS\admin_tool_dnc-main\admin_tool_dnc-main
ADMIN_TOOL_DIR = r"C:\Users\ASUS\admin_tool_dnc-main\admin_tool_dnc-main"
if ADMIN_TOOL_DIR not in sys.path:
    sys.path.insert(0, ADMIN_TOOL_DIR)

import tool_formatter  # noqa: E402
import docx
from docx.oxml import OxmlElement, parse_xml
from docx.oxml.ns import qn, nsdecls
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_TAB_ALIGNMENT, WD_TAB_LEADER
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_ALIGN_VERTICAL
from docx.enum.section import WD_SECTION, WD_ORIENT

BASE_DIR = Path(r"d:\MayAnh\bao_cao")
SO_DO_DIR = BASE_DIR / "so_do"
SHOTS_DIR = BASE_DIR / "screenshots"
LOGO_PATH = os.path.join(ADMIN_TOOL_DIR, "dnc_logo.png")

OUT_BASENAME = "Bao_Cao_Do_An_May_Anh_Viet_Nam_DNC"
OUT_DOCX = str(BASE_DIR / f"{OUT_BASENAME}.docx")
OUT_DOC  = str(BASE_DIR / f"{OUT_BASENAME}.doc")
OUT_PDF  = str(BASE_DIR / f"{OUT_BASENAME}.pdf")
OUT_RAW  = str(BASE_DIR / "noi_dung_tho_admin_tool_dnc.txt")

# ----------------------------------------------------------------------------
# CÁC HÀM ĐỊNH DẠNG CHUẨN QĐ 309/QĐ-ĐHNCT (KẾ THỪA & MỞ RỘNG TỪ tool_formatter)
# ----------------------------------------------------------------------------

_bm_counter = 0

def next_bm_id():
    global _bm_counter
    _bm_counter += 1
    return _bm_counter

def enforce_tnr(run, name="Times New Roman", size=Pt(13), bold=False, italic=False, color=None):
    tool_formatter.set_font(run, name=name, size=size, bold=bold, italic=italic, color=color)
    rPr = run._r.get_or_add_rPr()
    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.insert(0, rFonts)
    for attr in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
        rFonts.set(qn(attr), name)

def add_styled_p(container, text="", font_name="Times New Roman", font_size=Pt(13),
                 bold=False, italic=False, align=WD_ALIGN_PARAGRAPH.JUSTIFY,
                 space_before=Pt(6), space_after=Pt(0), line_spacing=1.2,
                 first_line_indent=Cm(1.0), left_indent=Cm(0), right_indent=Cm(0),
                 keep_with_next=False, color=None):
    p = container.add_paragraph()
    p.alignment = align
    pf = p.paragraph_format
    pf.space_before = space_before
    pf.space_after = space_after
    pf.line_spacing = line_spacing
    pf.first_line_indent = first_line_indent
    pf.left_indent = left_indent
    pf.right_indent = right_indent
    pf.keep_with_next = keep_with_next
    if text:
        r = p.add_run(text)
        enforce_tnr(r, font_name, font_size, bold, italic, color)
    return p

def add_bookmark(paragraph, bm_name):
    bid = str(next_bm_id())
    start = OxmlElement("w:bookmarkStart")
    start.set(qn("w:id"), bid)
    start.set(qn("w:name"), bm_name)
    end = OxmlElement("w:bookmarkEnd")
    end.set(qn("w:id"), bid)
    paragraph._p.insert(0, start)
    paragraph._p.append(end)

def add_pageref_field(paragraph, bm_name, font_size=Pt(13), bold=False, italic=False):
    # Tạo trường Word PAGEREF thực thụ để Microsoft Word tự điền số trang chính xác 100%
    r_begin = paragraph.add_run()
    enforce_tnr(r_begin, "Times New Roman", font_size, bold, italic)
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    r_begin._r.append(fld_begin)

    r_instr = paragraph.add_run()
    enforce_tnr(r_instr, "Times New Roman", font_size, bold, italic)
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = f" PAGEREF {bm_name} \\h "
    r_instr._r.append(instr)

    r_sep = paragraph.add_run()
    enforce_tnr(r_sep, "Times New Roman", font_size, bold, italic)
    fld_sep = OxmlElement("w:fldChar")
    fld_sep.set(qn("w:fldCharType"), "separate")
    r_sep._r.append(fld_sep)

    r_val = paragraph.add_run("1")
    enforce_tnr(r_val, "Times New Roman", font_size, bold, italic)

    r_end = paragraph.add_run()
    enforce_tnr(r_end, "Times New Roman", font_size, bold, italic)
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    r_end._r.append(fld_end)

def set_cell_shading(cell, fill_hex):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = parse_xml(f'<w:shd {nsdecls("w")} w:fill="{fill_hex}"/>')
    tcPr.append(shd)

def set_cell_margins(cell, top=80, bottom=80, left=110, right=110):
    tcPr = cell._tc.get_or_add_tcPr()
    tcMar = OxmlElement("w:tcMar")
    for m, val in (("top", top), ("bottom", bottom), ("left", left), ("right", right)):
        node = OxmlElement(f"w:{m}")
        node.set(qn("w:w"), str(val))
        node.set(qn("w:type"), "dxa")
        tcMar.append(node)
    tcPr.append(tcMar)

def set_table_borders(table, color="595959", sz="4"):
    tblPr = table._tbl.tblPr
    borders = parse_xml(
        f'<w:tblBorders {nsdecls("w")}>'
        f'<w:top w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'<w:left w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'<w:bottom w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'<w:right w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'<w:insideH w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'<w:insideV w:val="single" w:sz="{sz}" w:space="0" w:color="{color}"/>'
        f'</w:tblBorders>'
    )
    tblPr.append(borders)

def remove_table_borders(table):
    tblPr = table._tbl.tblPr
    borders = parse_xml(
        f'<w:tblBorders {nsdecls("w")}>'
        '<w:top w:val="none"/><w:left w:val="none"/><w:bottom w:val="none"/>'
        '<w:right w:val="none"/><w:insideH w:val="none"/><w:insideV w:val="none"/>'
        '</w:tblBorders>'
    )
    tblPr.append(borders)

def set_row_cant_split(row):
    trPr = row._tr.get_or_add_trPr()
    trPr.append(OxmlElement("w:cantSplit"))

def set_row_header(row):
    trPr = row._tr.get_or_add_trPr()
    trPr.append(OxmlElement("w:tblHeader"))

def set_dnc_landscape_margins(section):
    # Khổ A4 ngang theo QĐ 309: lề trên 3.5cm (gáy đóng sách khi xoay 90° ngược chiều kim đồng hồ), dưới 2.0cm, trái/phải 2.0cm -> vùng in rộng 25.7 x 15.5 cm
    section.orientation = WD_ORIENT.LANDSCAPE
    section.page_width = Cm(29.7)
    section.page_height = Cm(21.0)
    section.top_margin = Cm(3.5)
    section.bottom_margin = Cm(2.0)
    section.left_margin = Cm(2.0)
    section.right_margin = Cm(2.0)
    section.header_distance = Cm(1.0)
    section.footer_distance = Cm(1.0)

def add_footer_page_number(section, fmt="decimal", start="1"):
    section.footer.is_linked_to_previous = False
    p = section.footer.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(0)
    r = p.add_run()
    enforce_tnr(r, "Times New Roman", Pt(12))
    fld = OxmlElement("w:fldSimple")
    fld.set(qn("w:instr"), "PAGE")
    r._r.append(fld)

    sectPr = section._sectPr
    old = sectPr.find(qn("w:pgNumType"))
    if old is not None:
        sectPr.remove(old)
    pgNum = OxmlElement("w:pgNumType")
    pgNum.set(qn("w:fmt"), fmt)
    if start is not None:
        pgNum.set(qn("w:start"), start)
    sectPr.append(pgNum)

# ----------------------------------------------------------------------------
# TRÌNH DỰNG BÁO CÁO CÓ CẤU TRÚC (TỰ THU THẬP MỤC LỤC, BẢNG, HÌNH)
# ----------------------------------------------------------------------------

class DncReportBuilder:
    def __init__(self):
        self.doc = docx.Document()
        # Đặt font mặc định Normal là Times New Roman 13pt
        normal_style = self.doc.styles["Normal"]
        normal_style.font.name = "Times New Roman"
        normal_style.font.size = Pt(13)
        rPr = normal_style._element.get_or_add_rPr()
        rFonts = rPr.find(qn("w:rFonts"))
        if rFonts is None:
            rFonts = OxmlElement("w:rFonts")
            rPr.insert(0, rFonts)
        for attr in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
            rFonts.set(qn(attr), "Times New Roman")

        # Tắt chế độ tự nén ảnh 200 DPI của Microsoft Word để giữ nguyên độ nét gốc 350–600 DPI khi mở/in .docx
        settings_el = self.doc.settings.element
        if settings_el.find(qn("w:doNotCompressImages")) is None:
            settings_el.append(OxmlElement("w:doNotCompressImages"))

        self.toc_entries = []    # (title, bm_name, level)
        self.table_entries = []  # (caption, bm_name)
        self.figure_entries = [] # (caption, bm_name)
        self.embedded_images = [] # danh sách đường dẫn ảnh gốc theo đúng thứ tự xuất hiện để nâng nét PDF
        self.raw_lines = []
        self.body_items = []     # deferred body operations so front matter renders first

    # Ghi nhận các phần tử nội dung (sẽ render vào Section 2)
    def chapter(self, title):
        bm = f"bm_ch_{len(self.toc_entries)+1}"
        self.toc_entries.append((title.upper(), bm, 1))
        self.body_items.append(("chapter", title.upper(), bm))
        self.raw_lines.append("\n" + title.upper())

    def special_heading(self, title):
        bm = f"bm_sp_{len(self.toc_entries)+1}"
        self.toc_entries.append((title.upper(), bm, 1))
        self.body_items.append(("special", title.upper(), bm))
        self.raw_lines.append("\n" + title.upper())

    def h1(self, title):
        bm = f"bm_h1_{len(self.toc_entries)+1}"
        self.toc_entries.append((title, bm, 2))
        self.body_items.append(("h1", title, bm))
        self.raw_lines.append("\n" + title)

    def h2(self, title):
        bm = f"bm_h2_{len(self.toc_entries)+1}"
        self.toc_entries.append((title, bm, 3))
        self.body_items.append(("h2", title, bm))
        self.raw_lines.append("\n" + title)

    def p(self, text, bold=False, italic=False):
        self.body_items.append(("p", text, bold, italic))
        self.raw_lines.append(text)

    def ref(self, text):
        self.body_items.append(("ref", text))
        self.raw_lines.append(text)

    def bullet(self, lead_bold, text):
        self.body_items.append(("bullet", lead_bold, text))
        self.raw_lines.append(f"- {lead_bold}{text}")

    def code_block(self, code_text):
        self.body_items.append(("code", code_text))

    def table(self, caption, headers, rows, col_widths_cm=None, font_size=11.5, align_cols=None):
        bm = f"bm_tbl_{len(self.table_entries)+1}"
        self.table_entries.append((caption, bm))
        self.body_items.append(("table", caption, bm, headers, rows, col_widths_cm, font_size, align_cols))
        self.raw_lines.append("\n" + caption)

    def figure(self, img_path, caption, max_w_cm=15.0, max_h_cm=18.5, border=False, landscape=False):
        bm = f"bm_fig_{len(self.figure_entries)+1}"
        self.figure_entries.append((caption, bm))
        self.body_items.append(("figure", str(img_path), caption, bm, max_w_cm, max_h_cm, border, landscape))
        self.raw_lines.append("\n" + caption)

    def build_cover_page(self):
        sec = self.doc.sections[0]
        tool_formatter.set_dnc_margins(sec)
        tool_formatter.add_decorative_border(sec)
        sec.different_first_page_header_footer = True

        # 1. Trường & Khoa
        add_styled_p(self.doc, "TRƯỜNG ĐẠI HỌC NAM CẦN THƠ", font_size=Pt(14), bold=False,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(4), space_after=Pt(2),
                     line_spacing=1.1, first_line_indent=Cm(0))
        add_styled_p(self.doc, "KHOA CÔNG NGHỆ THÔNG TIN", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(0), space_after=Pt(8),
                     line_spacing=1.1, first_line_indent=Cm(0))

        # 2. Logo chính thức Trường Đại học Nam Cần Thơ (từ admin_tool_dnc-main)
        if os.path.exists(LOGO_PATH):
            p_logo = self.doc.add_paragraph()
            p_logo.alignment = WD_ALIGN_PARAGRAPH.CENTER
            p_logo.paragraph_format.space_before = Pt(4)
            p_logo.paragraph_format.space_after = Pt(10)
            p_logo.paragraph_format.first_line_indent = Cm(0)
            p_logo.add_run().add_picture(LOGO_PATH, width=Cm(4.0))

        # 3. Thông tin Nhóm sinh viên thực hiện (2 thành viên theo yêu cầu phân công)
        add_styled_p(self.doc, "NHÓM SINH VIÊN THỰC HIỆN", font_size=Pt(13), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(0), space_after=Pt(4),
                     line_spacing=1.15, first_line_indent=Cm(0))

        tbl_sv = self.doc.add_table(rows=3, cols=3)
        tbl_sv.alignment = WD_TABLE_ALIGNMENT.CENTER
        remove_table_borders(tbl_sv)
        sv_widths = [Cm(8.4), Cm(3.2), Cm(2.8)]
        sv_rows = [
            ("Họ và tên sinh viên", "MSSV", "Lớp"),
            ("1. ĐINH VĂN LẮM (Nhóm trưởng)", "235292", "DH23TIN06"),
            ("2. HUỲNH PHÚ QUÍ", "235323", "DH23TIN06"),
        ]
        for r_idx, r_data in enumerate(sv_rows):
            row = tbl_sv.rows[r_idx]
            set_row_cant_split(row)
            for c_idx, val in enumerate(r_data):
                cell = row.cells[c_idx]
                cell.width = sv_widths[c_idx]
                set_cell_margins(cell, top=35, bottom=35, left=70, right=70)
                p = cell.paragraphs[0]
                p.alignment = WD_ALIGN_PARAGRAPH.LEFT if c_idx == 0 else WD_ALIGN_PARAGRAPH.CENTER
                p.paragraph_format.space_before = Pt(0)
                p.paragraph_format.space_after = Pt(0)
                p.paragraph_format.line_spacing = 1.15
                p.paragraph_format.first_line_indent = Cm(0)
                run = p.add_run(val)
                is_hdr = (r_idx == 0)
                enforce_tnr(run, "Times New Roman", Pt(12.5 if not is_hdr else 12),
                            bold=True, italic=is_hdr)

        # 4. Tên đề tài (cỡ chữ 20 in đậm theo đúng Quyết định 309/QĐ-ĐHNCT)
        add_styled_p(self.doc, "ĐỀ TÀI", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(14), space_after=Pt(6),
                     line_spacing=1.15, first_line_indent=Cm(0))
        add_styled_p(
            self.doc,
            "XÂY DỰNG PHẦN MỀM DESKTOP BÁN HÀNG\nVÀ QUẢN LÝ CỬA HÀNG MÁY ẢNH VIỆT NAM\nBẰNG JAVA SWING VÀ MYSQL",
            font_size=Pt(18.5), bold=True, align=WD_ALIGN_PARAGRAPH.CENTER,
            space_before=Pt(0), space_after=Pt(6), line_spacing=1.22, first_line_indent=Cm(0)
        )
        add_styled_p(
            self.doc,
            "(BUILDING A DESKTOP SALES AND STORE MANAGEMENT SOFTWARE FOR MAY ANH VIET NAM USING JAVA SWING AND MYSQL)",
            font_size=Pt(11), italic=True, align=WD_ALIGN_PARAGRAPH.CENTER,
            space_before=Pt(0), space_after=Pt(16), line_spacing=1.15, first_line_indent=Cm(0)
        )

        # 5. Khối Báo cáo học phần (chuẩn DNC QĐ 309)
        add_styled_p(self.doc, "BÁO CÁO ĐỒ ÁN MÔN HỌC", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(2), space_after=Pt(4),
                     line_spacing=1.15, first_line_indent=Cm(0))
        add_styled_p(self.doc, "Học phần: Lập trình Ứng dụng Java & Cơ sở dữ liệu", font_size=Pt(13), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(0), space_after=Pt(4),
                     line_spacing=1.15, first_line_indent=Cm(0))
        add_styled_p(self.doc, "Học kỳ I — Năm học 2026 – 2027", font_size=Pt(13), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(0), space_after=Pt(8),
                     line_spacing=1.15, first_line_indent=Cm(0))
        add_styled_p(self.doc, "NGÀNH: CÔNG NGHỆ THÔNG TIN", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(2), space_after=Pt(4),
                     line_spacing=1.15, first_line_indent=Cm(0))
        add_styled_p(self.doc, "Mã số ngành: 7480201", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(0), space_after=Pt(38),
                     line_spacing=1.15, first_line_indent=Cm(0))

        # 6. Địa điểm & Thời gian
        add_styled_p(self.doc, "Cần Thơ, Tháng 12/2026", font_size=Pt(13), bold=False,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6), space_after=Pt(0),
                     line_spacing=1.15, first_line_indent=Cm(0))

    def _add_toc_row(self, title, bm_name, level=1, keep_with_next=False, compact=False):
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.LEFT
        pf = p.paragraph_format
        pf.space_before = Pt(0.8) if compact else (Pt(3) if level == 1 else Pt(1.5))
        pf.space_after = Pt(0.5) if compact else Pt(1.5)
        pf.line_spacing = 1.06 if compact else 1.15
        pf.right_indent = Cm(0.95)
        pf.keep_with_next = keep_with_next
        pf.tab_stops.add_tab_stop(Cm(15.5), WD_TAB_ALIGNMENT.RIGHT, WD_TAB_LEADER.DOTS)

        if level == 1:
            pf.left_indent = Cm(0)
            pf.first_line_indent = Cm(0)
            sz, b, it = Pt(13), True, False
        elif level == 2:
            pf.left_indent = Cm(0.35 if compact else 0.75)
            pf.first_line_indent = Cm(0)
            sz, b, it = Pt(11.5 if compact else 12.5), False, False
        else:
            pf.left_indent = Cm(1.45)
            pf.first_line_indent = Cm(0)
            sz, b, it = Pt(12), False, True

        r1 = p.add_run(title + "\t")
        enforce_tnr(r1, "Times New Roman", sz, bold=b, italic=it)
        add_pageref_field(p, bm_name, font_size=sz, bold=b, italic=it)

    def build_front_matter(self):
        # BỎ TRANG GIẢNG VIÊN ĐÁNH GIÁ — TỪ TRANG BÌA ĐI THẲNG TỚI MỤC LỤC (số trang La Mã i, ii, iii...)
        sec_front = self.doc.add_section(WD_SECTION.NEW_PAGE)
        tool_formatter.set_dnc_margins(sec_front)
        tool_formatter.remove_pg_borders(sec_front)
        sec_front.different_first_page_header_footer = False
        add_footer_page_number(sec_front, fmt="lowerRoman", start="1")

        # 1. MỤC LỤC
        add_styled_p(self.doc, "MỤC LỤC", font_size=Pt(14), bold=True,
                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6), space_after=Pt(8),
                     first_line_indent=Cm(0))
        add_styled_p(self.doc, "Trang", font_size=Pt(13), italic=True,
                     align=WD_ALIGN_PARAGRAPH.RIGHT, space_before=Pt(0), space_after=Pt(4),
                     first_line_indent=Cm(0))

        self._add_toc_row("DANH SÁCH BẢNG", "bm_front_tables", level=1)
        self._add_toc_row("DANH SÁCH HÌNH", "bm_front_figures", level=1)
        self._add_toc_row("DANH MỤC TỪ VIẾT TẮT", "bm_front_abbr", level=1)
        for idx, (title, bm, lvl) in enumerate(self.toc_entries):
            next_is_child = (idx + 1 < len(self.toc_entries) and self.toc_entries[idx + 1][2] > lvl)
            self._add_toc_row(title, bm, level=lvl, keep_with_next=(lvl == 1 and next_is_child))

        # 2. DANH SÁCH BẢNG
        self.doc.add_page_break()
        p_tbl_hdr = add_styled_p(self.doc, "DANH SÁCH BẢNG", font_size=Pt(14), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6), space_after=Pt(8),
                                 first_line_indent=Cm(0))
        add_bookmark(p_tbl_hdr, "bm_front_tables")
        add_styled_p(self.doc, "Trang", font_size=Pt(13), italic=True,
                     align=WD_ALIGN_PARAGRAPH.RIGHT, space_before=Pt(0), space_after=Pt(4),
                     first_line_indent=Cm(0))
        for cap, bm in self.table_entries:
            self._add_toc_row(cap, bm, level=2)

        # 3. DANH SÁCH HÌNH
        self.doc.add_page_break()
        p_fig_hdr = add_styled_p(self.doc, "DANH SÁCH HÌNH", font_size=Pt(14), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6), space_after=Pt(8),
                                 first_line_indent=Cm(0))
        add_bookmark(p_fig_hdr, "bm_front_figures")
        add_styled_p(self.doc, "Trang", font_size=Pt(13), italic=True,
                     align=WD_ALIGN_PARAGRAPH.RIGHT, space_before=Pt(0), space_after=Pt(4),
                     first_line_indent=Cm(0))
        for cap, bm in self.figure_entries:
            self._add_toc_row(cap, bm, level=2, compact=True)

        # 4. DANH MỤC TỪ VIẾT TẮT
        self.doc.add_page_break()
        p_ab_hdr = add_styled_p(self.doc, "DANH MỤC TỪ VIẾT TẮT", font_size=Pt(14), bold=True,
                                align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6), space_after=Pt(10),
                                first_line_indent=Cm(0))
        add_bookmark(p_ab_hdr, "bm_front_abbr")

        abbr_rows = [
            ("ACID", "Atomicity, Consistency, Isolation, Durability — Bốn thuộc tính giao dịch CSDL"),
            ("COD", "Cash On Delivery — Thanh toán tiền mặt khi nhận hàng"),
            ("CRUD", "Create, Read, Update, Delete — Bốn thao tác dữ liệu cơ bản"),
            ("CSDL", "Cơ sở dữ liệu"),
            ("CSV", "Comma-Separated Values — Định dạng tệp bảng tính phân tách bằng dấu phẩy"),
            ("DNC", "Trường Đại học Nam Cần Thơ (Nam Can Tho University)"),
            ("EDT", "Event Dispatch Thread — Luồng xử lý sự kiện giao diện trong Java Swing"),
            ("ERD", "Entity Relationship Diagram — Sơ đồ thực thể kết hợp"),
            ("FK / PK", "Foreign Key (Khóa ngoại) / Primary Key (Khóa chính)"),
            ("GUI", "Graphical User Interface — Giao diện đồ họa người dùng"),
            ("JDBC", "Java Database Connectivity — Chuẩn kết nối CSDL quan hệ của ngôn ngữ Java"),
            ("JSON", "JavaScript Object Notation — Định dạng trao đổi dữ liệu có cấu trúc"),
            ("JVM", "Java Virtual Machine — Máy ảo thực thi mã byte Java"),
            ("LRU", "Least Recently Used — Thuật toán quản lý bộ nhớ đệm theo tần suất dùng gần nhất"),
            ("PBKDF2", "Password-Based Key Derivation Function 2 — Thuật toán băm mật khẩu an toàn"),
            ("POS", "Point Of Sale — Hệ thống bán hàng trực tiếp tại quầy"),
            ("QR", "Quick Response — Mã vạch ma trận hai chiều dùng thanh toán chuyển khoản"),
            ("SKU", "Stock Keeping Unit — Mã định danh đơn vị lưu kho sản phẩm"),
            ("SQL", "Structured Query Language — Ngôn ngữ truy vấn có cấu trúc"),
            ("UAT", "User Acceptance Testing — Kiểm thử nghiệm thu người dùng"),
            ("UML", "Unified Modeling Language — Ngôn ngữ mô hình hóa thống nhất"),
            ("UUID", "Universally Unique Identifier — Định danh duy nhất toàn cục 128-bit"),
        ]
        self._render_word_table(
            headers=["Từ viết tắt", "Giải thích đầy đủ"],
            rows=abbr_rows,
            col_widths_cm=[3.2, 12.3],
            font_size=12.0,
            align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT]
        )

    def _render_word_table(self, headers, rows, col_widths_cm=None, font_size=11.5, align_cols=None):
        ncols = len(headers)
        if col_widths_cm is None:
            col_widths_cm = [15.5 / ncols] * ncols
        if align_cols is None:
            align_cols = [WD_ALIGN_PARAGRAPH.LEFT] * ncols

        tbl = self.doc.add_table(rows=1 + len(rows), cols=ncols)
        tbl.alignment = WD_TABLE_ALIGNMENT.CENTER
        tbl.autofit = False
        set_table_borders(tbl, color="4B5563", sz="4")

        # Header row
        hdr_row = tbl.rows[0]
        set_row_cant_split(hdr_row)
        set_row_header(hdr_row)
        for ci, htext in enumerate(headers):
            cell = hdr_row.cells[ci]
            cell.width = Cm(col_widths_cm[ci])
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            set_cell_shading(cell, "E8EEF5")
            set_cell_margins(cell, top=75, bottom=75, left=85, right=85)
            p = cell.paragraphs[0]
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER
            p.paragraph_format.space_before = Pt(0)
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.1
            p.paragraph_format.first_line_indent = Cm(0)
            p.paragraph_format.keep_with_next = True
            r = p.add_run(htext)
            enforce_tnr(r, "Times New Roman", Pt(font_size), bold=True)

        # Data rows
        for ri, rdata in enumerate(rows):
            row = tbl.rows[ri + 1]
            set_row_cant_split(row)
            bg = "FAFAFC" if ri % 2 == 1 else "FFFFFF"
            for ci, val in enumerate(rdata):
                cell = row.cells[ci]
                cell.width = Cm(col_widths_cm[ci])
                cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
                if bg != "FFFFFF":
                    set_cell_shading(cell, bg)
                set_cell_margins(cell, top=60, bottom=60, left=85, right=85)
                p = cell.paragraphs[0]
                p.alignment = align_cols[ci]
                p.paragraph_format.space_before = Pt(0)
                p.paragraph_format.space_after = Pt(0)
                p.paragraph_format.line_spacing = 1.12
                p.paragraph_format.first_line_indent = Cm(0)
                r = p.add_run(str(val))
                enforce_tnr(r, "Times New Roman", Pt(font_size), bold=False)

        # Thêm khoảng trống nhỏ sau bảng
        spacer = self.doc.add_paragraph()
        spacer.paragraph_format.space_before = Pt(0)
        spacer.paragraph_format.space_after = Pt(4)
        spacer.paragraph_format.line_spacing = 1.0

    def _add_picture_fitted(self, img_path, max_w_cm, max_h_cm, border=False, tight=False, page_break_before=False):
        p = self.doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_before = Pt(0 if tight else 6)
        p.paragraph_format.space_after = Pt(2 if tight else 3)
        p.paragraph_format.first_line_indent = Cm(0)
        p.paragraph_format.keep_with_next = True
        if page_break_before:
            p.paragraph_format.page_break_before = True

        with Image.open(img_path) as im:
            iw, ih = im.size
        aspect = iw / float(ih)
        w_cm = max_w_cm
        h_cm = w_cm / aspect
        if h_cm > max_h_cm:
            h_cm = max_h_cm
            w_cm = h_cm * aspect

        run = p.add_run()
        inline = run.add_picture(img_path, width=Cm(w_cm))
        self.embedded_images.append(str(img_path))
        if border:
            # Thêm viền mảnh 0.75pt màu xám nhạt cho ảnh chụp giao diện để không bị hòa nền trắng
            pic = inline._inline.graphic.graphicData.pic
            spPr = pic.spPr
            ln = parse_xml(
                f'<a:ln {nsdecls("a")} w="9525">'
                '<a:solidFill><a:srgbClr val="94A3B8"/></a:solidFill>'
                '</a:ln>'
            )
            spPr.append(ln)
        return p

    def build_body(self):
        sec_body = self.doc.add_section(WD_SECTION.NEW_PAGE)
        tool_formatter.set_dnc_margins(sec_body)
        tool_formatter.remove_pg_borders(sec_body)
        sec_body.different_first_page_header_footer = False
        add_footer_page_number(sec_body, fmt="decimal", start="1")

        first_ch = True
        in_landscape = False
        total_items = len(self.body_items)
        for idx, item in enumerate(self.body_items):
            kind = item[0]
            if kind == "chapter":
                _, title, bm = item
                if not first_ch:
                    self.doc.add_page_break()
                else:
                    first_ch = False
                p = add_styled_p(self.doc, title, font_size=Pt(14), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6),
                                 space_after=Pt(12), first_line_indent=Cm(0), keep_with_next=True)
                add_bookmark(p, bm)

            elif kind == "special":
                _, title, bm = item
                self.doc.add_page_break()
                p = add_styled_p(self.doc, title, font_size=Pt(14), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(6),
                                 space_after=Pt(12), first_line_indent=Cm(0), keep_with_next=True)
                add_bookmark(p, bm)

            elif kind == "h1":
                _, title, bm = item
                p = add_styled_p(self.doc, title.upper(), font_size=Pt(13), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.LEFT, space_before=Pt(12),
                                 space_after=Pt(4), first_line_indent=Cm(0), keep_with_next=True)
                add_bookmark(p, bm)

            elif kind == "h2":
                _, title, bm = item
                p = add_styled_p(self.doc, title, font_size=Pt(13), bold=True,
                                 align=WD_ALIGN_PARAGRAPH.LEFT, space_before=Pt(8),
                                 space_after=Pt(3), first_line_indent=Cm(1.0), keep_with_next=True)
                add_bookmark(p, bm)

            elif kind == "p":
                _, text, bold, italic = item
                add_styled_p(self.doc, text, font_size=Pt(13), bold=bold, italic=italic,
                             align=WD_ALIGN_PARAGRAPH.JUSTIFY, space_before=Pt(6),
                             space_after=Pt(0), line_spacing=1.2, first_line_indent=Cm(1.0))

            elif kind == "ref":
                _, text = item
                add_styled_p(self.doc, text, font_size=Pt(13), bold=False, italic=False,
                             align=WD_ALIGN_PARAGRAPH.LEFT, space_before=Pt(4),
                             space_after=Pt(2), line_spacing=1.2,
                             left_indent=Cm(1.0), first_line_indent=Cm(-1.0))

            elif kind == "bullet":
                _, lead_bold, text = item
                p = self.doc.add_paragraph()
                p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
                pf = p.paragraph_format
                pf.space_before = Pt(2.5)
                pf.space_after = Pt(2)
                pf.line_spacing = 1.2
                pf.left_indent = Cm(1.5)
                pf.first_line_indent = Cm(-0.5)
                r0 = p.add_run("- ")
                enforce_tnr(r0, "Times New Roman", Pt(13), bold=False)
                if lead_bold:
                    rb = p.add_run(lead_bold)
                    enforce_tnr(rb, "Times New Roman", Pt(13), bold=True)
                rt = p.add_run(text)
                enforce_tnr(rt, "Times New Roman", Pt(13), bold=False)

            elif kind == "code":
                _, code_text = item
                tbl = self.doc.add_table(rows=1, cols=1)
                tbl.alignment = WD_TABLE_ALIGNMENT.CENTER
                set_table_borders(tbl, color="CBD5E1", sz="4")
                cell = tbl.rows[0].cells[0]
                cell.width = Cm(15.5)
                set_row_cant_split(tbl.rows[0])
                set_cell_shading(cell, "F8FAFC")
                set_cell_margins(cell, top=80, bottom=80, left=120, right=120)
                p = cell.paragraphs[0]
                p.alignment = WD_ALIGN_PARAGRAPH.LEFT
                p.paragraph_format.space_before = Pt(0)
                p.paragraph_format.space_after = Pt(0)
                p.paragraph_format.line_spacing = 1.08
                p.paragraph_format.first_line_indent = Cm(0)
                r = p.add_run(code_text)
                enforce_tnr(r, "Consolas", Pt(9.5), bold=False)
                sp = self.doc.add_paragraph()
                sp.paragraph_format.space_before = Pt(0)
                sp.paragraph_format.space_after = Pt(3)

            elif kind == "table":
                _, caption, bm, headers, rows, widths, fsize, aligns = item
                p_cap = add_styled_p(self.doc, caption, font_size=Pt(13), bold=True,
                                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(8),
                                     space_after=Pt(4), first_line_indent=Cm(0), keep_with_next=True)
                add_bookmark(p_cap, bm)
                self._render_word_table(headers, rows, widths, fsize, aligns)

            elif kind == "figure":
                _, img_path, caption, bm, max_w, max_h, border, landscape = item
                next_is_landscape = (
                    idx + 1 < total_items
                    and self.body_items[idx + 1][0] == "figure"
                    and self.body_items[idx + 1][7] is True
                )
                need_pb = False
                if landscape:
                    if not in_landscape:
                        sec_land = self.doc.add_section(WD_SECTION.NEW_PAGE)
                        set_dnc_landscape_margins(sec_land)
                        tool_formatter.remove_pg_borders(sec_land)
                        sec_land.different_first_page_header_footer = False
                        add_footer_page_number(sec_land, fmt="decimal", start=None)
                        in_landscape = True
                    else:
                        need_pb = True

                self._add_picture_fitted(img_path, max_w, max_h, border=border, tight=landscape, page_break_before=need_pb)
                p_cap = add_styled_p(self.doc, caption, font_size=Pt(12.5), bold=True, italic=True,
                                     align=WD_ALIGN_PARAGRAPH.CENTER, space_before=Pt(2 if landscape else 3),
                                     space_after=Pt(0 if landscape else 8), first_line_indent=Cm(0))
                add_bookmark(p_cap, bm)

                if landscape and not next_is_landscape:
                    sec_port = self.doc.add_section(WD_SECTION.NEW_PAGE)
                    sec_port.orientation = WD_ORIENT.PORTRAIT
                    tool_formatter.set_dnc_margins(sec_port)
                    tool_formatter.remove_pg_borders(sec_port)
                    sec_port.different_first_page_header_footer = False
                    add_footer_page_number(sec_port, fmt="decimal", start=None)
                    in_landscape = False

    def save_and_export(self):
        self.build_cover_page()
        self.build_front_matter()
        self.build_body()
        self.doc.save(OUT_DOCX)
        Path(OUT_RAW).write_text("\n".join(self.raw_lines), encoding="utf-8")
        print(f"Saved initial DOCX: {OUT_DOCX}")

        # Dùng Microsoft Word COM cập nhật chính xác 100% số trang PAGEREF trong Mục lục, Danh sách Bảng/Hình,
        # lưu lại .docx, xuất .doc (Word 97-2003) và xuất .pdf chuẩn in ấn!
        import win32com.client
        word = win32com.client.Dispatch("Word.Application")
        word.Visible = False
        word.DisplayAlerts = 0
        try:
            doc = word.Documents.Open(os.path.abspath(OUT_DOCX))
            doc.Repaginate()
            # Cập nhật toàn bộ field trong thân bài và header/footer
            doc.Fields.Update()
            for story in doc.StoryRanges:
                story.Fields.Update()
                nxt = story.NextStoryRange
                while nxt is not None:
                    nxt.Fields.Update()
                    nxt = nxt.NextStoryRange
            doc.Repaginate()
            doc.Fields.Update()
            doc.Save()

            # Xuất Word 97-2003 (.doc) chuẩn bằng Word COM (wdFormatDocument = 0)
            doc.SaveAs2(os.path.abspath(OUT_DOC), FileFormat=0)
            # Xuất PDF chuẩn in ấn (wdExportFormatPDF = 17, OptimizeFor=0 Print)
            doc.ExportAsFixedFormat(os.path.abspath(OUT_PDF), 17, OpenAfterExport=False, OptimizeFor=0)
            total_pages = doc.ComputeStatistics(2)  # wdStatisticPages = 2
            doc.Close(0)
            print(f"Word COM update & export succeeded! Total pages: {total_pages}")
        finally:
            word.Quit()

        # Thay thế các ảnh bị Word tự hạ xuống 200 DPI JPEG trong PDF bằng chính ảnh PNG gốc 350–600 DPI không nén
        self._upgrade_pdf_images_lossless(OUT_PDF)
        print(f"  - DOCX: {OUT_DOCX}")
        print(f"  - DOC : {OUT_DOC}")
        print(f"  - PDF : {OUT_PDF}")

    def _upgrade_pdf_images_lossless(self, pdf_path):
        import pymupdf
        pdf = pymupdf.open(pdf_path)
        # Bỏ qua ảnh đầu tiên ở trang 1 (logo DNC trên trang bìa)
        body_slots = []
        seen_xrefs = set()
        for p_idx in range(1, len(pdf)):
            page = pdf[p_idx]
            for img in page.get_images(full=True):
                xref = img[0]
                if xref in seen_xrefs:
                    continue
                rects = page.get_image_rects(xref)
                if not rects:
                    continue
                seen_xrefs.add(xref)
                body_slots.append((p_idx, xref, img[2], img[3]))

        if len(body_slots) != len(self.embedded_images):
            print(f"[WARN] PDF image count ({len(body_slots)}) != embedded ({len(self.embedded_images)}), skipping lossless swap.")
            pdf.close()
            return

        replaced = 0
        for (p_idx, xref, pw, ph), orig_path in zip(body_slots, self.embedded_images):
            with Image.open(orig_path) as im:
                ow, oh = im.size
            pdf_aspect = pw / float(ph)
            orig_aspect = ow / float(oh)
            if abs(pdf_aspect - orig_aspect) > 0.08:
                print(f"[WARN] Aspect mismatch on P{p_idx+1} ({orig_path}): pdf={pdf_aspect:.2f}, orig={orig_aspect:.2f}")
                continue
            pdf[p_idx].replace_image(xref, filename=orig_path)
            replaced += 1

        tmp_pdf = pdf_path + ".sharp.pdf"
        pdf.save(tmp_pdf, garbage=4, deflate=True)
        pdf.close()
        os.replace(tmp_pdf, pdf_path)
        print(f"Lossless PDF image upgrade complete: replaced {replaced}/{len(self.embedded_images)} images at original full PNG resolution!")

# ----------------------------------------------------------------------------
# NỘI DUNG CHI TIẾT BÁO CÁO ĐỒ ÁN MÁY ẢNH VIỆT NAM (5 CHƯƠNG + TLTK + PHỤ LỤC)
# ----------------------------------------------------------------------------

def populate_report(r: DncReportBuilder):
    # ========================================================================
    # CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI VÀ PHÂN CÔNG NHIỆM VỤ
    # ========================================================================
    r.chapter("CHƯƠNG 1: TỔNG QUAN ĐỀ TÀI VÀ PHÂN CÔNG NHIỆM VỤ")

    r.h1("1.1 Đặt vấn đề và lý do chọn đề tài")
    r.p("Trong những năm gần đây, thị trường thiết bị nhiếp ảnh và quay phim chuyên nghiệp tại Việt Nam phát triển mạnh mẽ cùng với nhu cầu sáng tạo nội dung số, quay dựng thương mại, du lịch và sự kiện. Khác với các cửa hàng bán lẻ hàng tiêu dùng thông thường, một cửa hàng chuyên doanh máy ảnh, ống kính, flycam và thiết bị phòng thu (studio) sở hữu nhiều đặc thù nghiệp vụ phức tạp mà phương thức ghi chép thủ công hoặc bảng tính rời rạc không thể quản lý hiệu quả.")
    r.p("Cụ thể, cùng một dòng máy ảnh hoặc ống kính, cửa hàng thường phải quản lý song song hai mức giá là hàng Chính hãng và hàng Nhập khẩu, kèm theo các biến thể màu sắc hoặc bộ kit ống kính khác nhau. Đặc biệt, mảng thiết bị đã qua sử dụng (máy cũ, ống kính cũ) chiếm tỷ trọng doanh thu rất lớn; mỗi chiếc máy cũ lại là một cá thể duy nhất có số serial, số lần chụp (shutter count), phân hạng ngoại hình (Like new, Đẹp, Khá...), thời hạn bảo hành, số ngày bao test và nằm tại một chi nhánh cụ thể. Bên cạnh đó, giá trị mỗi đơn hàng thiết bị nhiếp ảnh thường dao động từ vài triệu đến hơn một trăm triệu đồng, do đó cửa hàng bắt buộc phải áp dụng chính sách đặt cọc trước khi giao hàng nhằm hạn chế rủi ro hủy đơn ảo.")
    r.p("Từ yêu cầu thực tế đó và định hướng học phần xây dựng ứng dụng Desktop (không phải website) kết nối cơ sở dữ liệu quan hệ, nhóm thực hiện lựa chọn đề tài \"Xây dựng phần mềm Desktop bán hàng và quản lý cửa hàng Máy Ảnh Việt Nam bằng Java Swing và MySQL\". Phần mềm vận hành độc lập 100% offline trên máy tính Windows, không phụ thuộc kết nối Internet hay dịch vụ đám mây bên thứ ba, giúp đảm bảo tốc độ phản hồi tức thì tại quầy bán hàng (POS) và an toàn toàn vẹn dữ liệu giao dịch.")

    r.h1("1.2 Mục tiêu và phạm vi đề tài")
    r.p("Đề tài hướng tới việc xây dựng một hệ thống phần mềm Desktop hoàn chỉnh bằng công nghệ thuần Java 17 Swing kết hợp cơ sở dữ liệu MySQL/MariaDB qua chuẩn JDBC, đáp ứng các mục tiêu cụ thể sau:")
    r.bullet("Thuần Java Swing & chạy 100% offline: ", "Toàn bộ giao diện được xây dựng bằng thư viện Java Swing kết hợp giao diện phẳng hiện đại FlatLaf 3.5.4 và đồ họa Java2D (biểu đồ doanh thu, bộ biểu tượng vector, mã QR nội bộ). Toàn bộ 205 hình ảnh sản phẩm thực tế được lưu cục bộ trong thư mục desktop-app/assets/images/ và giải mã đa luồng kèm bộ nhớ đệm LRU.")
    r.bullet("Thiết kế CSDL quan hệ chuẩn hóa sâu: ", "Xây dựng cơ sở dữ liệu mayanh_vietnam trên MySQL/MariaDB (Engine InnoDB, bộ mã utf8mb4_unicode_ci) gồm 13 bảng chuẩn hóa đầy đủ khóa chính, khóa ngoại, 4 Trigger tự động hóa nghiệp vụ và 3 Stored Procedure xử lý thống kê và xác nhận tiền cọc.")
    r.bullet("Phân quyền chặt chẽ 4 chế độ truy cập: ", "Hệ thống tự động phân luồng không gian làm việc phù hợp cho Khách vãng lai (Guest), Khách hàng (Customer), Nhân viên bán hàng (Staff) và Quản trị viên (Admin); mật khẩu được băm an toàn bằng thuật toán PBKDF2WithHmacSHA256.")
    r.bullet("Bảo toàn dữ liệu tồn kho bằng ACID Transaction: ", "Áp dụng giao dịch JDBC (setAutoCommit(false)) kết hợp cơ chế khóa dòng SELECT ... FOR UPDATE cho mọi thao tác đặt hàng trực tuyến, bán tại quầy (POS) và hủy đơn hoàn trả tồn kho.")

    r.h1("1.3 Đối tượng sử dụng và mô hình nghiệp vụ")
    r.p("Hệ thống phục vụ đồng thời hai khối nghiệp vụ chính là khối khách hàng mua sắm trực tiếp tại showroom/máy trạm trải nghiệm và khối vận hành quản trị cửa hàng, phân tách rõ ràng qua bốn vai trò:")
    r.bullet("Khách vãng lai (Guest): ", "Truy cập chế độ xem tự do không cần tạo tài khoản; có thể duyệt Trang chủ, tìm kiếm và lọc sản phẩm theo nhiều tiêu chí, xem thông số kỹ thuật và máy cũ tại các chi nhánh, so sánh song song tối đa 3 sản phẩm, thêm vào giỏ hàng cục bộ, đặt hàng và thanh toán cọc qua mã QR mô phỏng offline.")
    r.bullet("Khách hàng đã đăng nhập (Customer): ", "Thừa hưởng toàn bộ tính năng mua sắm của Khách vãng lai, đồng thời được đồng bộ danh sách Yêu thích (wishlists) và Giỏ hàng (cart_items) trực tiếp trên MySQL, theo dõi tiến trình xử lý đơn hàng của mình và cập nhật thông tin hồ sơ cá nhân.")
    r.bullet("Nhân viên cửa hàng (Staff): ", "Thực hiện bán hàng trực tiếp tại quầy (POS) cho cả hàng mới lẫn máy cũ, in hóa đơn ngay trên ứng dụng, xử lý đơn đặt hàng, xác nhận nhận tiền cọc thủ công, xuất báo cáo dạng CSV và tra cứu kho hàng, kho máy cũ, thông tin khách hàng và chi nhánh.")
    r.bullet("Quản trị viên (Admin): ", "Sở hữu toàn quyền quản trị hệ thống: theo dõi Dashboard tổng quan và biểu đồ doanh thu 6/12 tháng, quản lý thêm/sửa/xóa (CRUD) sản phẩm kèm tải ảnh từ máy tính và quản lý biến thể, quản lý kho máy cũ, danh mục cha-con, thương hiệu, chi nhánh và phân quyền tài khoản nhân sự.")

    r.h1("1.4 Phân công nhiệm vụ thành viên nhóm")
    r.p("Đồ án được thực hiện bởi nhóm gồm 02 thành viên thuộc lớp DH23TIN06, Khoa Công nghệ Thông tin, Trường Đại học Nam Cần Thơ. Căn cứ vào năng lực chuyên môn thực tế của từng thành viên — trong đó Đinh Văn Lắm có thế mạnh về lập trình ứng dụng Java Swing và tích hợp hệ thống, còn Huỳnh Phú Quí đảm nhận chuyên sâu công tác phân tích nghiệp vụ, thiết kế cơ sở dữ liệu MySQL, chuẩn hóa dữ liệu mẫu, xây dựng sơ đồ phân tích thiết kế và biên soạn tài liệu kỹ thuật — nhóm đã thống nhất phân chia khối lượng công việc rõ ràng, minh bạch như trình bày tại Bảng 1.1.")

    r.table(
        "Bảng 1.1: Bảng phân công nhiệm vụ chi tiết của các thành viên trong nhóm",
        headers=["Thành viên", "Vai trò", "Phạm vi nhiệm vụ được phân công", "Tỷ lệ"],
        rows=[
            (
                "Đinh Văn Lắm\nMSSV: 235292\nLớp: DH23TIN06",
                "Nhóm trưởng\n(Lập trình Java Swing &\nKiến trúc hệ thống)",
                "- Phân tích kiến trúc phân tầng và lựa chọn công nghệ (Java 17, Swing, FlatLaf 3.5.4, JDBC, Gradle).\n"
                "- Lập trình toàn bộ 48 tệp mã nguồn Java (10.234 dòng lệnh thực thi) trong module desktop-app.\n"
                "- Xây dựng giao diện 4 chế độ truy cập, luồng Quên/Đặt lại mật khẩu OTP, Đổi mật khẩu, các thành phần đồ họa Java2D (NavIcons, BarChart, QrCodeBox, RoundedPanel) và cơ chế tải ảnh đa luồng LRU Cache (ImageStore).\n"
                "- Lập trình tầng JDBC (DatabaseClient, DatabaseConfig): xác thực PBKDF2-SHA256, Transaction khóa dòng FOR UPDATE, gọi Stored Procedure và xử lý ngoại lệ Trigger.\n"
                "- Viết bộ kiểm thử tự động JUnit 5 (DesktopVerificationTest), rà soát lỗi giao diện, đóng gói ứng dụng và viết kịch bản chạy 1 chạm (start-app.bat).",
                "55%"
            ),
            (
                "Huỳnh Phú Quí\nMSSV: 235323\nLớp: DH23TIN06",
                "Thành viên\n(Cơ sở dữ liệu MySQL,\nPhân tích sơ đồ &\nViết báo cáo chuẩn DNC)",
                "- Khảo sát yêu cầu nghiệp vụ cửa hàng thiết bị nhiếp ảnh (giá kép, biến thể, máy cũ theo serial/shutter, quy tắc tiền cọc theo bậc).\n"
                "- Thiết kế mô hình thực thể kết hợp (ERD) và lược đồ quan hệ chuẩn hóa 3NF gồm 13 bảng dữ liệu InnoDB (01_schema.sql).\n"
                "- Thiết kế quy tắc ràng buộc khóa ngoại, chỉ mục, đặc tả logic 4 Trigger và 3 Stored Procedure trên MySQL/MariaDB.\n"
                "- Thu thập, làm sạch, kiểm duyệt và nhập bộ dữ liệu mẫu thực tế (02_seed_data.sql: 101 sản phẩm, 83 máy cũ, 24 danh mục, 41 thương hiệu, 5 chi nhánh, 11 đơn mẫu, 205 ảnh sản phẩm cục bộ) và kiểm tra tính nhất quán trên phpMyAdmin/MySQL.\n"
                "- Vẽ hệ thống sơ đồ phân tích thiết kế (Use Case, Activity, Sequence, ERD), lập kịch bản kiểm thử nghiệm thu (UAT) và biên soạn, định dạng hoàn chỉnh báo cáo theo chuẩn Quyết định 309/QĐ-ĐHNCT.",
                "45%"
            )
        ],
        col_widths_cm=[3.3, 3.0, 7.9, 1.3],
        font_size=11.0,
        align_cols=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER]
    )

    r.p("Để đảm bảo hai mảng công việc lập trình và cơ sở dữ liệu — báo cáo khớp nối đồng bộ mà không gây chồng chéo, nhóm xây dựng lộ trình thực hiện trong 06 tuần theo Bảng 1.2.")

    r.table(
        "Bảng 1.2: Kế hoạch và tiến độ thực hiện đồ án theo từng tuần",
        headers=["Giai đoạn", "Nội dung công việc chính", "Người phụ trách chính", "Sản phẩm bàn giao"],
        rows=[
            ("Tuần 1", "Khảo sát nghiệp vụ bán máy ảnh, chốt phạm vi 4 vai trò và quy tắc tiền cọc.", "Cả hai thành viên", "Đặc tả yêu cầu & Ma trận phân quyền"),
            ("Tuần 2", "Thiết kế ERD 13 bảng, viết script 01_schema.sql (bảng, khóa ngoại, Trigger, Procedure).", "Huỳnh Phú Quí (chính)\nĐinh Văn Lắm (rà soát)", "Sơ đồ ERD & tệp database/01_schema.sql"),
            ("Tuần 3", "Chuẩn hóa dữ liệu 101 SP, 83 máy cũ, 205 ảnh cục bộ; xây dựng khung MainFrame, JDBC & Auth.", "Huỳnh Phú Quí (dữ liệu)\nĐinh Văn Lắm (code)", "Tệp 02_seed_data.sql & Khung Swing + JDBC"),
            ("Tuần 4", "Lập trình phân hệ Mua sắm (Trang chủ, Cửa hàng, Chi tiết, So sánh, Giỏ hàng, QR cọc).", "Đinh Văn Lắm", "Hoàn thiện phân hệ Guest & Customer"),
            ("Tuần 5", "Lập trình phân hệ POS, Đơn hàng, Dashboard, CRUD kho; vẽ đủ 10 sơ đồ UML/ERD.", "Đinh Văn Lắm (code)\nHuỳnh Phú Quí (sơ đồ)", "Ứng dụng hoàn chỉnh & 10 sơ đồ UML/ERD"),
            ("Tuần 6", "Kiểm thử tích hợp JUnit 5 & UAT, rà soát thuần Java Swing, hoàn thiện báo cáo chuẩn DNC.", "Cả hai thành viên", "Bản đóng gói Desktop & Báo cáo (.docx/.pdf)"),
        ],
        col_widths_cm=[1.8, 6.0, 3.5, 4.2],
        font_size=11.0,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT]
    )

    # ========================================================================
    # CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ SỬ DỤNG
    # ========================================================================
    r.chapter("CHƯƠNG 2: CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ SỬ DỤNG")

    r.h1("2.1 Tổng quan ngôn ngữ Java 17 và thư viện Java Swing")
    r.p("Java 17 (Long-Term Support — LTS) là phiên bản nền tảng ổn định lâu dài của ngôn ngữ lập trình hướng đối tượng Java, cung cấp nhiều cải tiến quan trọng phục vụ phát triển phần mềm doanh nghiệp như lớp bản ghi bất biến (record), biểu thức switch tăng cường, pattern matching cho toán tử instanceof và hiệu năng quản lý bộ nhớ tốt hơn trên máy ảo JVM. Trong đồ án này, Java 17 giúp định nghĩa gọn nhẹ các đối tượng truyền tải dữ liệu như DatabaseConfig, UserSession, OrderResult, DepositStatusResult và DashboardStats mà không cần mã nguồn dư thừa.")
    r.p("Java Swing là bộ công cụ xây dựng giao diện người dùng đồ họa (GUI) chuẩn thuộc thư viện Java Foundation Classes (JFC). Khác với các thành phần AWT phụ thuộc hệ điều hành, các thành phần Swing (JFrame, JPanel, JDialog, JTable, JTabbedPane, CardLayout...) được vẽ hoàn toàn bằng Java (lightweight components), cho phép tùy biến giao diện sâu bằng API đồ họa Java2D (Graphics2D). Một nguyên tắc cốt lõi của Swing là mô hình đơn luồng trên Event Dispatch Thread (EDT): mọi cập nhật giao diện phải thực hiện trên EDT, trong khi các tác vụ tốn thời gian như truy vấn cơ sở dữ liệu MySQL hay giải mã tệp ảnh kích thước lớn phải được tách sang luồng nền thông qua SwingWorker hoặc ExecutorService để tránh hiện tượng đơ cửa sổ ứng dụng.")

    r.h1("2.2 Thư viện giao diện FlatLaf và các thư viện hỗ trợ")
    r.p("Nhằm khắc phục diện mạo cổ điển mặc định (Metal Look and Feel) của Java Swing truyền thống mà vẫn giữ nguyên kiến trúc thuần Swing gọn nhẹ, dự án tích hợp thư viện FlatLaf phiên bản 3.5.4 cùng các thư viện tiêu chuẩn quản lý qua công cụ build Gradle 8.13 như tổng hợp tại Bảng 2.1.")

    r.table(
        "Bảng 2.1: Danh mục công nghệ, thư viện và công cụ sử dụng trong đồ án",
        headers=["STT", "Công nghệ / Thư viện", "Phiên bản", "Vai trò trong hệ thống"],
        rows=[
            ("1", "Java SE Development Kit (JDK)", "17 (LTS)", "Nền tảng ngôn ngữ, biên dịch và thực thi ứng dụng Desktop."),
            ("2", "Java Swing & Java2D", "JDK 17", "Xây dựng toàn bộ giao diện cửa sổ, bảng dữ liệu, biểu đồ cột và mã QR."),
            ("3", "FlatLaf (FlatLightLaf)", "3.5.4", "Look & Feel hiện đại: bo góc mượt, thanh cuộn mảnh, font Segoe UI sắc nét."),
            ("4", "MySQL Connector/J", "8.4.0", "Trình điều khiển JDBC Type 4 kết nối trực tiếp MySQL / MariaDB."),
            ("5", "Google Gson", "2.11.0", "Tuần tự hóa và giải mã JSON cho thông số kỹ thuật (specs_json) và thư viện ảnh."),
            ("6", "TwelveMonkeys ImageIO WebP", "3.12.0", "Mở rộng javax.imageio để giải mã trực tiếp định dạng ảnh nén WebP cục bộ."),
            ("7", "XAMPP MariaDB / MySQL", "10.4.32", "Hệ quản trị CSDL quan hệ lưu trữ 13 bảng, 4 Trigger và 3 Stored Procedure."),
            ("8", "Gradle & JUnit Jupiter", "8.13 / 5.11.4", "Quản lý thư viện phụ thuộc, biên dịch, đóng gói installDist và kiểm thử tự động."),
        ],
        col_widths_cm=[1.2, 4.4, 2.4, 7.5],
        font_size=11.5,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT]
    )

    r.h1("2.3 Hệ quản trị CSDL MySQL / MariaDB và chuẩn kết nối JDBC")
    r.p("Cơ sở dữ liệu của hệ thống sử dụng bộ máy lưu trữ InnoDB với bộ mã utf8mb4 và đối chiếu utf8mb4_unicode_ci, đảm bảo hỗ trợ đầy đủ ký tự tiếng Việt có dấu, ký hiệu tiền tệ (₫) và ràng buộc toàn vẹn tham chiếu khóa ngoại (Foreign Key Constraints) với các chế độ ON DELETE CASCADE, ON DELETE SET NULL và ON DELETE RESTRICT phù hợp từng quan hệ nghiệp vụ.")
    r.p("Ở phía ứng dụng Java, mọi thao tác truy vấn được thực thi qua chuẩn JDBC (Java Database Connectivity) với bốn cơ chế kỹ thuật trọng tâm:")
    r.bullet("PreparedStatement tham số hóa: ", "Toàn bộ câu lệnh SELECT, INSERT, UPDATE, DELETE đều truyền tham số qua dấu giữ chỗ (?), loại bỏ hoàn toàn nguy cơ tấn công SQL Injection và cho phép CSDL tái sử dụng kế hoạch thực thi.")
    r.bullet("CallableStatement: ", "Gọi trực tiếp các Stored Procedure lưu tại máy chủ MySQL như sp_get_admin_dashboard_stats và sp_confirm_order_deposit, giúp tập trung logic nghiệp vụ quan trọng ngay tại tầng dữ liệu.")
    r.bullet("Giao dịch ACID và khóa dòng bi quan (Pessimistic Locking): ", "Trong các quy trình nhạy cảm như đặt hàng và bán tại quầy POS, kết nối được chuyển sang chế độ conn.setAutoCommit(false), kết hợp truy vấn SELECT ... FOR UPDATE nhằm khóa bản ghi sản phẩm hoặc máy cũ đang xử lý. Nếu bất kỳ sản phẩm nào không đủ tồn kho hoặc xảy ra lỗi ngoại lệ, hệ thống gọi conn.rollback() để khôi phục nguyên trạng toàn bộ giao dịch.")
    r.bullet("Trigger bảo vệ tính nhất quán dữ liệu: ", "Các Trigger tự động kích hoạt ngay trên máy chủ MySQL khi có thay đổi trên bảng used_units hoặc orders, đảm bảo quy tắc nghiệp vụ (đồng bộ số lượng máy cũ và chặn giao hàng chưa đặt cọc) luôn được thực thi kể cả khi dữ liệu bị tác động từ nhiều điểm truy cập khác nhau.")

    r.h1("2.4 Bảo mật mật khẩu bằng thuật toán PBKDF2WithHmacSHA256")
    r.p("Thay vì lưu mật khẩu dạng văn bản thuần (plaintext) hoặc dùng các hàm băm nhanh không có muối (như MD5, SHA-1) dễ bị dò bằng bảng cầu vồng (rainbow table), hệ thống áp dụng thuật toán dẫn xuất khóa PBKDF2WithHmacSHA256 thuộc gói javax.crypto chuẩn của Java 17.")
    r.p("Mỗi khi người dùng đăng ký tài khoản, đổi mật khẩu hoặc đặt lại mật khẩu qua OTP, hệ thống sinh một chuỗi muối ngẫu nhiên 16 byte bằng SecureRandom, thực hiện 65.536 vòng lặp băm tạo khóa dài 256 bit và lưu trữ dưới định dạng chuẩn pbkdf2$65536$<salt_hex>$<hash_hex>. Khi đăng nhập hoặc đối chiếu mã OTP 6 chữ số trong bảng password_resets (hiệu lực 5 phút, tối đa 5 lần nhập sai), hệ thống sử dụng hàm MessageDigest.isEqual() hoạt động theo thời gian hằng số (constant-time comparison), ngăn chặn tấn công phân tích thời gian (timing attack) đồng thời duy trì khả năng xác thực nhanh và độc lập hoàn toàn trên môi trường offline.")

    # ========================================================================
    # CHƯƠNG 3: PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG
    # ========================================================================
    r.chapter("CHƯƠNG 3: PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG")

    r.h1("3.1 Đặc tả yêu cầu chức năng và phi chức năng")
    r.h2("3.1.1 Yêu cầu chức năng theo ma trận phân quyền 4 chế độ truy cập")
    r.p("Hệ thống phân tách chặt chẽ quyền thao tác giao diện và kiểm tra lại quyền ở tầng truy cập dữ liệu (requireAuthenticated(), requireStaffOrAdmin(), requireAdmin() trong DatabaseClient). Chi tiết phân quyền chức năng được tổng hợp tại Bảng 3.1.")

    r.table(
        "Bảng 3.1: Ma trận phân quyền chức năng theo 4 chế độ truy cập",
        headers=["Nhóm chức năng / Màn hình", "Khách vãng lai", "Khách hàng", "Nhân viên", "Quản trị viên"],
        rows=[
            ("Trang chủ (Hero Banner, Flash Sale, Kệ SP)", "Xem", "Xem", "—", "—"),
            ("Cửa hàng, tìm kiếm & lọc nâng cao", "Xem / Lọc", "Xem / Lọc", "—", "—"),
            ("Chi tiết SP, phóng to ảnh, so sánh (tối đa 3 SP)", "Sử dụng", "Sử dụng", "—", "—"),
            ("Danh sách Yêu thích (Wishlist)", "Cục bộ (RAM)", "Lưu MySQL", "—", "—"),
            ("Giỏ hàng, Đặt hàng & Thanh toán cọc QR", "Sử dụng", "Lưu DB & Đặt", "—", "—"),
            ("Đơn hàng của tôi (Trả cọc QR / Hủy đơn chờ) & Hồ sơ", "—", "Xem / Hủy / Đổi MK", "Hồ sơ & Đổi MK", "Hồ sơ & Đổi MK"),
            ("Quên mật khẩu & Đặt lại mật khẩu (OTP 6 số)", "Sử dụng", "Sử dụng", "Sử dụng", "Sử dụng"),
            ("Xem hệ thống Chi nhánh cửa hàng", "Xem", "Xem", "Xem", "Toàn quyền CRUD"),
            ("Bán hàng tại quầy (POS) & In hóa đơn", "—", "—", "Tạo & In HĐ", "Tạo & In HĐ"),
            ("Quản lý Đơn hàng, Xác nhận cọc & Xuất CSV", "—", "—", "Xử lý & Xuất", "Xử lý & Xuất"),
            ("Kho Sản phẩm & Kho Máy cũ", "—", "—", "Chỉ tra cứu", "Toàn quyền CRUD"),
            ("Quản lý Danh mục (cha-con) & Thương hiệu", "—", "—", "—", "Toàn quyền CRUD"),
            ("Quản lý Khách hàng, Nhân sự, Tạo TK & Cấp lại MK", "—", "—", "Chỉ tra cứu", "Tạo / Sửa / Reset MK"),
            ("Dashboard Tổng quan & Biểu đồ doanh thu", "—", "—", "—", "Xem thống kê"),
        ],
        col_widths_cm=[6.3, 2.3, 2.3, 2.2, 2.4],
        font_size=10.8,
        align_cols=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER,
                    WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER]
    )

    r.h2("3.1.2 Yêu cầu phi chức năng")
    r.bullet("Hoạt động độc lập 100% offline: ", "Không phụ thuộc máy chủ Internet, không gọi dịch vụ đám mây bên ngoài; có thể chạy trực tiếp trên bất kỳ máy tính Windows cài JDK 17 và MySQL/XAMPP.")
    r.bullet("Độ mượt giao diện và tối ưu bộ nhớ: ", "Giới hạn JVM heap ở mức gọn nhẹ (-Xmx384m), toàn bộ truy vấn SQL chạy qua SwingWorker tránh khóa giao diện, ảnh độ phân giải lớn được tự động thu nhỏ (tối đa cạnh 480px) và quản lý bằng bộ nhớ đệm LRU hai tầng gồm 64 ảnh gốc và 128 biểu tượng thu nhỏ.")
    r.bullet("Tính toàn vẹn dữ liệu giao dịch: ", "Không cho phép bán âm kho hàng mới, không cho phép hai đơn hàng cùng mua một chiếc máy cũ duy nhất, và không cho phép chuyển trạng thái giao hàng khi đơn yêu cầu cọc chưa được xác nhận thanh toán.")

    r.h1("3.2 Thiết kế kiến trúc tổng thể phần mềm")
    r.p("Ứng dụng được tổ chức theo kiến trúc phân tầng rõ ràng gồm ba tầng trong tiến trình JVM (Tầng Trình diễn Swing, Tầng Điều phối & Trạng thái, Tầng Truy cập Dữ liệu JDBC) kết nối xuống hai kho lưu trữ cục bộ trên máy Windows là máy chủ MySQL/MariaDB và kho tệp hình ảnh cục bộ như minh họa tại Hình 3.1.")

    r.figure(
        SO_DO_DIR / "01_kien_truc_he_thong.png",
        "Hình 3.1: Sơ đồ kiến trúc phân tầng và triển khai hệ thống Desktop Máy Ảnh Việt Nam",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.p("Toàn bộ mã nguồn Java được đặt trong package com.mayanhvietnam.desktop gồm đúng 48 lớp nguồn (10.234 dòng lệnh thực thi), phân chia mạch lạc thành bốn nhóm trách nhiệm như thống kê ở Bảng 3.2.")

    r.table(
        "Bảng 3.2: Tổ chức 48 lớp mã nguồn Java theo 4 nhóm chức năng",
        headers=["Nhóm thành phần", "Số lớp", "Danh sách các lớp tiêu biểu", "Chức năng chính"],
        rows=[
            ("Khung ứng dụng &\nTiện ích Swing/Java2D", "13",
             "DesktopApplication, MainFrame, ForgotPasswordDialog, AppContext, StoreState, Ui, NavIcons, FeaturePanel, CrudPanel, FormDialog, Labels, BarChart, ImageStore",
             "Khởi tạo FlatLaf, phân luồng 4 vai trò, khôi phục mật khẩu OTP qua Gmail, SwingWorker, vẽ biểu đồ, icon vector và cache ảnh."),
            ("Phân hệ Mua sắm\n(Guest / Customer)", "10",
             "HomePanel, ShopPanel, ProductCardFactory, ProductDetailDialog, CompareDialog, CartPanel, OrderSuccessDialog, MyOrdersPanel, StoreBranchesPanel, ProfilePanel",
             "Trang chủ Flash Sale, lưới sản phẩm lọc sâu, chi tiết giá kép/biến thể/máy cũ, so sánh 3 SP, giỏ hàng và QR cọc."),
            ("Phân hệ Vận hành &\nQuản trị (Staff / Admin)", "10",
             "DashboardPanel, PosPanel, OrderPanel, ProductPanel, ProductDialog, UsedUnitsPanel, CategoryPanel, BrandPanel, CustomerPanel, BranchPanel",
             "Dashboard doanh thu, bán tại quầy POS, xử lý đơn hàng, CRUD sản phẩm/máy cũ/danh mục/thương hiệu/chi nhánh/nhân sự."),
            ("Truy cập dữ liệu JDBC,\nDịch vụ Mail & Thực thể", "15",
             "DatabaseConfig, DatabaseClient, OtpMailService, UserSession, Product, ProductType, ProductVariant, UsedUnit, CartItem, Category, Brand, Order, OrderItem, Customer, Branch",
             "Đọc cấu hình local.properties, thực thi SQL/Transaction/SP/PBKDF2, gửi email OTP qua Gmail SMTP (STARTTLS) và ánh xạ thực thể MySQL."),
        ],
        col_widths_cm=[3.4, 1.5, 5.4, 5.2],
        font_size=10.8,
        align_cols=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT]
    )

    r.h1("3.3 Biểu đồ Use Case và đặc tả ca sử dụng")
    r.p("Sơ đồ Use Case tổng quát (Hình 3.2) mô tả toàn cảnh tương tác giữa bốn tác nhân (Actor) với hai phân hệ của phần mềm, trong đó thể hiện rõ quan hệ kế thừa giữa Khách hàng kế thừa Khách vãng lai và Quản trị viên kế thừa Nhân viên. Sơ đồ Use Case chi tiết (Hình 3.3) phân rã sâu các quan hệ bắt buộc («include») và mở rộng («extend») trong hai luồng nghiệp vụ trọng yếu là mua sắm — đặt cọc và bán hàng POS — quản lý đơn hàng/kho máy cũ.")

    r.figure(
        SO_DO_DIR / "02_usecase_tong_quat.png",
        "Hình 3.2: Sơ đồ Use Case tổng quát hệ thống Phần mềm Desktop Máy Ảnh Việt Nam",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.figure(
        SO_DO_DIR / "03_usecase_mua_hang_va_ban_hang.png",
        "Hình 3.3: Sơ đồ Use Case chi tiết phân rã nghiệp vụ Mua sắm, Đặt cọc và Xử lý đơn hàng",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.table(
        "Bảng 3.3: Đặc tả tóm tắt các Use Case cốt lõi của hệ thống",
        headers=["Mã UC", "Tên Use Case", "Tác nhân", "Mô tả luồng xử lý chính và ràng buộc nghiệp vụ"],
        rows=[
            ("UC-01", "Đăng nhập, Quên/Đổi MK & Phân quyền", "KH, NV, Admin",
             "Xác thực email/mật khẩu bằng PBKDF2-SHA256; hỗ trợ Quên/Đặt lại mật khẩu qua OTP 6 số (hạn 5 phút, tối đa 5 lần sai), Đổi mật khẩu trong hồ sơ và Admin cấp lại mật khẩu."),
            ("UC-02", "Tìm kiếm, Lọc & So sánh SP", "Khách vãng lai, KH",
             "Lọc theo loại SP (7 loại), danh mục, thương hiệu, sub_type, khoảng giá, mới/cũ, Flash Sale; cho phép so sánh tối đa 3 sản phẩm song song."),
            ("UC-03", "Đặt hàng, Cọc QR & Tự hủy đơn chờ", "Khách vãng lai, KH",
             "Khóa dòng tồn kho (FOR UPDATE), trừ kho / giữ máy cũ, tính cọc theo bậc, vẽ QR Java2D, gọi sp_confirm_order_deposit; cho phép trả cọc QR lại hoặc tự hủy đơn chờ chưa cọc trong Đơn hàng của tôi."),
            ("UC-04", "Bán hàng tại quầy (POS)", "Nhân viên, Admin",
             "Thêm hàng mới/máy cũ vào phiếu POS, chọn khách có sẵn hoặc khách lẻ, lập đơn POS-... trong Transaction, ghi payment_transactions và in hóa đơn."),
            ("UC-05", "Xử lý đơn hàng & Hoàn kho", "Nhân viên, Admin",
             "Xác nhận cọc thủ công, chuyển trạng thái giao hàng (có Trigger chặn nếu chưa nhận cọc), hủy đơn tự động hoàn tồn kho hàng mới & mở lại máy cũ."),
            ("UC-06", "Quản lý Sản phẩm & Máy cũ", "Quản trị viên",
             "CRUD sản phẩm 3 tab kèm tải ảnh từ máy tính vào assets/images/uploads/, quản lý biến thể và máy cũ; 3 Trigger tự đồng bộ used_count và min_used_price."),
            ("UC-07", "Thống kê Dashboard", "Quản trị viên",
             "Gọi sp_get_admin_dashboard_stats hiển thị 6 thẻ KPI, vẽ biểu đồ cột doanh thu 6/12 tháng bằng Java2D (BarChart) và thống kê Top 5 sản phẩm bán chạy."),
        ],
        col_widths_cm=[1.5, 3.3, 2.5, 8.2],
        font_size=10.8,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT]
    )

    r.h1("3.4 Biểu đồ hoạt động (Activity Diagram)")
    r.p("Nhằm làm rõ luồng điều phối giữa người dùng, giao diện Java Swing và máy chủ cơ sở dữ liệu MySQL, hai quy trình có ràng buộc dữ liệu nghiêm ngặt nhất được mô hình hóa bằng sơ đồ hoạt động phân luồng (Swimlane Activity Diagram).")
    r.p("Hình 3.4 mô tả quy trình Đặt hàng và Thanh toán tiền cọc qua mã QR: toàn bộ bước khóa dòng kiểm tra tồn kho, trừ kho, ghi đơn và xóa giỏ hàng được bọc trong một giao dịch duy nhất; nếu xảy ra xung đột tồn kho, Transaction lập tức ROLLBACK và giữ nguyên giỏ hàng để người mua điều chỉnh.")

    r.figure(
        SO_DO_DIR / "04_activity_dat_hang_qr.png",
        "Hình 3.4: Sơ đồ hoạt động phân luồng quy trình Đặt hàng và Thanh toán tiền cọc mã QR",
        max_w_cm=15.5, max_h_cm=20.8
    )

    r.p("Hình 3.5 mô tả quy trình Xử lý đơn hàng của Nhân viên và Quản trị viên trên màn hình OrderPanel, nổi bật ở hai cơ chế bảo vệ dữ liệu tự động: (1) Trigger trg_orders_enforce_deposit_before_shipping ngăn chặn thao tác chuyển đơn sang Đang giao hoặc Hoàn tất khi đơn chưa nhận cọc; và (2) thao tác hủy đơn hàng tự động kích hoạt hàm restoreInventoryForOrder() cộng trả tồn kho hàng mới, biến thể và khôi phục trạng thái sẵn bán cho máy cũ.")

    r.figure(
        SO_DO_DIR / "05_activity_ban_hang_pos_va_huy_don.png",
        "Hình 3.5: Sơ đồ hoạt động quy trình Xác nhận cọc, Kiểm tra Trigger giao hàng và Hủy đơn hoàn kho",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.h1("3.5 Biểu đồ tuần tự (Sequence Diagram)")
    r.p("Các sơ đồ tuần tự dưới đây đặc tả chi tiết trình tự thông điệp trao đổi theo thời gian giữa tác nhân, các đối tượng biên giao diện Swing, tầng truy cập DatabaseClient và các đối tượng trong MySQL.")

    r.figure(
        SO_DO_DIR / "06_sequence_dang_nhap_phan_quyen.png",
        "Hình 3.6: Sơ đồ tuần tự quy trình Đăng nhập, xác thực PBKDF2-SHA256 và phân luồng 4 chế độ",
        max_w_cm=15.5, max_h_cm=20.8
    )

    r.figure(
        SO_DO_DIR / "07_sequence_dat_hang_thanh_toan_coc.png",
        "Hình 3.7: Sơ đồ tuần tự Đặt hàng trong Transaction MySQL và xác nhận tiền cọc qua Stored Procedure",
        max_w_cm=15.5, max_h_cm=20.8
    )

    r.figure(
        SO_DO_DIR / "08_sequence_pos_va_trigger_may_cu.png",
        "Hình 3.8: Sơ đồ tuần tự Bán hàng tại quầy (POS) và cơ chế Trigger đồng bộ tự động kho máy cũ",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.h1("3.6 Biểu đồ lớp (Class Diagram)")
    r.p("Sơ đồ lớp chi tiết (Hình 3.9, trình bày trên trang khổ ngang ở trang kế tiếp để đảm bảo độ rõ nét khi in ấn) thể hiện quan hệ hướng đối tượng trong package com.mayanhvietnam.desktop: MainFrame cài đặt giao diện AppContext làm đầu mối cung cấp dịch vụ bất đồng bộ cho lớp trừu tượng FeaturePanel và CrudPanel<T>; toàn bộ logic tương tác CSDL được đóng gói tập trung trong DatabaseClient và cấu hình DatabaseConfig, ánh xạ sạch sẽ sang nhóm 10 lớp thực thể nghiệp vụ.")

    r.figure(
        SO_DO_DIR / "09_class_diagram.png",
        "Hình 3.9: Sơ đồ lớp chi tiết hệ thống Desktop Máy Ảnh Việt Nam (com.mayanhvietnam.desktop)",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.h1("3.7 Thiết kế cơ sở dữ liệu quan hệ MySQL")
    r.h2("3.7.1 Mô hình thực thể kết hợp (ERD) và lược đồ quan hệ 13 bảng")
    r.p("Cơ sở dữ liệu mayanh_vietnam (định nghĩa tại database/01_schema.sql và nạp dữ liệu thực tế tại database/02_seed_data.sql) được thiết kế đạt chuẩn dạng chuẩn 3 (3NF) nhằm tránh dư thừa dữ liệu, đồng thời lưu ảnh chụp (snapshot) tên sản phẩm và đơn giá tại bảng order_items để bảo toàn lịch sử hóa đơn khi giá bán thay đổi về sau. Vai trò và số lượng bản ghi thực tế của 13 bảng được tổng hợp tại Bảng 3.4, còn sơ đồ thực thể kết hợp (ERD) đầy đủ với ký hiệu Crow's Foot được trình bày trên trang khổ ngang tại Hình 3.10.")

    r.table(
        "Bảng 3.4: Tổng hợp 13 bảng trong cơ sở dữ liệu mayanh_vietnam và số lượng bản ghi thực tế",
        headers=["STT", "Tên bảng", "Khóa chính", "Số bản ghi", "Mô tả vai trò lưu trữ"],
        rows=[
            ("1", "users", "id (CHAR 36)", "5", "Lưu tài khoản Khách hàng (2), Nhân viên (1) và Quản trị viên (2)."),
            ("2", "categories", "id (BIGINT AI)", "24", "Danh mục sản phẩm phân cấp cha – con qua khóa ngoại tự tham chiếu parent_id."),
            ("3", "brands", "id (BIGINT AI)", "41", "Danh sách 41 thương hiệu thiết bị nhiếp ảnh (Canon, Sony, Nikon, Fujifilm, DJI...)."),
            ("4", "branches", "id (BIGINT AI)", "5", "Hệ thống 5 chi nhánh: TP. Hồ Chí Minh, Cần Thơ, An Giang, Đồng Tháp, Đà Lạt."),
            ("5", "products", "id (BIGINT AI)", "101 (77 bán)", "Thông tin sản phẩm, giá kép, tồn kho, Flash Sale, specs_json, used_count, min_used_price."),
            ("6", "product_variants", "id (BIGINT AI)", "8", "Các biến thể màu sắc hoặc bộ kit ống kính kèm giá riêng và tồn kho riêng."),
            ("7", "used_units", "id (BIGINT AI)", "83 (73 sẵn)", "Từng chiếc máy cũ / ống kính cũ theo serial, số shot, phân hạng ngoại hình và chi nhánh."),
            ("8", "wishlists", "(user_id, product_id)", "0*", "Danh sách sản phẩm yêu thích của người dùng đã đăng nhập (khóa phức hợp)."),
            ("9", "cart_items", "id (BIGINT AI)", "0*", "Giỏ hàng đồng bộ của khách đăng nhập (hỗ trợ cả hàng mới, biến thể và máy cũ)."),
            ("10", "orders", "id (BIGINT AI)", "11", "Đơn đặt hàng trực tuyến (MAVN-...) và đơn bán tại quầy (POS-...), lưu tổng tiền & cọc."),
            ("11", "order_items", "id (BIGINT AI)", "13", "Chi tiết dòng hàng thuộc đơn, lưu snapshot tên sản phẩm, tình trạng và đơn giá tại lúc mua."),
            ("12", "payment_transactions", "id (BIGINT AI)", "4", "Lịch sử giao dịch thanh toán tiền cọc QR, xác nhận thủ công và thu tiền tại quầy POS."),
            ("13", "password_resets", "id (BIGINT AI)", "0*", "Lưu mã OTP 6 chữ số (băm PBKDF2), số lần thử (tối đa 5) và hạn dùng 5 phút để đặt lại mật khẩu."),
        ],
        col_widths_cm=[1.1, 3.6, 3.0, 2.0, 5.8],
        font_size=10.2,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER,
                    WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT]
    )
    r.p("Ghi chú (*): Các bảng wishlists, cart_items và password_resets khởi tạo rỗng trong tập dữ liệu mẫu ban đầu và tự phát sinh bản ghi khi người dùng thao tác yêu thích, thêm giỏ hàng hoặc yêu cầu khôi phục mật khẩu OTP trên phần mềm.", italic=True)

    r.figure(
        SO_DO_DIR / "10_erd_csdl_mysql.png",
        "Hình 3.10: Sơ đồ thực thể kết hợp (ERD) và lược đồ quan hệ 13 bảng CSDL MySQL mayanh_vietnam",
        max_w_cm=25.4, max_h_cm=14.0, landscape=True
    )

    r.h2("3.7.2 Đặc tả chi tiết cấu trúc các bảng dữ liệu trọng tâm")
    r.p("Để phục vụ quá trình cài đặt và bảo trì hệ thống, cấu trúc chi tiết các cột, kiểu dữ liệu và ràng buộc của bốn bảng trọng tâm nhất (users, products, used_units, orders) được trình bày lần lượt từ Bảng 3.5 đến Bảng 3.8.")

    r.table(
        "Bảng 3.5: Đặc tả cấu trúc bảng users (Tài khoản người dùng và nhân sự)",
        headers=["Tên cột", "Kiểu dữ liệu", "Ràng buộc", "Mô tả"],
        rows=[
            ("id", "CHAR(36)", "PRIMARY KEY, NOT NULL", "Mã định danh duy nhất dạng UUID v4."),
            ("email", "VARCHAR(191)", "UNIQUE, NOT NULL", "Địa chỉ email dùng làm tên đăng nhập duy nhất."),
            ("password_hash", "VARCHAR(255)", "NOT NULL", "Chuỗi băm mật khẩu PBKDF2-SHA256 (65.536 vòng + salt 16B)."),
            ("full_name", "VARCHAR(150)", "NOT NULL, DEFAULT ''", "Họ và tên đầy đủ hiển thị trên thanh tiêu đề và hóa đơn."),
            ("phone", "VARCHAR(30)", "NOT NULL, DEFAULT ''", "Số điện thoại liên hệ giao hàng hoặc tư vấn."),
            ("salutation", "VARCHAR(20)", "NOT NULL, DEFAULT 'Anh'", "Danh xưng giao tiếp (Anh / Chị)."),
            ("default_address", "TEXT", "NULL", "Địa chỉ giao hàng mặc định tự điền vào biểu mẫu đặt hàng."),
            ("role", "ENUM('customer', 'staff', 'admin')", "NOT NULL, INDEX", "Vai trò phân quyền quyết định không gian làm việc sau đăng nhập."),
            ("created_at / updated_at", "DATETIME", "DEFAULT CURRENT_TIMESTAMP", "Thời điểm tạo và cập nhật tài khoản gần nhất."),
        ],
        col_widths_cm=[3.2, 3.6, 4.4, 4.3],
        font_size=10.0
    )

    r.table(
        "Bảng 3.6: Đặc tả cấu trúc bảng products (Danh mục sản phẩm chính)",
        headers=["Tên cột", "Kiểu dữ liệu", "Ràng buộc", "Mô tả"],
        rows=[
            ("id", "BIGINT", "PK, AUTO_INCREMENT", "Mã định danh tự tăng của sản phẩm."),
            ("sku / slug", "VARCHAR(100) /\nVARCHAR(191)", "UNIQUE, NOT NULL", "Mã lưu kho SKU duy nhất (VD: MAVN-...) và đường dẫn định danh."),
            ("name", "VARCHAR(255)", "NOT NULL", "Tên đầy đủ của máy ảnh, ống kính, flycam hoặc phụ kiện."),
            ("category_id / brand_id", "BIGINT", "FK (ON DELETE RESTRICT)", "Liên kết danh mục (categories) và thương hiệu (brands)."),
            ("product_type / sub_type", "VARCHAR(40) /\nVARCHAR(60)", "NOT NULL, INDEX", "Phân loại 7 nhóm lớn (camera, lens, flycam...) và dòng chi tiết."),
            ("official_price / import_price", "BIGINT", "NOT NULL, DEFAULT 0", "Giá bán Chính hãng và giá Nhập khẩu (VNĐ) cho chế độ giá kép."),
            ("original_price / cash_discount", "BIGINT", "NOT NULL, DEFAULT 0", "Giá niêm yết gốc (gạch ngang) và mức giảm trừ tiền mặt."),
            ("stock_quantity / warranty_months", "INT", "NOT NULL", "Số lượng tồn kho hàng mới và thời gian bảo hành theo tháng."),
            ("is_featured / is_flash_sale", "TINYINT(1)", "NOT NULL, DEFAULT 0", "Cờ hiển thị trên Hero Banner và khu vực Flash Sale đếm ngược."),
            ("specs_json / gallery_urls", "MEDIUMTEXT", "NULL", "Chuỗi JSON lưu bảng thông số kỹ thuật và danh sách ảnh nhiều góc chụp."),
            ("used_count / min_used_price", "INT / BIGINT", "NOT NULL, DEFAULT 0", "Số máy cũ sẵn bán và giá thấp nhất — tự đồng bộ bởi 3 Trigger."),
            ("thumbnail_url / is_active", "VARCHAR(500) /\nTINYINT(1)", "NOT NULL", "Đường dẫn ảnh đại diện cục bộ (assets/images/...) và trạng thái mở bán."),
        ],
        col_widths_cm=[3.8, 3.3, 3.8, 4.6],
        font_size=10.0
    )

    r.table(
        "Bảng 3.7: Đặc tả cấu trúc bảng used_units (Kho máy ảnh & ống kính đã qua sử dụng)",
        headers=["Tên cột", "Kiểu dữ liệu", "Ràng buộc", "Mô tả"],
        rows=[
            ("id", "BIGINT", "PK, AUTO_INCREMENT", "Mã định danh duy nhất của từng chiếc máy cũ."),
            ("product_id", "BIGINT", "FK → products(id) RESTRICT", "Dòng sản phẩm gốc mà chiếc máy cũ này thuộc về."),
            ("branch_id", "BIGINT", "FK → branches(id) RESTRICT", "Chi nhánh cửa hàng đang lưu giữ vật lý chiếc máy cũ."),
            ("condition_grade", "VARCHAR(80)", "NOT NULL", "Phân hạng ngoại hình (Like new, Đẹp, Khá, Trung bình...)."),
            ("serial_number", "VARCHAR(100)", "NOT NULL", "Số serial vật lý trên thân máy giúp đối soát bảo hành."),
            ("shutter_count", "VARCHAR(60)", "NOT NULL", "Số lần màn trập đã chụp (VD: ~2.800 shots) hoặc tình trạng kính."),
            ("price", "BIGINT", "NOT NULL", "Giá bán thực tế của riêng chiếc máy cũ này (VNĐ)."),
            ("warranty_months / test_days", "INT", "DEFAULT 6 / 7", "Số tháng bảo hành máy cũ và số ngày bao test đổi trả."),
            ("included_accessories / notes", "TEXT", "NULL", "Phụ kiện đi kèm (pin, sạc, hộp...) và ghi chú ngoại hình chi tiết."),
            ("is_available", "TINYINT(1)", "NOT NULL, INDEX", "1 = Còn sẵn để bán; 0 = Đã bán hoặc đang giữ cho đơn hàng."),
        ],
        col_widths_cm=[3.9, 3.1, 3.8, 4.7],
        font_size=10.5
    )

    r.table(
        "Bảng 3.8: Đặc tả cấu trúc bảng orders (Đơn đặt hàng trực tuyến & POS)",
        headers=["Tên cột", "Kiểu dữ liệu", "Ràng buộc", "Mô tả"],
        rows=[
            ("id", "BIGINT", "PK, AUTO_INCREMENT", "Khóa chính nội bộ của đơn hàng."),
            ("order_code", "VARCHAR(60)", "UNIQUE, NOT NULL", "Mã đơn hiển thị (MAVN-yyyyMMdd-XXXXX hoặc POS-yyyyMMdd-XXXXX)."),
            ("user_id", "CHAR(36)", "FK → users(id) SET NULL", "Mã tài khoản khách đặt (NULL nếu là khách vãng lai / khách lẻ POS)."),
            ("customer_name / phone / email", "VARCHAR", "NOT NULL", "Thông tin người nhận hàng lưu cố định theo đơn."),
            ("shipping_address / note", "TEXT", "NOT NULL / NULL", "Địa chỉ giao hàng và ghi chú yêu cầu riêng của khách."),
            ("payment_method", "VARCHAR(40)", "NOT NULL", "Phương thức: COD, BANK_TRANSFER (QR), INSTALLMENT, MOMO_PAYLATER."),
            ("subtotal / discount_total", "BIGINT", "NOT NULL", "Tạm tính trước giảm giá và tổng mức chiết khấu tiền mặt."),
            ("total / deposit / remaining", "BIGINT", "NOT NULL", "Tổng tiền phải thanh toán, tiền cọc quy định và phần còn lại."),
            ("payment_status", "VARCHAR(40)", "NOT NULL", "Trạng thái thanh toán: unpaid, pending_qr, deposit_paid, paid."),
            ("status", "ENUM(5 giá trị)", "NOT NULL, INDEX", "pending, confirmed, shipping, completed, cancelled (bảo vệ bởi Trigger)."),
            ("payment_access_token", "VARCHAR(120)", "NOT NULL", "Mã xác thực ngẫu nhiên bảo vệ quyền xác nhận cọc QR cho đơn khách lẻ."),
            ("created_at / paid_at", "DATETIME", "NOT NULL / NULL", "Thời điểm tạo đơn và thời điểm xác nhận nhận cọc/thanh toán đủ."),
        ],
        col_widths_cm=[4.1, 2.9, 3.6, 4.9],
        font_size=10.3
    )

    r.h2("3.7.3 Thiết kế 4 Trigger, 3 Stored Procedure và quy tắc tính tiền cọc")
    r.p("Một điểm mạnh kỹ thuật của đồ án là chuyển hóa trực tiếp các quy tắc nghiệp vụ trọng yếu thành 4 Trigger và 3 Stored Procedure nằm trong tệp database/01_schema.sql (tổng hợp tại Bảng 3.9). Nhờ vậy, tính đúng đắn của dữ liệu được đảm bảo tuyệt đối ở cấp hệ quản trị cơ sở dữ liệu.")

    r.table(
        "Bảng 3.9: Tổng hợp 4 Trigger và 3 Stored Procedure trong CSDL mayanh_vietnam",
        headers=["Loại", "Tên đối tượng SQL", "Sự kiện / Tham số", "Chức năng nghiệp vụ"],
        rows=[
            ("Stored\nProcedure", "sp_sync_product_used_stats", "IN p_product_id BIGINT",
             "Tính lại số máy cũ có is_available=1 (used_count) và giá máy cũ thấp nhất (min_used_price) cập nhật vào bảng products."),
            ("Stored\nProcedure", "sp_get_admin_dashboard_stats", "Không tham số",
             "Trả về 5 chỉ số tổng quan trong 1 truy vấn duy nhất: sản phẩm đang bán, máy cũ sẵn hàng, đơn chờ xác nhận, tổng đơn và doanh thu đã xác nhận cọc."),
            ("Stored\nProcedure", "sp_confirm_order_deposit", "p_order_code, p_method, p_confirmed_by, p_note",
             "Kiểm tra đơn hợp lệ (không bị hủy, chưa xác nhận trước đó), chuyển payment_status sang deposit_paid/paid, chuyển status sang confirmed, cập nhật paid_at và ghi 1 bản ghi vào payment_transactions."),
            ("Trigger", "trg_used_units_after_insert", "AFTER INSERT ON used_units",
             "Tự động gọi sp_sync_product_used_stats (truyền NEW.product_id) ngay khi nhập thêm máy cũ mới."),
            ("Trigger", "trg_used_units_after_update", "AFTER UPDATE ON used_units",
             "Đồng bộ lại thống kê sản phẩm khi máy cũ đổi giá, đổi trạng thái bán (is_available) hoặc chuyển dòng sản phẩm."),
            ("Trigger", "trg_used_units_after_delete", "AFTER DELETE ON used_units",
             "Tự động tính lại used_count và min_used_price sau khi quản trị viên xóa bản ghi máy cũ."),
            ("Trigger", "trg_orders_enforce_deposit_\nbefore_shipping", "BEFORE UPDATE ON orders",
             "Nếu chuyển status sang shipping/completed trong khi deposit_amount > 0 và payment_status chưa thuộc (deposit_paid, paid), phát ngoại lệ SIGNAL SQLSTATE '45000' chặn cập nhật."),
        ],
        col_widths_cm=[1.8, 5.1, 3.2, 5.4],
        font_size=9.8,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT]
    )

    r.p("Đối với chính sách đặt cọc chống bom hàng, hệ thống áp dụng biểu tính tiền cọc lũy tiến theo bậc giá trị đơn hàng (cài đặt tại CartPanel.calculateDeposit và gọi đồng nhất khi đặt hàng trực tuyến lẫn POS) như quy định tại Bảng 3.10.")

    r.table(
        "Bảng 3.10: Quy tắc tính tiền cọc lũy tiến theo giá trị đơn hàng",
        headers=["Mốc tổng giá trị đơn hàng (VNĐ)", "Tỷ lệ tính cọc", "Mức cọc tối thiểu", "Mức cọc trần (tối đa)", "Ví dụ thực tế trên CSDL"],
        rows=[
            ("Dưới 100.000 ₫", "100% giá trị đơn", "Toàn bộ đơn", "Toàn bộ đơn", "50.000 ₫ → cọc 50.000 ₫"),
            ("Từ 100.000 ₫ đến dưới 5.000.000 ₫", "10% (làm tròn nghìn)", "100.000 ₫", "Bằng giá trị đơn", "3.600.000 ₫ → cọc 360.000 ₫"),
            ("Từ 5.000.000 ₫ đến dưới 30.000.000 ₫", "15% (làm tròn nghìn)", "500.000 ₫", "3.000.000 ₫", "13.200.000 ₫ → cọc 1.980.000 ₫\n24.400.000 ₫ → cọc 3.000.000 ₫"),
            ("Từ 30.000.000 ₫ trở lên", "20% (làm tròn nghìn)", "3.000.000 ₫", "5.000.000 ₫", "38.900.000 ₫ → cọc 5.000.000 ₫\n100.000.000 ₫ → cọc 5.000.000 ₫"),
        ],
        col_widths_cm=[4.2, 2.8, 2.4, 2.5, 3.6],
        font_size=10.5,
        align_cols=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.CENTER,
                    WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT]
    )

    # ========================================================================
    # CHƯƠNG 4: CÀI ĐẶT, TRIỂN KHAI VÀ KẾT QUẢ THỰC NGHIỆM
    # ========================================================================
    r.chapter("CHƯƠNG 4: CÀI ĐẶT, TRIỂN KHAI VÀ KẾT QUẢ THỰC NGHIỆM")

    r.h1("4.1 Môi trường phát triển và cấu trúc tổ chức dự án")
    r.p("Dự án được tổ chức hoàn toàn gọn sạch chỉ phục vụ phiên bản Desktop thuần Java Swing kết nối MySQL (các tệp thử nghiệm cũ không liên quan được tách biệt hoàn toàn vào thư mục lưu trữ riêng _archive_khong_lien_quan/ và không tham gia biên dịch). Cấu trúc thư mục gốc d:\\MayAnh gồm các thành phần chính:")
    r.bullet("desktop-app/: ", "Module Gradle chính chứa 48 tệp nguồn Java trong src/main/java/com/mayanhvietnam/desktop/, bộ kiểm thử tự động JUnit 5 trong src/test/java/ và 205 tệp ảnh sản phẩm thực tế trong assets/images/. Dự án có plugin eclipse để mở trực tiếp trên Eclipse IDE, IntelliJ IDEA hoặc VS Code.")
    r.bullet("database/: ", "Chứa hai kịch bản SQL chuẩn hóa 01_schema.sql (426 dòng) và 02_seed_data.sql (340 dòng), tương thích cả XAMPP MariaDB 10.4+, MySQL 5.7+ và MySQL 8.0+.")
    r.bullet("Các tệp cấu hình và khởi chạy nhanh: ", "local.properties lưu thông số kết nối DB_HOST=127.0.0.1, DB_PORT=3307, DB_NAME=mayanh_vietnam, DB_USER=root; bộ kịch bản start-mysql.bat, import-database.bat và start-app.bat cho phép bật CSDL và khởi động phần mềm chỉ với một thao tác nháy đúp chuột.")

    r.h1("4.2 Cài đặt các kỹ thuật trọng tâm trong Java Swing và JDBC")
    r.h2("4.2.1 Quản lý giao dịch ACID chống bán vượt tồn kho")
    r.p("Khi khách hàng nhấn \"Đặt hàng ngay\" trên CartPanel hoặc nhân viên tạo đơn trên PosPanel, lớp DatabaseClient thực hiện khóa dòng SELECT ... FOR UPDATE trên bảng products, product_variants và used_units bên trong Transaction (conn.setAutoCommit(false)). Cơ chế này đảm bảo ngay cả khi hai phiên làm việc cùng chọn một chiếc máy cũ duy nhất, chỉ phiên khóa trước được phép chuyển is_available = 0 và chốt đơn, còn phiên sau sẽ nhận thông báo ngoại lệ an toàn và tự động rollback.")
    r.code_block(
        "conn.setAutoCommit(false);\n"
        "try {\n"
        "    // 1. Khóa dòng & trừ tồn kho từng sản phẩm mới hoặc đánh dấu máy cũ is_available = 0\n"
        "    PreparedOrderLine line = reserveNewProduct(conn, req.productId, req.variantId, tier, qty);\n"
        "    // 2. Tạo bản ghi orders, chèn lô order_items (executeBatch) và xóa cart_items\n"
        "    insertOrderItems(conn, orderId, lines);\n"
        "    conn.commit();\n"
        "} catch (Exception ex) {\n"
        "    conn.rollback(); // Hoàn tác toàn bộ nếu thiếu tồn kho hoặc có lỗi SQL\n"
        "    throw ex;\n"
        "} finally { conn.setAutoCommit(true); }"
    )

    r.h2("4.2.2 Gọi Stored Procedure xác nhận cọc và xử lý Trigger MySQL")
    r.p("Khi khách xác nhận chuyển khoản cọc trên hộp thoại OrderSuccessDialog (có vẽ mã QR chuyển khoản nội bộ bằng Java2D trong lớp QrCodeBox) hoặc nhân viên xác nhận cọc thủ công trên OrderPanel, ứng dụng gọi trực tiếp Stored Procedure sp_confirm_order_deposit qua CallableStatement:")
    r.code_block(
        "try (CallableStatement cs = conn.prepareCall(\"{CALL sp_confirm_order_deposit(?, ?, ?, ?)}\")) {\n"
        "    cs.setString(1, orderCode);\n"
        "    cs.setString(2, \"QR_TRANSFER\");\n"
        "    cs.setString(3, currentUserId());\n"
        "    cs.setString(4, \"Khách xác nhận chuyển khoản cọc qua mã QR trên phần mềm Desktop\");\n"
        "    cs.execute();\n"
        "}"
    )

    r.h2("4.2.3 Nạp ảnh cục bộ đa luồng với LRU Cache và đồ họa Java2D")
    r.p("Lớp ImageStore sử dụng hồ luồng cố định (ExecutorService 4 luồng nền) kết hợp thư viện TwelveMonkeys ImageIO để giải mã mượt mà 205 tệp ảnh định dạng WebP/JPG/PNG cục bộ mà không gây giật khi cuộn lưới sản phẩm trên ShopPanel. Ảnh có cạnh lớn hơn 480px (MAX_DECODED_EDGE = 480) được tự động thu nhỏ trước khi đưa vào bộ nhớ đệm LinkedHashMap LRU hai tầng gồm RAW_CACHE (tối đa 64 ảnh gốc) và ICON_CACHE (tối đa 128 biểu tượng bảng), giúp mức tiêu thụ RAM của ứng dụng luôn ổn định dưới ngưỡng 384 MB. Ngoài ra, hệ thống tự cài đặt lớp NavIcons (vẽ toàn bộ biểu tượng menu vector sắc nét ở mọi độ phân giải), BarChart (vẽ biểu đồ cột doanh thu 6/12 tháng trên DashboardPanel) và QrCodeBox (vẽ mã QR xác định theo mã đơn hàng) hoàn toàn bằng Graphics2D mà không cần thư viện ngoài nặng nề.")

    r.h1("4.3 Kết quả giao diện các màn hình chức năng")
    r.p("Các hình chụp dưới đây được ghi nhận trực tiếp từ phần mềm Desktop Máy Ảnh Việt Nam khi vận hành thực tế trên Windows với JDK 17, FlatLaf 3.5.4 và cơ sở dữ liệu MySQL mayanh_vietnam (127.0.0.1:3307). Toàn bộ 08 màn hình giao diện rộng (1366×820 px) được trình bày trên các trang khổ ngang A4 riêng biệt để đảm bảo chữ, bảng dữ liệu và hình ảnh sản phẩm hiển thị lớn và sắc nét khi in ấn.")

    r.h2("4.3.1 Giao diện phân hệ Xác thực và Khách hàng (Guest & Customer)")
    r.p("Màn hình khởi động (Hình 4.1) thiết kế bố cục chia đôi hiện đại gồm khung giới thiệu thương hiệu tông tối Obsidian bên trái (họa tiết vòng khẩu độ ống kính vẽ bằng Java2D) và khu vực đăng nhập / đăng ký khách hàng kèm nút Quên mật khẩu (OTP) và nút truy cập nhanh chế độ Khách vãng lai bên phải. Sau khi đăng nhập hoặc chọn chế độ Khách vãng lai, Giao diện Trang chủ (Hình 4.2) hiển thị thanh điều hướng tối bên trái, thanh trạng thái vai trò và nút So sánh sản phẩm ở góc trên, cùng khu vực Hero Banner tự động chuyển slide sản phẩm nổi bật và các kệ Flash Sale có bộ đếm ngược thời gian thực.")
    r.p("Màn hình Cửa hàng (Hình 4.3) nạp toàn bộ 77 sản phẩm đang mở bán kèm ảnh thực tế cục bộ, cung cấp thanh tìm kiếm tức thì theo tên/SKU/hãng và 7 bộ lọc phối hợp (loại sản phẩm, danh mục, thương hiệu, dòng chi tiết sub_type, khoảng giá, tình trạng mới/cũ/Flash Sale và sản phẩm yêu thích). Khi bấm xem chi tiết bất kỳ sản phẩm nào, Hộp thoại Chi tiết sản phẩm (Hình 4.4) hiển thị đầy đủ thư viện ảnh nhiều góc chụp, chức năng phóng to ảnh và mở Video đánh giá, chuyển đổi giá Chính hãng/Nhập khẩu, chọn biến thể màu/kit, 4 tab thông tin chi tiết (Tổng quan, Thông số kỹ thuật từ specs_json, Trong hộp gồm có và danh sách Máy cũ có sẵn tại từng chi nhánh). Các màn hình rộng này được trình bày lần lượt ở bốn trang khổ ngang tiếp theo.")

    r.figure(
        SHOTS_DIR / "01_man_hinh_dang_nhap.png",
        "Hình 4.1: Màn hình Đăng nhập, Đăng ký tài khoản và chế độ Khách vãng lai",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "02_trang_chu_khach_hang.png",
        "Hình 4.2: Giao diện Trang chủ Khách hàng với Hero Banner tự chạy và kệ Flash Sale",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "03_cua_hang_san_pham.png",
        "Hình 4.3: Màn hình Cửa hàng với lưới 77 sản phẩm đang bán và bộ lọc đa tiêu chí",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "04_chi_tiet_san_pham.png",
        "Hình 4.4: Hộp thoại Chi tiết sản phẩm (thư viện ảnh, thông số kỹ thuật, máy cũ sẵn hàng)",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.p("Bên cạnh các màn hình duyệt sản phẩm rộng, hệ thống cung cấp hai hộp thoại tương tác nghiệp vụ quan trọng gồm Hộp thoại Đặt hàng thành công & Thanh toán tiền cọc qua mã QR nội bộ vẽ bằng Java2D (Hình 4.5 — cho phép đối chiếu số tiền cọc quy định, bấm xác nhận chuyển khoản cọc gọi Stored Procedure sp_confirm_order_deposit) và Hộp thoại Khôi phục mật khẩu 2 bước gửi mã OTP 6 chữ số về hộp thư Gmail qua Jakarta Mail SMTP (Hình 4.6 — hiệu lực 5 phút, giới hạn tối đa 5 lần nhập sai, lưu băm PBKDF2 trên bảng password_resets, không lộ mã OTP trên giao diện).")

    r.figure(
        SHOTS_DIR / "09_dat_hang_qr_coc.png",
        "Hình 4.5: Hộp thoại Đặt hàng thành công và Thanh toán tiền cọc bằng mã QR nội bộ (Java2D)",
        max_w_cm=15.5, max_h_cm=10.6, border=True
    )

    r.figure(
        SHOTS_DIR / "10_quen_mat_khau_otp.png",
        "Hình 4.6: Hộp thoại Quên mật khẩu — Bước 2 nhập mã OTP nhận từ Gmail và đặt mật khẩu mới",
        max_w_cm=11.0, max_h_cm=9.6, border=True
    )

    r.h2("4.3.2 Giao diện phân hệ Nhân viên và Quản trị viên (Staff & Admin)")
    r.p("Đối với vai trò Quản trị viên, Màn hình Tổng quan (Hình 4.7) hiển thị 6 thẻ KPI lấy trực tiếp từ Stored Procedure sp_get_admin_dashboard_stats (Doanh thu đã cọc 236,7 triệu ₫, 11 đơn hàng, 4 đơn chờ xác nhận, 77 sản phẩm đang bán, 73 máy cũ có sẵn, 0 sản phẩm sắp hết hàng), biểu đồ cột doanh thu theo tháng vẽ bằng Java2D (chuyển đổi 6/12 tháng), bảng Top 5 sản phẩm bán chạy và danh sách đơn hàng mới nhất. Trong tác vụ bán trực tiếp, Màn hình Bán hàng tại quầy POS (Hình 4.8) chia đôi trực quan giữa kho tra cứu nhanh hai tab (77 mẫu hàng mới và 73 máy cũ) với phiếu bán hàng hỗ trợ chọn khách sẵn có, tích thu đủ tiền tại quầy và in hóa đơn ngay sau khi chốt đơn.")
    r.p("Màn hình Quản lý đơn hàng (Hình 4.9) cho phép Nhân viên và Quản trị viên tìm kiếm, lọc theo 5 trạng thái đơn, xem đầy đủ mã đơn và bảng sản phẩm chi tiết, xác nhận đã nhận tiền cọc thủ công, chuyển trạng thái giao hàng/hoàn tất (được bảo vệ bởi Trigger), hủy đơn hoàn tồn kho, in hóa đơn và xuất dữ liệu ra tệp CSV. Cuối cùng, Màn hình Quản lý kho Máy cũ (Hình 4.10) hiển thị chi tiết toàn bộ 83 máy cũ (73 máy còn sẵn với tổng giá trị 865.780.000 ₫), hỗ trợ lọc theo chi nhánh và trạng thái bán, thêm/sửa/xóa hoặc đổi trạng thái bán tức thì kèm tự động đồng bộ lại thống kê sản phẩm nhờ 3 Trigger trên MySQL. Cả bốn màn hình quản trị rộng này được phóng lớn trên bốn trang khổ ngang kế tiếp.")

    r.figure(
        SHOTS_DIR / "05_dashboard_quan_tri.png",
        "Hình 4.7: Màn hình Tổng quan Quản trị viên (Dashboard KPI, Biểu đồ doanh thu & Top 5 bán chạy)",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "06_ban_hang_pos.png",
        "Hình 4.8: Màn hình Bán hàng tại quầy (POS) hỗ trợ cả hàng mới, máy cũ và in hóa đơn",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "07_quan_ly_don_hang.png",
        "Hình 4.9: Màn hình Quản lý đơn hàng, xem chi tiết sản phẩm, xác nhận tiền cọc và xuất CSV",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.figure(
        SHOTS_DIR / "08_quan_ly_may_cu.png",
        "Hình 4.10: Màn hình Quản lý kho Máy cũ theo chi nhánh, phân hạng ngoại hình, số serial và số shot",
        max_w_cm=24.4, max_h_cm=13.8, border=True, landscape=True
    )

    r.h1("4.4 Kiểm thử hệ thống và đánh giá kết quả")
    r.p("Nhóm đã thực hiện kiểm thử ở cả hai cấp độ: (1) Kiểm thử tự động bằng JUnit Jupiter 5.11.4 chạy trực tiếp qua lệnh gradlew.bat test trên tệp DesktopVerificationTest.java gồm 10 nhóm ca kiểm thử đơn vị và tích hợp thực trên máy chủ MySQL mayanh_vietnam (tự động hoàn tác dữ liệu thử nghiệm sau khi chạy); và (2) Kiểm thử nghiệm thu giao diện (UAT) trên cả 4 vai trò người dùng. Kết quả 15 ca kiểm thử tiêu biểu được tổng hợp tại Bảng 4.1 (toàn bộ đạt 15/15 ca, tỷ lệ thành công 100%).")

    r.table(
        "Bảng 4.1: Kết quả kiểm thử tự động (JUnit 5) và kiểm thử nghiệm thu chức năng (UAT)",
        headers=["Mã TC", "Hạng mục kiểm thử", "Dữ liệu / Thao tác kiểm thử", "Kết quả mong đợi", "Trạng thái"],
        rows=[
            ("TC-01", "Công thức tính tiền cọc (JUnit)", "Kiểm thử 11 giá trị biên từ -500k đến 100 triệu ₫.",
             "Khớp chính xác 100% các mốc 10%/15%/20% và ngưỡng sàn/trần.", "Đạt (PASS)"),
            ("TC-02", "Trạng thái phiên StoreState (JUnit)", "So sánh 4 SP, xem 15 SP gần đây, thêm trùng máy cũ vào giỏ.",
             "Chặn SP thứ 4 khi so sánh, giữ tối đa 12 SP xem gần đây, không trùng máy cũ.", "Đạt (PASS)"),
            ("TC-03", "Kiểm chứng thuần Java Swing (JUnit)", "Kiểm tra phân cấp kế thừa 16 lớp UI chính (gồm ForgotPasswordDialog) & import.",
             "100% kế thừa JFrame/JPanel/JDialog, không phụ thuộc Web/Android.", "Đạt (PASS)"),
            ("TC-04", "Xác thực PBKDF2 & Phân quyền (JUnit)", "Đăng nhập đúng 3 vai trò (admin/staff/customer) và thử sai mật khẩu.",
             "Mở đúng session từng vai trò; từ chối sai mật khẩu & email không tồn tại.", "Đạt (PASS)"),
            ("TC-05", "Stored Procedure Dashboard (JUnit)", "Gọi loadDashboardStats() thực thi sp_get_admin_dashboard_stats.",
             "Trả đúng 77 SP bán, 73 máy cũ, 4 đơn chờ, 11 tổng đơn, 236,71 tr ₫.", "Đạt (PASS)"),
            ("TC-06", "Transaction đặt hàng trừ kho (JUnit)", "Gọi placeOrder() cho sản phẩm còn tồn >= 2 với PTTT BANK_TRANSFER.",
             "Tạo đơn MAVN-... (pending_qr), trừ chính xác stock_quantity đi 1.", "Đạt (PASS)"),
            ("TC-07", "Trigger chặn giao chưa cọc (JUnit)", "Cập nhật đơn vừa tạo (chưa cọc) sang trạng thái shipping.",
             "Trigger phát SQLSTATE '45000', chặn cập nhật và báo lỗi tiếng Việt.", "Đạt (PASS)"),
            ("TC-08", "Stored Procedure xác nhận cọc (JUnit)", "Gọi confirmQrDeposit() thực thi sp_confirm_order_deposit.",
             "Chuyển payment_status sang 'deposit_paid', status sang 'confirmed', sinh mã TX-...", "Đạt (PASS)"),
            ("TC-09", "Hủy đơn tự hoàn tồn kho (JUnit)", "Chuyển đơn kiểm thử sang cancelled qua updateOrderStatus().",
             "Tự động cộng trả stock_quantity về đúng giá trị ban đầu.", "Đạt (PASS)"),
            ("TC-10", "Trigger đồng bộ kho máy cũ (JUnit)", "Thêm mới rồi xóa 1 bản ghi used_units cho sản phẩm đầu tiên.",
             "products.used_count tăng/giảm đúng ±1 và min_used_price tự cập nhật.", "Đạt (PASS)"),
            ("TC-11", "Kiểm tra giá dương & chặn giá 0₫ (JUnit)", "Duyệt toàn bộ 77 SP đang bán và thử đặt đơn với SP giá 0₫.",
             "77/77 SP có giá dương; placeOrder() ném IOException chặn đặt hàng giá 0₫.", "Đạt (PASS)"),
            ("TC-12", "Quên/Đặt lại MK OTP, Đổi MK & Admin Reset (JUnit)", "Tạo TK, thử sai SĐT/sai OTP, đặt lại bằng OTP đúng, đổi MK và Admin reset MK.",
             "Chặn sai SĐT/sai OTP (đếm lượt), khóa tái sử dụng OTP, cập nhật PBKDF2 đúng.", "Đạt (PASS)"),
            ("TC-13", "Khách tự hủy đơn chờ & Chặn hủy đã cọc (JUnit)", "Khách tự hủy đơn COD pending rồi thử hủy đơn QR đã xác nhận cọc.",
             "Đơn pending hủy thành công và hoàn kho; đơn đã cọc bị chặn bằng ngoại lệ.", "Đạt (PASS)"),
            ("TC-14", "Tải 205 ảnh cục bộ & lọc Cửa hàng (UAT)", "Mở HomePanel, ShopPanel, ProductDetailDialog không cần Internet.",
             "Hiển thị đủ ảnh WebP/JPG/PNG sắc nét, không cắt chữ tên thẻ SP, lọc tức thì.", "Đạt (PASS)"),
            ("TC-15", "Bố cục thanh công cụ & Xuất CSV (UAT)", "Kiểm tra UsedUnitsPanel, ProfilePanel, CustomerPanel, OrderPanel ở 1366x820.",
             "Không chồng lấn nút bấm, đủ nút Đổi MK/Quên MK/Đặt lại MK, xuất CSV UTF-8.", "Đạt (PASS)"),
        ],
        col_widths_cm=[1.4, 3.1, 4.7, 4.4, 1.9],
        font_size=9.8,
        align_cols=[WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT,
                    WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER]
    )

    # ========================================================================
    # CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN
    # ========================================================================
    r.chapter("CHƯƠNG 5: KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN")

    r.h1("5.1 Kết quả đạt được")
    r.p("Sau quá trình phân tích, thiết kế, cài đặt và kiểm thử nghiêm túc với sự phối hợp rõ ràng giữa hai thành viên, nhóm đã hoàn thành trọn vẹn mục tiêu đề ra của đồ án \"Xây dựng phần mềm Desktop bán hàng và quản lý cửa hàng Máy Ảnh Việt Nam bằng Java Swing và MySQL\":")
    r.bullet("Hoàn thiện ứng dụng Desktop thuần Java 17 Swing: ", "Gồm 48 tệp mã nguồn Java (10.234 dòng lệnh thực thi) tích hợp FlatLaf 3.5.4, Java2D và Jakarta Mail (Gmail SMTP gửi OTP khôi phục mật khẩu), đóng gói chạy 1 chạm bằng start-app.bat và mở trực tiếp được trên Eclipse/IntelliJ/VS Code.")
    r.bullet("Hoàn thiện cơ sở dữ liệu MySQL chuẩn hóa và dữ liệu thực tế phong phú: ", "Gồm 13 bảng chuẩn 3NF, 4 Trigger nghiệp vụ, 3 Stored Procedure cùng dữ liệu mẫu phong phú (101 sản phẩm, 83 máy cũ, 24 danh mục, 41 thương hiệu, 5 chi nhánh, 11 đơn hàng mẫu và 205 ảnh sản phẩm cục bộ).")
    r.bullet("Đáp ứng đầy đủ nghiệp vụ đặc thù ngành thiết bị nhiếp ảnh: ", "Hỗ trợ 4 chế độ phân quyền, đầy đủ vòng đời mật khẩu (Đăng ký, Quên/Đặt lại mật khẩu OTP 6 số, Đổi mật khẩu, Admin tạo tài khoản & đặt lại mật khẩu), giá kép Chính hãng/Nhập khẩu, biến thể sản phẩm, quản lý từng chiếc máy cũ theo serial/số shot/chi nhánh, so sánh tối đa 3 sản phẩm, bán hàng POS, đặt cọc QR và tự hủy đơn chờ hoàn kho trong ACID Transaction.")
    r.bullet("Kiểm chứng tin cậy bằng kiểm thử tự động: ", "Bộ kiểm thử JUnit 5 (DesktopVerificationTest, 10 nhóm test) vượt qua 100% các kịch bản đơn vị và tích hợp trực tiếp trên CSDL MySQL thực tế, đồng thời rà soát và khắc phục triệt để các lỗi giao diện và ràng buộc dữ liệu giá bán.")

    r.h1("5.2 Hạn chế của đề tài")
    r.p("Bên cạnh những kết quả đạt được, do giới hạn về thời gian thực hiện đồ án học phần và điều kiện thiết bị phần cứng, hệ thống vẫn còn một số hạn chế nhất định:")
    r.bullet("Thanh toán QR ở mức mô phỏng nội bộ: ", "Hộp thoại thanh toán cọc mã QR hiện hoạt động 100% offline theo cơ chế bấm xác nhận nội bộ (hoặc nhân viên xác nhận thủ công), chưa kết nối trực tiếp API đối soát biến động số dư tự động (Webhook) của ngân hàng thực tế.")
    r.bullet("In hóa đơn chuẩn văn bản hệ thống: ", "Chức năng in hóa đơn POS hiện sử dụng chuẩn in của Java Swing (JTextArea.print), chưa tích hợp bộ lệnh điều khiển chuyên dụng ESC/POS cho máy in hóa đơn nhiệt khổ 80mm và máy quét mã vạch serial cầm tay.")
    r.bullet("Phạm vi triển khai cục bộ / mạng LAN: ", "Hệ thống tối ưu cho mô hình máy đơn hoặc mạng nội bộ cửa hàng (cùng trỏ về một máy chủ MySQL LAN), chưa xây dựng tầng đồng bộ thời gian thực đa chi nhánh qua Internet.")

    r.h1("5.3 Hướng phát triển trong tương lai")
    r.p("Để phần mềm có thể đưa vào vận hành thương mại thực tế tại chuỗi cửa hàng thiết bị nhiếp ảnh quy mô lớn hơn, nhóm đề xuất các hướng mở rộng tiếp theo:")
    r.bullet("Tích hợp phần cứng bán lẻ chuyên dụng: ", "Kết nối máy quét mã vạch Barcode/QR đọc nhanh số SKU và serial máy cũ tại quầy POS, cùng giao thức in hóa đơn nhiệt ESC/POS khổ 58mm/80mm.")
    r.bullet("Bổ sung phân hệ Bảo hành và Thu cũ đổi mới (Trade-in): ", "Theo dõi lịch sử tiếp nhận sửa chữa, bảo hành theo số serial và quy trình định giá thu mua máy cũ trực tiếp từ khách hàng để tự động nhập vào bảng used_units.")
    r.bullet("Sao lưu tự động và mở rộng đối soát thanh toán: ", "Xây dựng lịch sao lưu tự động (mysqldump) định kỳ hàng ngày, báo cáo lợi nhuận gộp theo từng chi nhánh và tùy chọn kết nối chuẩn VietQR khi cửa hàng có mạng Internet.")

    # ========================================================================
    # TÀI LIỆU THAM KHẢO (CHUẨN QĐ 309/QĐ-ĐHNCT: TÁCH TIẾNG VIỆT & TIẾNG ANH)
    # ========================================================================
    r.special_heading("TÀI LIỆU THAM KHẢO")

    r.h1("Tài liệu tiếng Việt")
    r.ref("[1] Nguyễn Văn Ba (2015), Phân tích và Thiết kế Hệ thống Thông tin, Nhà xuất bản Đại học Quốc gia Hà Nội.")
    r.ref("[2] Đặng Văn Đức (2018), Phân tích thiết kế hướng đối tượng bằng UML, Nhà xuất bản Giáo dục Việt Nam.")
    r.ref("[3] Trường Đại học Nam Cần Thơ (2016), Quyết định số 309/QĐ-ĐHNCT ngày 08/12/2016 về việc ban hành Quy định trình bày chuyên đề, tiểu luận, khóa luận tốt nghiệp và đồ án tốt nghiệp, Cần Thơ.")
    r.ref("[4] Lê Tiến Vương (2016), Nhập môn Cơ sở dữ liệu quan hệ, Nhà xuất bản Khoa học và Kỹ thuật.")

    r.h1("Tài liệu tiếng Anh")
    r.ref("[5] FormDev Software GmbH (2025), FlatLaf — Flat Look and Feel for Java Swing Desktop Applications (Version 3.5.4), https://www.formdev.com/flatlaf/.")
    r.ref("[6] MariaDB Foundation (2024), MariaDB 10.4 Knowledge Base — InnoDB Storage Engine and Locking Reads (SELECT ... FOR UPDATE), https://mariadb.com/kb/en/.")
    r.ref("[7] Moriarty, K., Kaliski, B., & Rusch, A. (2017), PKCS #5: Password-Based Cryptography Specification Version 2.1 (RFC 8018 / PBKDF2WithHmacSHA256), Internet Engineering Task Force.")
    r.ref("[8] Object Management Group (OMG) (2017), OMG Unified Modeling Language (OMG UML) Specification, Version 2.5.1, https://www.omg.org/spec/UML/.")
    r.ref("[9] Oracle Corporation (2024), Java Platform, Standard Edition 17 API Specification & Creating a GUI with Swing Tutorial, https://docs.oracle.com/en/java/javase/17/.")
    r.ref("[10] Oracle Corporation (2024), MySQL 8.0 / Connector/J 8.4 Developer Guide (JDBC 4.3, Transactions, Triggers and Stored Routines), https://dev.mysql.com/doc/.")

    # ========================================================================
    # PHỤ LỤC: HƯỚNG DẪN CÀI ĐẶT, CHẠY PHẦN MỀM VÀ TÀI KHOẢN DEMO
    # ========================================================================
    r.special_heading("PHỤ LỤC: HƯỚNG DẪN CÀI ĐẶT, KHỞI CHẠY VÀ TÀI KHOẢN DEMO")

    r.h1("A.1 Yêu cầu môi trường và các bước triển khai nhanh")
    r.bullet("Bước 1 — Cài đặt môi trường: ", "Cài đặt Java Development Kit (JDK) phiên bản 17 trở lên và XAMPP (hoặc MySQL Server 5.7 / 8.0 / MariaDB 10.4+).")
    r.bullet("Bước 2 — Khởi động MySQL và nạp CSDL: ", "Tại thư mục gốc đồ án d:\\MayAnh, chạy tệp start-mysql.bat để bật XAMPP MySQL ở cổng 3307 (hoặc bật MySQL trên cổng 3306 và chỉnh DB_PORT trong tệp local.properties), sau đó chạy import-database.bat để nạp tự động database/01_schema.sql và database/02_seed_data.sql.")
    r.bullet("Bước 3 — Khởi chạy ứng dụng 1 chạm: ", "Nháy đúp chuột vào tệp start-app.bat (hoặc chạy lệnh .\\gradlew.bat run --no-daemon trong PowerShell). Để mở mã nguồn bằng Eclipse IDE, chọn File -> Import -> Gradle -> Existing Gradle Project -> chọn thư mục desktop-app -> chọn JDK 17 -> chạy lớp DesktopApplication.java.")

    r.h1("A.2 Danh sách tài khoản đăng nhập thử nghiệm (Demo)")
    r.p("Tất cả các tài khoản mẫu trong cơ sở dữ liệu mayanh_vietnam đều được băm mật khẩu chuẩn PBKDF2-SHA256 với mật khẩu dùng chung là 123456 nhằm thuận tiện cho việc kiểm tra và đánh giá đồ án theo Bảng A.1.")

    r.table(
        "Bảng A.1: Danh sách tài khoản thử nghiệm theo 4 chế độ truy cập",
        headers=["Vai trò truy cập", "Email đăng nhập", "Mật khẩu", "Màn hình mặc định khi vào"],
        rows=[
            ("Quản trị viên (admin)", "admin@mayanhvietnam.com\n(hoặc dinhlamtq2000@gmail.com)", "123456", "Tổng quan & Biểu đồ (DashboardPanel)"),
            ("Nhân viên (staff)", "nhanvien@mayanhvietnam.com", "123456", "Bán hàng tại quầy (PosPanel)"),
            ("Khách hàng (customer)", "nguoidung@mayanhvietnam.com", "123456", "Trang chủ Cửa hàng (HomePanel)"),
            ("Khách vãng lai (guest)", "Bấm nút \"Tiếp tục với vai trò Khách vãng lai\"", "Không cần", "Trang chủ chế độ xem tự do (HomePanel)"),
        ],
        col_widths_cm=[3.2, 6.0, 2.1, 4.2],
        font_size=11.0,
        align_cols=[WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.LEFT, WD_ALIGN_PARAGRAPH.CENTER, WD_ALIGN_PARAGRAPH.LEFT]
    )


if __name__ == "__main__":
    builder = DncReportBuilder()
    populate_report(builder)
    builder.save_and_export()
