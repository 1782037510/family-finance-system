# -*- coding: utf-8 -*-
"""把 docx 的段落与表格按顺序打印出来，便于核对老师的意见表。"""
import sys
from docx import Document
from docx.table import Table
from docx.text.paragraph import Paragraph


def iter_block_items(parent):
    from docx.oxml.ns import qn
    body = parent.element.body
    for child in body.iterchildren():
        if child.tag == qn('w:p'):
            yield Paragraph(child, parent)
        elif child.tag == qn('w:tbl'):
            yield Table(child, parent)


path = sys.argv[1]
doc = Document(path)
for block in iter_block_items(doc):
    if isinstance(block, Paragraph):
        t = block.text.strip()
        if t:
            print("[P:%s] %s" % (block.style.name, t))
    else:
        print("[TABLE] rows=%d cols=%d" % (len(block.rows), len(block.columns)))
        for r in block.rows:
            print("   | " + " | ".join(c.text.strip().replace("\n", " / ") for c in r.cells))
