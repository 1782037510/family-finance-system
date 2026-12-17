# -*- coding: utf-8 -*-
"""浏览器端回归：按老师验收时会点的路径走一遍，重点验证票据上传/下载与 Excel 导出。

改动要点（对应同行意见「回归脚本可重复执行只在当前机器成立」）：
1. 入口地址、账号、样例图片都可用环境变量覆盖，不再写死 127.0.0.1:8090 与本机绝对路径；
2. 截图写到带时间戳的子目录，不再一启动就清空上次的证据；
3. 账套页改用真实路由 /accountBook，并断言该页截图与看板截图不相同（旧脚本走 /book
   被重定向到看板，两张图 MD5 一样，等于没截到账套页）；
4. 同时监听 pageerror 与 console.error，前端运行时报错不能再被忽略。
"""
import hashlib
import json
import os
import time
import urllib.request
from datetime import datetime

from playwright.sync_api import sync_playwright

BASE = os.environ.get("FINANCE_BASE_URL", "http://127.0.0.1:8090")
HERE = os.path.dirname(os.path.abspath(__file__))
OUT_ROOT = os.environ.get("FINANCE_SHOT_DIR", os.path.join(os.path.dirname(HERE), "验收截图", "ui_regression"))
OUT = os.path.join(OUT_ROOT, datetime.now().strftime("run_%Y%m%d_%H%M%S"))
SAMPLE = os.environ.get("FINANCE_SAMPLE_IMG", os.path.join(HERE, "票据样张.png"))
USERNAME = os.environ.get("FINANCE_USER", "admin")
PASSWORD = os.environ.get("FINANCE_PWD", "123456")

os.makedirs(OUT, exist_ok=True)


def md5(path):
    with open(path, "rb") as f:
        return hashlib.md5(f.read()).hexdigest()


req = urllib.request.Request(
    BASE + "/api/auth/login",
    data=json.dumps({"username": USERNAME, "password": PASSWORD}).encode(),
    headers={"Content-Type": "application/json"},
)
login = json.loads(urllib.request.urlopen(req, timeout=20).read().decode())
token = login["data"]["token"]
user = login["data"]

problems = []
console_errors = []
results = []


def ok(name, cond, detail=""):
    results.append((name, cond, detail))
    print(("PASS  " if cond else "FAIL  ") + name + ("" if cond else "  -> " + str(detail)))


with sync_playwright() as p:
    browser = p.chromium.launch(channel="msedge", headless=True)
    ctx = browser.new_context(viewport={"width": 1600, "height": 900},
                              device_scale_factor=1.25, accept_downloads=True)
    page = ctx.new_page()

    bad_responses = []
    page.on("response", lambda r: bad_responses.append((r.status, r.url)) if r.status >= 400 else None)
    page.on("pageerror", lambda e: problems.append("pageerror: " + str(e)))
    page.on("console", lambda m: console_errors.append(m.text) if m.type == "error" else None)

    page.goto(BASE + "/login", wait_until="networkidle")
    # 走真实登录表单，而不是往 localStorage 里塞 token：
    # 前端有缓存版本号（finance_cache_ver），手塞 token 会被判定为过期缓存清掉，
    # 而且这样能顺带验证登录页本身。
    page.fill('input[placeholder="请输入账号"]', USERNAME)
    page.fill('input[placeholder="请输入密码"]', PASSWORD)
    page.locator('button:has-text("登")').first.click()
    page.wait_for_url("**/dashboard**", timeout=20000)
    time.sleep(1)

    # ---------- 看板 ----------
    page.goto(BASE + "/dashboard", wait_until="networkidle")
    time.sleep(2.5)
    dash_png = os.path.join(OUT, "01_dashboard.png")
    page.screenshot(path=dash_png)
    body = page.inner_text("body")
    ok("看板渲染无乱码", ("Ã" not in body) and ("???" not in body))
    ok("看板含收入/支出/结余", all(k in body for k in ["收入", "支出", "结余"]), body[:120])

    # ---------- 账单页 + 票据 ----------
    page.goto(BASE + "/bill", wait_until="networkidle")
    time.sleep(2.5)
    page.screenshot(path=os.path.join(OUT, "02_bill.png"))

    page.locator('button:has-text("票据")').first.click()
    time.sleep(1.2)
    page.screenshot(path=os.path.join(OUT, "03_attach_empty.png"))

    page.set_input_files('input[type="file"]', SAMPLE)
    time.sleep(2.5)
    page.screenshot(path=os.path.join(OUT, "04_attach_uploaded.png"))
    dialog_text = page.inner_text(".el-dialog")
    ok("上传后弹窗出现票据样张.png", "票据样张.png" in dialog_text, dialog_text[:200])

    # 下载并与源文件比对
    dl_path = os.path.join(OUT, "download_票据样张.png")
    with page.expect_download(timeout=30000) as dl_info:
        page.locator('.el-dialog button:has-text("下载")').first.click()
    dl = dl_info.value
    dl.save_as(dl_path)
    time.sleep(0.5)
    src_size = os.path.getsize(SAMPLE)
    got_size = os.path.getsize(dl_path)
    with open(SAMPLE, "rb") as f1, open(dl_path, "rb") as f2:
        same = f1.read() == f2.read()
    ok("浏览器下载文件字节一致", src_size == got_size and same, "%s vs %s" % (src_size, got_size))
    ok("下载文件名保留中文", "票据样张" in (dl.suggested_filename or ""), dl.suggested_filename)

    rows_before = page.locator(".el-dialog .el-table__body tr").count()
    # 删除刚上传的票据，保持演示数据干净
    page.locator('.el-dialog button:has-text("删除")').first.click()
    time.sleep(0.8)
    page.locator('.el-message-box button:has-text("确定")').click()
    time.sleep(1.8)
    rows_after = page.locator(".el-dialog .el-table__body tr").count()
    ok("删除票据后列表减一", rows_after == rows_before - 1, "%s -> %s" % (rows_before, rows_after))

    page.keyboard.press("Escape")
    time.sleep(0.8)

    # ---------- 导出 Excel ----------
    exp_path = os.path.join(OUT, "导出_账单明细.xlsx")
    with page.expect_download(timeout=40000) as dl_info2:
        page.locator('button:has-text("导出 Excel")').first.click()
    exp = dl_info2.value
    exp.save_as(exp_path)
    time.sleep(0.4)
    exp_size = os.path.getsize(exp_path) if os.path.exists(exp_path) else 0
    ok("导出的 Excel 非空", exp_size > 3000, exp_size)
    if exp_size > 0:
        with open(exp_path, "rb") as f:
            head = f.read(2)
        # xlsx 是 zip（PK），如果后端把错误 JSON 存成 .xlsx，这里会立刻暴露
        ok("导出文件是真 xlsx（PK 头）", head == b"PK", head)

    # ---------- 报销 ----------
    page.goto(BASE + "/reimbursement", wait_until="networkidle")
    time.sleep(2)
    page.screenshot(path=os.path.join(OUT, "05_reimbursement.png"))
    r_body = page.inner_text("body")
    ok("报销页有数据或空态提示", ("报销" in r_body) and ("Ã" not in r_body))

    # ---------- 分类预算 ----------
    page.goto(BASE + "/category", wait_until="networkidle")
    time.sleep(2)
    page.screenshot(path=os.path.join(OUT, "06_category.png"))
    c_body = page.inner_text("body")
    ok("分类页渲染正常", ("分类" in c_body) and ("Ã" not in c_body))

    # ---------- 报表 ----------
    page.goto(BASE + "/report", wait_until="networkidle")
    time.sleep(2.5)
    page.screenshot(path=os.path.join(OUT, "07_report.png"))
    ok("报表页含趋势图与分类排行", page.locator("canvas").count() >= 1 and "分类排行" in page.inner_text("body"), page.locator("canvas").count())

    # ---------- 账套（真实路由是 /accountBook） ----------
    page.goto(BASE + "/accountBook", wait_until="networkidle")
    time.sleep(2)
    book_png = os.path.join(OUT, "08_book.png")
    page.screenshot(path=book_png)
    book_body = page.inner_text("body")
    ok("账套页确实停留在 /accountBook", page.url.rstrip("/").endswith("/accountBook"), page.url)
    ok("账套页含账套名称", "家庭账本" in book_body, book_body[:150])
    ok("账套页截图与看板截图不同", md5(book_png) != md5(dash_png), "两张图 MD5 相同，说明被重定向走了")

    # ---------- 系统管理 ----------
    for path, name in [("/system/user", "09_system_user"), ("/system/role", "10_system_role"),
                       ("/system/log", "11_system_log")]:
        page.goto(BASE + path, wait_until="networkidle")
        time.sleep(1.8)
        page.screenshot(path=os.path.join(OUT, name + ".png"))
        b = page.inner_text("body")
        ok(name + " 渲染正常", ("Ã" not in b) and len(b) > 50, b[:100])

    browser.close()

unexpected = [x for x in bad_responses if x[0] >= 500]
ok("全程无 5xx 响应", len(unexpected) == 0, unexpected[:5])
ok("无前端运行时异常", len(problems) == 0, problems[:3])
ok("无 console.error", len(console_errors) == 0, console_errors[:3])

with open(os.path.join(OUT, "_report.txt"), "w", encoding="utf-8") as f:
    f.write("浏览器回归结果 " + datetime.now().strftime("%Y-%m-%d %H:%M:%S") + "\n")
    f.write("入口: %s\n" % BASE)
    for name, cond, detail in results:
        f.write(("PASS " if cond else "FAIL ") + name + ("\n" if cond else "  -> " + str(detail) + "\n"))
    f.write("\n4xx/5xx 响应:\n")
    for s, u in bad_responses:
        f.write("%s %s\n" % (s, u))
    f.write("\nconsole.error:\n")
    for c in console_errors:
        f.write(c + "\n")

fails = [r for r in results if not r[1]]
print("\n==== 浏览器端汇总: PASS %d / FAIL %d ====" % (len(results) - len(fails), len(fails)))
print("截图目录: " + OUT)
for n, c, d in fails:
    print("  - " + n + " -> " + str(d))
