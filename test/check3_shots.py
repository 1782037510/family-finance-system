# -*- coding: utf-8 -*-
"""第 3 次检查的成果截图：只截老师关心的几个点，输出到 提交截图_第3次。

与 ui_regression.py 的区别：那个脚本是回归验证（断言 + 全部页面顺手截图），
这个脚本是交作业用的取证图，顺序和命名按提交表单的要求排，并且会：
1. 传一张票据、点开缩略图、下载比对字节，证明「上传成功 / 下载有图」；
2. 点「导出 Excel」后立刻截图，把成功提示留在画面里，并把 xlsx 存下来供打开核对；
3. 只留干净的演示数据（截图前不会造测试数据，传完的票据会删掉）。
"""
import os
import shutil
import time
from datetime import datetime

from playwright.sync_api import sync_playwright

BASE = os.environ.get("FINANCE_BASE_URL", "http://127.0.0.1:8090")
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.environ.get("FINANCE_SHOT3_DIR", os.path.join(HERE, "_shots3"))
SAMPLE = os.path.join(HERE, "票据样张.png")
USERNAME = "admin"
PASSWORD = "123456"

if os.path.isdir(OUT):
    shutil.rmtree(OUT)
os.makedirs(OUT, exist_ok=True)

log = []


def note(msg):
    print(msg)
    log.append(msg)


with sync_playwright() as p:
    browser = p.chromium.launch(channel="msedge", headless=True)
    ctx = browser.new_context(viewport={"width": 1600, "height": 900},
                              device_scale_factor=1.25, accept_downloads=True)
    page = ctx.new_page()
    page.goto(BASE + "/login", wait_until="networkidle")
    page.fill('input[placeholder="请输入账号"]', USERNAME)
    page.fill('input[placeholder="请输入密码"]', PASSWORD)
    page.locator('button:has-text("登")').first.click()
    page.wait_for_url("**/dashboard**", timeout=20000)
    time.sleep(2.5)

    page.screenshot(path=os.path.join(OUT, "1_财务看板.png"))
    note("1 看板")

    page.goto(BASE + "/bill", wait_until="networkidle")
    time.sleep(2.5)
    page.screenshot(path=os.path.join(OUT, "2_收支账单.png"))
    note("2 账单列表")

    # ---- 票据：上传 -> 缩略图预览 -> 下载 ----
    page.locator('button:has-text("票据")').first.click()
    time.sleep(1.2)
    page.set_input_files('input[type="file"]', SAMPLE)
    time.sleep(2.5)
    page.screenshot(path=os.path.join(OUT, "3_票据上传成功.png"))
    dlg = page.inner_text(".el-dialog")
    note("3 上传后弹窗含文件名: %s" % ("票据样张.png" in dlg))

    try:
        page.locator(".el-dialog .el-image__inner").first.click()
        time.sleep(1.5)
        page.screenshot(path=os.path.join(OUT, "4_票据图片可预览.png"))
        note("4 大图预览已截图")
        page.keyboard.press("Escape")
        time.sleep(0.8)
    except Exception as e:
        note("4 预览失败: %s" % e)

    dl_path = os.path.join(OUT, "_downloaded.png")
    with page.expect_download(timeout=30000) as info:
        page.locator('.el-dialog button:has-text("下载")').first.click()
    dl = info.value
    dl.save_as(dl_path)
    with open(SAMPLE, "rb") as f1, open(dl_path, "rb") as f2:
        same = f1.read() == f2.read()
    note("5 下载字节一致: %s，文件名 %s" % (same, dl.suggested_filename))

    # 删掉刚传的票据，保持演示数据干净
    page.locator('.el-dialog button:has-text("删除")').first.click()
    time.sleep(0.8)
    page.locator('.el-message-box button:has-text("确定")').click()
    time.sleep(1.8)
    page.keyboard.press("Escape")
    time.sleep(1.0)

    # ---- 导出 Excel：把成功提示截进画面 ----
    xlsx = os.path.join(OUT, "_账单明细.xlsx")
    with page.expect_download(timeout=40000) as info2:
        page.locator('button:has-text("导出 Excel")').first.click()
    info2.value.save_as(xlsx)
    time.sleep(0.6)
    page.screenshot(path=os.path.join(OUT, "5_导出Excel成功提示.png"))
    note("6 导出文件 %s 字节" % (os.path.getsize(xlsx) if os.path.exists(xlsx) else 0))

    page.goto(BASE + "/reimbursement", wait_until="networkidle")
    time.sleep(2.2)
    page.screenshot(path=os.path.join(OUT, "6_报销管理.png"))
    note("7 报销")

    page.goto(BASE + "/report", wait_until="networkidle")
    time.sleep(2.8)
    page.screenshot(path=os.path.join(OUT, "7_统计报表.png"))
    note("8 报表")

    page.goto(BASE + "/system/role", wait_until="networkidle")
    time.sleep(2.0)
    page.screenshot(path=os.path.join(OUT, "8_角色数据范围.png"))
    note("9 角色")

    page.goto(BASE + "/system/log", wait_until="networkidle")
    time.sleep(2.0)
    page.screenshot(path=os.path.join(OUT, "9_操作日志.png"))
    note("10 日志")

    browser.close()

with open(os.path.join(OUT, "_log.txt"), "w", encoding="utf-8") as f:
    f.write(datetime.now().strftime("%Y-%m-%d %H:%M:%S") + "\n" + "\n".join(log))
print("done ->", OUT)
