#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""结构自检：JSON 可解析、$ref 全部可解析、每个操作必备字段齐全。"""
import json
import os
import re

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(BASE, "outputs", "openapi.json")

with open(PATH, "r", encoding="utf-8") as fp:
    doc = json.load(fp)

errors = []
refs = []


def walk(node, path="$"):
    if isinstance(node, dict):
        if "$ref" in node:
            refs.append((node["$ref"], path))
        for k, v in node.items():
            walk(v, f"{path}.{k}")
    elif isinstance(node, list):
        for i, v in enumerate(node):
            walk(v, f"{path}[{i}]")


walk(doc)

for r, p in refs:
    if not r.startswith("#/"):
        errors.append(f"非本地引用 {r} @ {p}")
        continue
    cur = doc
    for part in r[2:].split("/"):
        part = part.replace("~1", "/").replace("~0", "~")
        if isinstance(cur, dict) and part in cur:
            cur = cur[part]
        else:
            errors.append(f"引用无法解析 {r} @ {p}")
            break

methods = {"get", "post", "put", "patch", "delete", "head", "options", "trace"}
op_count = 0
op_ids = set()
for path, item in doc["paths"].items():
    for m, o in item.items():
        if m not in methods:
            continue
        op_count += 1
        for key in ("tags", "summary", "description", "operationId", "responses"):
            if key not in o:
                errors.append(f"{m.upper()} {path} 缺少 {key}")
        if o.get("operationId") in op_ids:
            errors.append(f"operationId 重复: {o.get('operationId')}")
        op_ids.add(o.get("operationId"))
        if not o.get("responses"):
            errors.append(f"{m.upper()} {path} responses 为空")
        for code, resp in o["responses"].items():
            if "$ref" not in resp and "description" not in resp:
                errors.append(f"{m.upper()} {path} {code} 缺少 description")

if "bearerAuth" not in doc["components"].get("securitySchemes", {}):
    errors.append("缺少 bearerAuth securityScheme")
if doc["servers"][0]["url"] != "http://localhost:8080/api/v1":
    errors.append("servers URL 不正确")

print("paths:", len(doc["paths"]))
print("operations:", op_count)
print("schemas:", len(doc["components"]["schemas"]))
print("refs:", len(refs))
print("tags:", len(doc["tags"]))
if errors:
    print("FAIL")
    for e in errors:
        print(" -", e)
    raise SystemExit(1)
print("PASS: OpenAPI 结构自检通过")
