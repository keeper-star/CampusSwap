#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把 api-doc.md 转换为格式化 Word 文档（标题大纲、真实表格、代码块、域目录、页脚页码）。"""
import os
import re
import sys

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.shared import Cm, Pt

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from docxgen_lib import (  # noqa: E402
    BODY_ASCII,
    BODY_CJK,
    HEAD_ASCII,
    HEAD_CJK,
    MUTED_COLOR,
    TEXT_COLOR,
    add_code_block,
    add_field,
    add_inline_runs,
    add_md_table,
    add_paragraph_border,
    add_toc_field,
    set_run_font,
    set_style_font,
    set_update_fields,
)

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = os.path.join(BASE, "outputs", "api-doc.md")
OUTPUT = os.path.join(BASE, "outputs", "api-doc.docx")
CONTENT_WIDTH_CM = 17.0


def setup_page(doc):
    section = doc.sections[0]
    section.page_width = Cm(21.0)
    section.page_height = Cm(29.7)
    section.top_margin = Cm(2.0)
    section.bottom_margin = Cm(2.0)
    section.left_margin = Cm(2.0)
    section.right_margin = Cm(2.0)
    section.header_distance = Cm(1.0)
    section.footer_distance = Cm(1.0)
    return section


def setup_styles(doc):
    normal = doc.styles["Normal"]
    set_style_font(normal, size=10.5, color=TEXT_COLOR,
                   ascii_font=BODY_ASCII, east_asia=BODY_CJK)
    normal.paragraph_format.space_after = Pt(6)
    normal.paragraph_format.line_spacing = 1.25

    h1 = doc.styles["Heading 1"]
    set_style_font(h1, size=18, bold=True, color="1F3864",
                   ascii_font=HEAD_ASCII, east_asia=HEAD_CJK)
    h1.paragraph_format.space_before = Pt(6)
    h1.paragraph_format.space_after = Pt(12)
    h1.paragraph_format.keep_with_next = True

    h2 = doc.styles["Heading 2"]
    set_style_font(h2, size=15, bold=True, color="1F3864",
                   ascii_font=HEAD_ASCII, east_asia=HEAD_CJK)
    h2.paragraph_format.space_before = Pt(18)
    h2.paragraph_format.space_after = Pt(8)
    h2.paragraph_format.keep_with_next = True

    h3 = doc.styles["Heading 3"]
    set_style_font(h3, size=12.5, bold=True, color="2E5496",
                   ascii_font=HEAD_ASCII, east_asia=HEAD_CJK)
    h3.paragraph_format.space_before = Pt(12)
    h3.paragraph_format.space_after = Pt(6)
    h3.paragraph_format.keep_with_next = True

    bullet = doc.styles["List Bullet"]
    set_style_font(bullet, size=10.5, color=TEXT_COLOR,
                   ascii_font=BODY_ASCII, east_asia=BODY_CJK)
    bullet.paragraph_format.space_after = Pt(3)
    bullet.paragraph_format.line_spacing = 1.2


def setup_header_footer(section):
    header = section.header
    hp = header.paragraphs[0]
    add_paragraph_border(hp, edge="bottom", color="BFBFBF", size=4, space=4)
    hp.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    run = hp.add_run("CampusSwap 校园二手交易平台接口文档")
    set_run_font(run, size=8, color="808080", ascii_font=BODY_ASCII, east_asia=BODY_CJK)

    footer = section.footer
    fp = footer.paragraphs[0]
    add_paragraph_border(fp, edge="top", color="BFBFBF", size=4, space=4)
    fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = fp.add_run("第 ")
    set_run_font(run, size=9, color="808080", ascii_font=BODY_ASCII, east_asia=BODY_CJK)
    add_field(fp, "PAGE", "1", size=9, color="808080")
    run = fp.add_run(" 页 / 共 ")
    set_run_font(run, size=9, color="808080", ascii_font=BODY_ASCII, east_asia=BODY_CJK)
    add_field(fp, "NUMPAGES", "1", size=9, color="808080")
    run = fp.add_run(" 页")
    set_run_font(run, size=9, color="808080", ascii_font=BODY_ASCII, east_asia=BODY_CJK)


def add_toc(doc):
    label = doc.add_paragraph()
    label.paragraph_format.space_before = Pt(12)
    label.paragraph_format.space_after = Pt(8)
    run = label.add_run("目录")
    set_run_font(run, size=16, bold=True, color="1F3864",
                 ascii_font=HEAD_ASCII, east_asia=HEAD_CJK)

    field_para = doc.add_paragraph()
    field_para.paragraph_format.space_before = Pt(0)
    field_para.paragraph_format.space_after = Pt(0)
    add_toc_field(field_para, levels="1-3")
    doc.add_page_break()


def add_heading_text(doc, text, level):
    paragraph = doc.add_heading("", level=level)
    size = {1: 18, 2: 15, 3: 12.5}[level]
    color = "1F3864" if level <= 2 else "2E5496"
    add_inline_runs(paragraph, text, size=size, bold=True, color=color)


def add_body_paragraph(doc, text):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(0)
    paragraph.paragraph_format.space_after = Pt(6)
    paragraph.paragraph_format.line_spacing = 1.25
    add_inline_runs(paragraph, text, size=10.5, color=TEXT_COLOR)


def add_bullet(doc, text):
    paragraph = doc.add_paragraph(style="List Bullet")
    paragraph.paragraph_format.space_before = Pt(0)
    paragraph.paragraph_format.space_after = Pt(3)
    paragraph.paragraph_format.line_spacing = 1.2
    add_inline_runs(paragraph, text, size=10.5, color=TEXT_COLOR)


def add_quote(doc, text):
    paragraph = doc.add_paragraph()
    add_paragraph_border(paragraph, edge="left", color="BFBFBF", size=12, space=6)
    paragraph.paragraph_format.left_indent = Cm(0.5)
    paragraph.paragraph_format.space_before = Pt(0)
    paragraph.paragraph_format.space_after = Pt(4)
    paragraph.paragraph_format.line_spacing = 1.2
    add_inline_runs(paragraph, text, size=9.5, color=MUTED_COLOR)


def add_spacer(doc, size=3):
    paragraph = doc.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(0)
    paragraph.paragraph_format.space_after = Pt(0)
    paragraph.paragraph_format.line_spacing = Pt(size)
    run = paragraph.add_run(" ")
    set_run_font(run, size=size, color=TEXT_COLOR, ascii_font=BODY_ASCII, east_asia=BODY_CJK)


def is_block_start(line):
    stripped = line.strip()
    return (
        stripped.startswith("#")
        or stripped.startswith("|")
        or stripped.startswith("```")
        or stripped.startswith("- ")
        or stripped.startswith(">")
        or stripped.startswith("<a id=")
        or stripped.startswith("---")
    )


def build(doc, lines):
    table_count = 0
    code_count = 0
    i = 0
    while i < len(lines):
        line = lines[i].rstrip()
        stripped = line.strip()

        if not stripped:
            i += 1
            continue

        if line.startswith("# "):
            add_heading_text(doc, line[2:].strip(), 1)
            i += 1
            continue

        if line.startswith("## "):
            title = line[3:].strip()
            if title == "目录":
                add_toc(doc)
                i += 1
                while i < len(lines) and not lines[i].startswith("## "):
                    i += 1
                continue
            add_heading_text(doc, title, 2)
            i += 1
            continue

        if line.startswith("### "):
            add_heading_text(doc, line[4:].strip(), 3)
            i += 1
            continue

        if line.startswith("<a id="):
            i += 1
            continue

        if stripped.startswith("---"):
            i += 1
            continue

        if line.startswith("```"):
            code_lines = []
            i += 1
            while i < len(lines) and not lines[i].startswith("```"):
                code_lines.append(lines[i])
                i += 1
            if i < len(lines):
                i += 1
            add_code_block(doc, code_lines, content_width_cm=CONTENT_WIDTH_CM)
            add_spacer(doc)
            code_count += 1
            continue

        if line.startswith("|"):
            table_lines = []
            while i < len(lines) and lines[i].startswith("|"):
                table_lines.append(lines[i])
                i += 1
            add_md_table(doc, table_lines, content_width_cm=CONTENT_WIDTH_CM)
            add_spacer(doc)
            table_count += 1
            continue

        if line.startswith("- "):
            add_bullet(doc, line[2:].strip())
            i += 1
            continue

        if line.startswith(">"):
            add_quote(doc, line.lstrip(">").strip())
            i += 1
            continue

        paragraph_lines = [stripped]
        i += 1
        while i < len(lines) and lines[i].strip() and not is_block_start(lines[i]):
            paragraph_lines.append(lines[i].strip())
            i += 1
        add_body_paragraph(doc, " ".join(paragraph_lines))

    return table_count, code_count


def main():
    with open(SOURCE, "r", encoding="utf-8") as fp:
        lines = fp.read().splitlines()

    doc = Document()
    doc.core_properties.title = "CampusSwap 校园二手交易平台接口文档"
    doc.core_properties.author = "CampusSwap"
    doc.core_properties.subject = "CampusSwap 后端接口文档"
    doc.core_properties.comments = "由 outputs/api-doc.md 自动转换"

    section = setup_page(doc)
    setup_styles(doc)
    setup_header_footer(section)
    set_update_fields(doc)

    table_count, code_count = build(doc, lines)
    doc.save(OUTPUT)

    print("written:", OUTPUT)
    print("source tables:", table_count)
    print("source code blocks:", code_count)
    print("docx tables:", len(doc.tables))
    print("size:", os.path.getsize(OUTPUT))


if __name__ == "__main__":
    main()
