#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""用 sqlglot 以 MySQL 方言解析 DDL，确认语句可被解析。"""
import os
import re
import sqlglot

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(BASE, "outputs", "schema.sql")

with open(PATH, "r", encoding="utf-8") as fp:
    sql = fp.read()

try:
    statements = sqlglot.parse(sql, read="mysql")
except Exception as exc:  # noqa: BLE001
    print("PARSE FAIL:", exc)
    raise SystemExit(1)

tables = re.findall(r"CREATE TABLE IF NOT EXISTS `([^`]+)`", sql)
inserts = re.findall(r"INSERT IGNORE INTO `category`", sql)
seed_rows = re.findall(r"^\s*\(\d+,\s*'", sql, re.M)

print("parsed statements:", len(statements))
print("tables:", len(tables), "->", ", ".join(tables))
print("seed INSERT blocks:", len(inserts))
print("seed rows:", len(seed_rows))
print("has logical delete:", sql.count("`deleted`") >= 14 * 1)
required = ["user", "category", "item", "item_image", "trade_order", "conversation",
            "message", "review", "report", "favorite", "admin_log", "sensitive_word",
            "notification", "email_verification"]
missing = [t for t in required if t not in tables]
if missing:
    print("MISSING TABLES:", missing)
    raise SystemExit(1)
print("PASS: MySQL 方言解析通过，14 张表齐全")
