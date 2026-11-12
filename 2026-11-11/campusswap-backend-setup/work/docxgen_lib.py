#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""python-docx 辅助函数：字体、表格、底纹、域、行内格式。"""
import re

from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Emu, Pt, RGBColor

BODY_ASCII = "Calibri"
BODY_CJK = "宋体"
HEAD_ASCII = "Microsoft YaHei"
HEAD_CJK = "微软雅黑"
CODE_FONT = "Consolas"
CODE_COLOR = "C7254E"
TEXT_COLOR = "262626"
MUTED_COLOR = "595959"


def set_run_font(run, size=10.5, bold=False, color=None,
                 ascii_font=BODY_ASCII, east_asia=BODY_CJK):
    run.font.name = ascii_font
    run.font.size = Pt(size)
    run.bold = bold
    if color:
        run.font.color.rgb = RGBColor.from_string(color)
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.insert(0, rfonts)
    rfonts.set(qn("w:ascii"), ascii_font)
    rfonts.set(qn("w:hAnsi"), ascii_font)
    rfonts.set(qn("w:eastAsia"), east_asia)
    rfonts.set(qn("w:cs"), ascii_font)


def set_style_font(style, size=10.5, bold=False, color=None,
                   ascii_font=BODY_ASCII, east_asia=BODY_CJK):
    style.font.name = ascii_font
    style.font.size = Pt(size)
    style.font.bold = bold
    if color:
        style.font.color.rgb = RGBColor.from_string(color)
    rpr = style.element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.insert(0, rfonts)
    rfonts.set(qn("w:ascii"), ascii_font)
    rfonts.set(qn("w:hAnsi"), ascii_font)
    rfonts.set(qn("w:eastAsia"), east_asia)
    rfonts.set(qn("w:cs"), ascii_font)


def set_run_shading(run, fill="F2F2F2"):
    rpr = run._element.get_or_add_rPr()
    old = rpr.find(qn("w:shd"))
    if old is not None:
        rpr.remove(old)
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    rpr.append(shd)


def add_field(paragraph, instr, placeholder="1", size=9, color="808080"):
    run = paragraph.add_run()
    set_run_font(run, size=size, color=color)
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr_el = OxmlElement("w:instrText")
    instr_el.set(qn("xml:space"), "preserve")
    instr_el.text = " {} ".format(instr)
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    text_el = OxmlElement("w:t")
    text_el.text = placeholder
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    for el in (begin, instr_el, separate, text_el, end):
        run._r.append(el)
    return run


def add_toc_field(paragraph, levels="1-3"):
    run = paragraph.add_run()
    set_run_font(run, size=10.5, color=MUTED_COLOR)
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr_el = OxmlElement("w:instrText")
    instr_el.set(qn("xml:space"), "preserve")
    instr_el.text = ' TOC \\o "{}" \\h \\z \\u '.format(levels)
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    text_el = OxmlElement("w:t")
    text_el.text = "右键选择“更新域”生成目录"
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    for el in (begin, instr_el, separate, text_el, end):
        run._r.append(el)
    return run


def set_update_fields(doc):
    settings = doc.settings.element
    for old in settings.findall(qn("w:updateFields")):
        settings.remove(old)
    update = OxmlElement("w:updateFields")
    update.set(qn("w:val"), "true")
    settings.append(update)


def set_cell_shading(cell, fill):
    tcpr = cell._tc.get_or_add_tcPr()
    old = tcpr.find(qn("w:shd"))
    if old is not None:
        tcpr.remove(old)
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), fill)
    tcpr.append(shd)


def set_cell_no_wrap(cell):
    tcpr = cell._tc.get_or_add_tcPr()
    if tcpr.find(qn("w:noWrap")) is None:
        tcpr.append(OxmlElement("w:noWrap"))


def set_cell_margins(cell, top=40, bottom=40, left=80, right=80):
    tcpr = cell._tc.get_or_add_tcPr()
    old = tcpr.find(qn("w:tcMar"))
    if old is not None:
        tcpr.remove(old)
    mar = OxmlElement("w:tcMar")
    for tag, value in (("top", top), ("left", left), ("bottom", bottom), ("right", right)):
        el = OxmlElement("w:{}".format(tag))
        el.set(qn("w:w"), str(value))
        el.set(qn("w:type"), "dxa")
        mar.append(el)
    tcpr.append(mar)


def set_table_width_pct(table, pct=5000):
    tblpr = table._tbl.tblPr
    tblw = tblpr.find(qn("w:tblW"))
    if tblw is None:
        tblw = OxmlElement("w:tblW")
        tblpr.append(tblw)
    tblw.set(qn("w:w"), str(pct))
    tblw.set(qn("w:type"), "pct")


def set_table_borders(table, color="BFBFBF", size=4, none=False):
    tblpr = table._tbl.tblPr
    old = tblpr.find(qn("w:tblBorders"))
    if old is not None:
        tblpr.remove(old)
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        el = OxmlElement("w:{}".format(edge))
        el.set(qn("w:val"), "nil" if none else "single")
        el.set(qn("w:sz"), str(size))
        el.set(qn("w:space"), "0")
        el.set(qn("w:color"), color)
        borders.append(el)
    tblpr.append(borders)


def set_row_flag(row, tag):
    trpr = row._tr.get_or_add_trPr()
    if trpr.find(qn("w:{}".format(tag))) is None:
        trpr.append(OxmlElement("w:{}".format(tag)))


def add_paragraph_border(paragraph, edge="bottom", color="BFBFBF", size=4, space=4):
    ppr = paragraph._p.get_or_add_pPr()
    old = ppr.find(qn("w:pBdr"))
    if old is not None:
        ppr.remove(old)
    bdr = OxmlElement("w:pBdr")
    el = OxmlElement("w:{}".format(edge))
    el.set(qn("w:val"), "single")
    el.set(qn("w:sz"), str(size))
    el.set(qn("w:space"), str(space))
    el.set(qn("w:color"), color)
    bdr.append(el)
    ppr.append(bdr)


INLINE_RE = re.compile(r"(\*\*.+?\*\*|`[^`]*`)")


def parse_inline(text):
    tokens = []
    pos = 0
    for match in INLINE_RE.finditer(text):
        if match.start() > pos:
            tokens.append((text[pos:match.start()], False, False))
        token = match.group(0)
        if token.startswith("**"):
            tokens.append((token[2:-2], True, False))
        else:
            tokens.append((token[1:-1], False, True))
        pos = match.end()
    if pos < len(text):
        tokens.append((text[pos:], False, False))
    return tokens


def add_inline_runs(paragraph, text, size=10.5, bold=False, color=None,
                    code_color=CODE_COLOR, code_size=None):
    if code_size is None:
        code_size = max(8.0, size - 1)
    for txt, is_bold, is_code in parse_inline(text or ""):
        if txt == "":
            continue
        run = paragraph.add_run(txt)
        if is_code:
            set_run_font(run, size=code_size, bold=False, color=code_color,
                         ascii_font=CODE_FONT, east_asia=BODY_CJK)
            set_run_shading(run, "F2F2F2")
        else:
            set_run_font(run, size=size, bold=(bold or is_bold), color=color)


def split_table_row(line):
    text = line.strip()
    if text.startswith("|"):
        text = text[1:]
    if text.endswith("|"):
        text = text[:-1]
    parts = re.split(r"(?<!\\)\|", text)
    return [part.strip().replace("\\|", "|") for part in parts]


def display_width(text):
    text = (text or "").replace("`", "")
    return sum(2 if ord(ch) > 127 else 1 for ch in text)


def add_md_table(doc, table_lines, content_width_cm=17.0):
    rows = [split_table_row(line) for line in table_lines]
    if len(rows) < 2:
        return
    header = rows[0]
    body = rows[2:] if len(rows) > 2 else []
    ncols = len(header)

    def normalize(row):
        row = list(row[:ncols])
        return row + [""] * (ncols - len(row))

    header = normalize(header)
    body = [normalize(row) for row in body]

    weights = []
    for idx in range(ncols):
        longest = 4
        for row in [header] + body:
            longest = max(longest, display_width(row[idx]))
        weights.append(min(max(longest, 4), 48))
    total = float(sum(weights))
    content_width = Cm(content_width_cm)
    widths = [Emu(int(content_width * weight / total)) for weight in weights]

    table = doc.add_table(rows=1, cols=ncols)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    set_table_width_pct(table, 5000)
    set_table_borders(table, color="BFBFBF", size=4)
    table.autofit = True

    header_row = table.rows[0]
    set_row_flag(header_row, "cantSplit")
    set_row_flag(header_row, "tblHeader")
    for idx, text in enumerate(header):
        cell = header_row.cells[idx]
        set_cell_shading(cell, "D9E2F3")
        set_cell_margins(cell)
        cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
        paragraph = cell.paragraphs[0]
        paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
        paragraph.paragraph_format.space_before = Pt(0)
        paragraph.paragraph_format.space_after = Pt(0)
        paragraph.paragraph_format.line_spacing = 1.0
        add_inline_runs(paragraph, text, size=9, bold=True)

    for row_data in body:
        row = table.add_row()
        set_row_flag(row, "cantSplit")
        for idx, text in enumerate(row_data):
            cell = row.cells[idx]
            set_cell_margins(cell)
            cell.vertical_alignment = WD_ALIGN_VERTICAL.TOP
            paragraph = cell.paragraphs[0]
            paragraph.paragraph_format.space_before = Pt(0)
            paragraph.paragraph_format.space_after = Pt(0)
            paragraph.paragraph_format.line_spacing = 1.0
            add_inline_runs(paragraph, text, size=9)

    for idx, width in enumerate(widths):
        table.columns[idx].width = width


def add_code_block(doc, code_lines, content_width_cm=17.0):
    table = doc.add_table(rows=1, cols=1)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    set_table_width_pct(table, 5000)
    set_table_borders(table, none=True)
    table.autofit = False
    set_row_flag(table.rows[0], "cantSplit")

    cell = table.cell(0, 0)
    cell.width = Cm(content_width_cm)
    set_cell_shading(cell, "F2F2F2")
    set_cell_no_wrap(cell)
    set_cell_margins(cell, top=80, bottom=80, left=120, right=120)

    first = True
    for line in code_lines:
        paragraph = cell.paragraphs[0] if first else cell.add_paragraph()
        first = False
        paragraph.paragraph_format.space_before = Pt(0)
        paragraph.paragraph_format.space_after = Pt(0)
        paragraph.paragraph_format.line_spacing = 1.0
        run = paragraph.add_run(line if line else " ")
        set_run_font(run, size=9, bold=False, color="333333",
                     ascii_font=CODE_FONT, east_asia=BODY_CJK)
