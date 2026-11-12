#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Markdown 接口文档生成工具：schema 解析、类型/示例推导、表格渲染。"""
import json


def load_doc(path):
    with open(path, "r", encoding="utf-8") as fp:
        return json.load(fp)


def ref_name(schema):
    return schema["$ref"].split("/")[-1]


def resolve(schema, schemas):
    """循环展开 $ref，直到拿到真实 schema。"""
    seen = set()
    while isinstance(schema, dict) and "$ref" in schema:
        name = ref_name(schema)
        if name in seen:
            break
        seen.add(name)
        schema = schemas.get(name, {})
    return schema


def normalize(schema, schemas):
    """把 $ref / allOf 合并成可直接读取 properties、required、enum 的 schema。"""
    if not isinstance(schema, dict):
        return {"type": "any"}
    if "$ref" in schema:
        return normalize(resolve(schema, schemas), schemas)
    if "allOf" not in schema:
        return schema

    merged = {"type": schema.get("type", "object"), "properties": {}, "required": []}
    for key in ("description", "example", "format", "nullable"):
        if key in schema:
            merged[key] = schema[key]

    for part in schema["allOf"]:
        p = normalize(part, schemas)
        if "enum" in p:
            merged["enum"] = p["enum"]
            merged["type"] = p.get("type", "string")
        for name, prop in p.get("properties", {}).items():
            merged["properties"][name] = prop
        merged["required"].extend(p.get("required", []))
        for key in ("description", "example", "format", "nullable", "items"):
            if key not in merged and key in p:
                merged[key] = p[key]

    for name, prop in schema.get("properties", {}).items():
        merged["properties"][name] = prop
    merged["required"].extend(schema.get("required", []))
    merged["required"] = list(dict.fromkeys(merged["required"]))
    if merged["properties"]:
        merged["type"] = "object"
    return merged


def type_label(schema, schemas):
    """输出适合表格展示的类型名，如 string、integer(int64)、array<CommodityVO>。"""
    if not isinstance(schema, dict):
        return "any"

    if "$ref" in schema:
        target = resolve(schema, schemas)
        if "enum" in target:
            return target.get("type", "string")
        return ref_name(schema)

    if "allOf" in schema:
        refs = [p for p in schema["allOf"] if "$ref" in p]
        inline = [p for p in schema["allOf"] if "$ref" not in p]
        if len(refs) == 1 and not inline:
            return type_label(refs[0], schemas)
        if len(refs) == 1:
            target = resolve(refs[0], schemas)
            if "enum" in target:
                return target.get("type", "string")
            return "object"
        return "object"

    t = schema.get("type")
    if t == "array":
        return "array<{}>".format(type_label(schema.get("items", {}), schemas))
    if t is None:
        if "properties" in schema:
            return "object"
        if "enum" in schema:
            return "string"
        return "any"
    if "enum" in schema:
        return t
    fmt = schema.get("format")
    if fmt and t in ("integer", "number", "string"):
        return "{}({})".format(t, fmt)
    return t


def example_for(schema, schemas, depth=0):
    """按 schema 的 example 推导一份可读示例；没有 example 时按类型生成。"""
    if depth > 8 or not isinstance(schema, dict):
        return None
    if "example" in schema:
        ex = schema["example"]
        # 分页 records 在 schema 里的示例是空数组，这里补一条元素，便于阅读
        if isinstance(ex, list) and not ex and schema.get("items"):
            item = example_for(schema["items"], schemas, depth + 1)
            return [] if item is None else [item]
        return ex
    if "$ref" in schema:
        return example_for(resolve(schema, schemas), schemas, depth + 1)
    if "allOf" in schema:
        return example_for(normalize(schema, schemas), schemas, depth + 1)

    t = schema.get("type")
    if t is None and "properties" in schema:
        t = "object"
    if t == "object" or "properties" in schema:
        return {name: example_for(prop, schemas, depth + 1) for name, prop in schema.get("properties", {}).items()}
    if t == "array":
        item = example_for(schema.get("items", {}), schemas, depth + 1)
        return [] if item is None else [item]
    if "enum" in schema:
        return schema["enum"][0] if schema["enum"] else None
    if t == "integer":
        return 0
    if t == "number":
        return 0.0
    if t == "boolean":
        return False
    if t == "string":
        fmt = schema.get("format")
        if fmt == "date-time":
            return "2026-11-11T10:00:00+08:00"
        if fmt == "binary":
            return "<binary>"
        return ""
    return None


def append_desc(desc, extra):
    desc = (desc or "").strip()
    return extra if not desc else desc + "；" + extra


def field_rows(schema, schemas, prefix="", depth=0, max_depth=3):
    """把对象 schema 展开为字段行：name/type/required/desc。数组用 [] 表示。"""
    s = normalize(schema, schemas)
    rows = []
    required = set(s.get("required", []))

    for name, prop in s.get("properties", {}).items():
        full = "{}{}".format(prefix, name)
        target = normalize(prop, schemas)
        desc = prop.get("description") or target.get("description") or ""

        enum = target.get("enum")
        if enum and "可选值" not in desc:
            desc = append_desc(desc, "可选值：" + " / ".join("`{}`".format(v) for v in enum))

        ex = prop.get("example", target.get("example"))
        if ex is not None and not isinstance(ex, (dict, list)) and "示例" not in desc:
            ex_text = ("true" if ex else "false") if isinstance(ex, bool) else str(ex)
            desc = append_desc(desc, "示例：`{}`".format(ex_text))

        if target.get("nullable") and "null" not in desc:
            desc = append_desc(desc, "可为 `null`")

        rows.append({
            "name": full,
            "type": type_label(prop, schemas),
            "required": name in required,
            "desc": desc or "—",
        })

        if target.get("properties") and depth < max_depth:
            rows.extend(field_rows(target, schemas, full + ".", depth + 1, max_depth))
        elif target.get("type") == "array":
            item = normalize(target.get("items", {}), schemas)
            if item.get("properties") and depth < max_depth:
                rows.extend(field_rows(item, schemas, full + "[].", depth + 1, max_depth))

    return rows


def cell(value):
    text = "" if value is None else str(value)
    text = text.replace("|", "\\|").replace("\n", " ").strip()
    return text or " "


def md_table(headers, rows):
    lines = [
        "| " + " | ".join(headers) + " |",
        "| " + " | ".join(["---"] * len(headers)) + " |",
    ]
    for row in rows:
        lines.append("| " + " | ".join(cell(item) for item in row) + " |")
    return "\n".join(lines)
