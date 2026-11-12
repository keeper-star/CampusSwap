#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""校验工程文件：XML 可解析、YAML 可解析、关键配置存在。"""
import os
import sys
import xml.etree.ElementTree as ET

ROOT = r"d:\JAVA\JAVA-code\CampusSwap"

errors = []

# 1. XML 文件
xml_files = [
    os.path.join(ROOT, "pom.xml"),
    os.path.join(ROOT, ".idea", "misc.xml"),
    os.path.join(ROOT, ".idea", "modules.xml"),
    os.path.join(ROOT, ".idea", "compiler.xml"),
    os.path.join(ROOT, ".idea", "encodings.xml"),
    os.path.join(ROOT, ".idea", "CampusSwap.iml"),
    os.path.join(ROOT, ".idea", "runConfigurations", "CampusSwapApplication.xml"),
]
for path in xml_files:
    if not os.path.exists(path):
        errors.append(f"缺少文件 {path}")
        continue
    try:
        ET.parse(path)
    except Exception as exc:  # noqa: BLE001
        errors.append(f"XML 解析失败 {path}: {exc}")

# 2. 关键源码与配置
required = [
    os.path.join(ROOT, "src", "main", "java", "com", "campusswap", "CampusSwapApplication.java"),
    os.path.join(ROOT, "src", "main", "resources", "application.yml"),
]
for path in required:
    if not os.path.exists(path):
        errors.append(f"缺少文件 {path}")

# 3. YAML
yml = os.path.join(ROOT, "src", "main", "resources", "application.yml")
if os.path.exists(yml):
    try:
        import yaml
        with open(yml, "r", encoding="utf-8") as fp:
            cfg = yaml.safe_load(fp)
        if cfg["server"]["port"] != 8080:
            errors.append("server.port 不是 8080")
        if cfg["spring"]["datasource"]["url"].find("campus_swap") < 0:
            errors.append("数据源 URL 未指向 campus_swap")
    except ImportError:
        print("WARN: 未安装 PyYAML，跳过 YAML 解析")
    except Exception as exc:  # noqa: BLE001
        errors.append(f"YAML 解析失败: {exc}")

# 4. IDEA 配置内容
with open(os.path.join(ROOT, ".idea", "misc.xml"), "r", encoding="utf-8") as fp:
    misc = fp.read()
if "MavenProjectsManager" not in misc or "$PROJECT_DIR$/pom.xml" not in misc:
    errors.append("misc.xml 未配置 Maven 项目")
if "JDK_17" not in misc or "ms-17" not in misc:
    errors.append("misc.xml 未配置 JDK 17")

with open(os.path.join(ROOT, ".idea", "runConfigurations", "CampusSwapApplication.xml"), "r", encoding="utf-8") as fp:
    run_cfg = fp.read()
if "com.campusswap.CampusSwapApplication" not in run_cfg:
    errors.append("启动配置主类不正确")

print("checked xml:", len(xml_files))
if errors:
    print("FAIL")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("PASS: 工程文件自检通过")
