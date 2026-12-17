# -*- coding: utf-8 -*-
"""打 3 稿交付包：只收源码、配置、sql、测试脚本、截图与文档。

排除项（2 稿被指出的问题）：node_modules、dist、target、*.jar、.env、*.log、
.idea、perf 压测结果、本机临时脚本。
"""
import os
import sys
import zipfile

SRC = r"D:\finance-project"
OUT = r"C:\Users\c'g\Doubao\chats\2026-11-13\new-chat-1\3稿_陈广_finance-project.zip"
DOCX = r"C:\Users\c'g\Doubao\chats\2026-11-13\new-chat-1\家庭财务系统_修改介绍与解释2（陈广）.docx"

INCLUDE_DIRS = [
    ("finance-server/src", None),
    ("finance-web/src", None),
    ("sql", None),
    ("test", None),
]
INCLUDE_FILES = [
    "finance-server/pom.xml",
    "finance-server/Dockerfile",
    "finance-web/package.json",
    "finance-web/package-lock.json",
    "finance-web/tsconfig.json",
    "finance-web/tsconfig.node.json",
    "finance-web/vite.config.ts",
    "finance-web/index.html",
    "finance-web/env.d.ts",
    "finance-web/Dockerfile",
    "finance-web/nginx.conf",
    "docker-compose.yml",
    "README.md",
    ".env.example",
    ".gitignore",
]
SHOT_DIRS = ["验收截图/提交截图_第2次"]

EXCLUDE_SUFFIX = (".log", ".err", ".jar", ".class", ".map")
EXCLUDE_NAME = {".env", "local-data.sql", "_check.sql", "3稿_陈广_finance-project.zip"}


def walk(base):
    for root, dirs, files in os.walk(base):
        dirs[:] = [d for d in dirs if d not in ("node_modules", "dist", "target", ".idea", "__pycache__")]
        for f in files:
            if f in EXCLUDE_NAME or f.endswith(EXCLUDE_SUFFIX):
                continue
            yield os.path.join(root, f)


def main(with_docx):
    items = []
    for rel, _ in INCLUDE_DIRS:
        p = os.path.join(SRC, rel)
        if os.path.isdir(p):
            items.extend(walk(p))
    for rel in INCLUDE_FILES:
        p = os.path.join(SRC, rel)
        if os.path.isfile(p):
            items.append(p)
    for rel in SHOT_DIRS:
        p = os.path.join(SRC, rel)
        if os.path.isdir(p):
            items.extend(walk(p))
    # test 里的临时产物
    items = [i for i in items if not os.path.basename(i).startswith(("_", "build_", "dump_"))]
    if with_docx and os.path.isfile(DOCX):
        items.append(DOCX)

    total = sum(os.path.getsize(i) for i in items)
    print("待打包文件 %d 个，合计 %.1f MB" % (len(items), total / 1024 / 1024))
    if not with_docx:
        return len(items), total

    if os.path.exists(OUT):
        os.remove(OUT)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for p in items:
            if p == DOCX:
                arc = os.path.join("文档", os.path.basename(p))
            else:
                arc = os.path.relpath(p, SRC)
            z.write(p, arc)
    size = os.path.getsize(OUT)
    print("已生成 %s（%d 个文件，%.1f MB）" % (OUT, len(items), size / 1024 / 1024))
    with zipfile.ZipFile(OUT) as z:
        names = z.namelist()
    bad = [n for n in names if any(k in n for k in ("node_modules", "/target/", "/dist/", ".idea/"))
           or n.endswith((".log", ".err", ".jar")) or n.endswith("/.env")]
    print("违规条目 %d 个：%s" % (len(bad), bad[:5]))
    return len(items), size


if __name__ == "__main__":
    main(with_docx="--write" in sys.argv)
