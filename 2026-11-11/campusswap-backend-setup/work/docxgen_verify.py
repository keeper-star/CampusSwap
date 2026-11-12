# -*- coding: utf-8 -*-
import re
import zipfile
from docx import Document

DOCX = r"d:\JAVA\JAVA-code\CampusSwap\2026-11-11\campusswap-backend-setup\outputs\api-doc.docx"
MD = r"d:\JAVA\JAVA-code\CampusSwap\2026-11-11\campusswap-backend-setup\outputs\api-doc.md"

doc = Document(DOCX)
paras = doc.paragraphs

styles = {}
for p in paras:
    if p.style.name in ("Heading 1", "Heading 2", "Heading 3"):
        styles[p.style.name] = styles.get(p.style.name, 0) + 1

print("headings:", styles, "total", sum(styles.values()))

# TOC field
toc = 0
page_fields = 0
with zipfile.ZipFile(DOCX) as z:
    docxml = z.read("word/document.xml").decode("utf-8")
    footer_parts = [n for n in z.namelist() if n.startswith("word/footer")]
    headers_parts = [n for n in z.namelist() if n.startswith("word/header")]
    settings = z.read("word/settings.xml").decode("utf-8") if "word/settings.xml" in z.namelist() else ""
    toc = docxml.count("TOC \\o")
    footer_text = "".join(z.read(n).decode("utf-8") for n in footer_parts)
    page_fields = footer_text.count("PAGE")
    print("TOC fields:", toc)
    print("footer parts:", footer_parts, "PAGE instr occurrences:", page_fields)
    print("updateFields:", "updateFields" in settings)

print("tables:", len(doc.tables))
text_all = "\n".join(p.text for p in paras)
for t in doc.tables:
    for row in t.rows:
        for c in row.cells:
            text_all += "\n" + c.text
print("residual '**':", text_all.count("**"))
print("residual '`':", text_all.count("`"))
print("residual '<a id=':", text_all.count("<a id="))
print("residual '|---':", text_all.count("| ---"))
print("residual '```':", text_all.count("```"))

md = open(MD, encoding="utf-8").read()
md_h = {}
for line in md.splitlines():
    m = re.match(r"^(#{1,3}) ", line)
    if m:
        md_h[len(m.group(1))] = md_h.get(len(m.group(1)), 0) + 1
print("md headings:", md_h)
