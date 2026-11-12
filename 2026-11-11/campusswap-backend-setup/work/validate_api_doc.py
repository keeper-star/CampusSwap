#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""校验生成的 Markdown：接口数量、锚点、TOC、必备块、JSON 示例、表格列数。"""
import json
import os
import re
import sys

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(BASE, "outputs", "api-doc.md")

with open(PATH, "r", encoding="utf-8") as fp:
    text = fp.read()
lines = text.splitlines()

errors = []

# 1. 接口标题与锚点
headings = re.findall(r"^### (\d+\.\d+) (.+)$", text, re.M)
anchors = re.findall(r'<a id="api-(\d+-\d+)"></a>', text)
toc_links = re.findall(r"\]\(#api-(\d+-\d+)\)", text)
modules = re.findall(r"^## ([一二三四五六七])、(.+?)（(\d+) 个）$", text, re.M)

if len(headings) != 49:
    errors.append("接口标题数量不是 49：{}".format(len(headings)))
if len(anchors) != 49:
    errors.append("api 锚点数量不是 49：{}".format(len(anchors)))
if len(toc_links) != 49:
    errors.append("TOC 链接数量不是 49：{}".format(len(toc_links)))
if len(modules) != 7:
    errors.append("模块数量不是 7：{}".format(len(modules)))
if sum(int(m[2]) for m in modules) != 49:
    errors.append("模块内接口数之和不是 49")

# 2. 每个接口必备块
sections = re.split(r'<a id="api-\d+-\d+"></a>', text)[1:]
required_blocks = ["**请求路径**", "**请求方式**", "**是否需要登录**", "路径参数：", "Query 参数：", "**返回数据**", "**响应示例**"]
for idx, section in enumerate(sections, 1):
    title = section.strip().splitlines()[0] if section.strip() else "(空)"
    for block in required_blocks:
        if block not in section:
            errors.append("第 {} 节缺少 {}：{}".format(idx, block, title))
    if "**JSON 请求体**" not in section and "**请求体（" not in section:
        errors.append("第 {} 节缺少请求体块：{}".format(idx, title))

# 3. JSON 代码块可解析
json_blocks = re.findall(r"```json\n(.*?)```", text, re.S)
for idx, block in enumerate(json_blocks, 1):
    try:
        json.loads(block)
    except Exception as exc:  # noqa: BLE001
        errors.append("第 {} 个 JSON 示例解析失败：{}".format(idx, exc))
    if "None" in block:
        errors.append("第 {} 个 JSON 示例包含 None".format(idx))

# 4. 表格列数一致性：连续表格行的管道数应一致
in_table = False
expected = None
for lineno, line in enumerate(lines, 1):
    if line.startswith("|"):
        count = line.count("|")
        if not in_table:
            in_table = True
            expected = count
        elif count != expected:
            errors.append("第 {} 行表格列数不一致：期望 {} 个管道，实际 {} 个".format(lineno, expected, count))
    else:
        in_table = False
        expected = None

# 5. 免登录接口数量
public_count = len(re.findall(r"^\*\*是否需要登录\*\*：否（游客可访问）$", text, re.M))
if public_count != 8:
    errors.append("免登录接口数量不是 8：{}".format(public_count))

print("headings:", len(headings))
print("anchors:", len(anchors))
print("toc links:", len(toc_links))
print("modules:", len(modules), [m[1] for m in modules])
print("json blocks:", len(json_blocks))
print("public ops:", public_count)

if errors:
    print("FAIL")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("PASS: Markdown 文档自检通过")
