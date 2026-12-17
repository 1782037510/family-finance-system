# -*- coding: utf-8 -*-
"""并发审核预算验证：验「预算锁在事务提交后才释放」。

场景：分类预算 500 元，同一分类同一月份有 3 张待审核报销单（400.01 / 400.02 / 400.03），
由财务账号**同时**审核通过。若锁在 service 的 finally 里提前释放，两个审核事务会各自
读到旧支出、双双通过，最终支出突破预算；锁挂到事务完成后，只有第一张能过。

用法：
    python concurrency_audit.py            # 默认 http://127.0.0.1:8090
    FINANCE_BASE_URL=http://... python ...
"""
import json
import os
import threading
import urllib.request
from datetime import datetime

BASE = os.environ.get("FINANCE_BASE_URL", "http://127.0.0.1:8090")
BOOK_ID = int(os.environ.get("FINANCE_BOOK_ID", "1"))
MONTH = datetime.now().strftime("%Y-%m")
BUDGET = 500.0
AMOUNTS = [400.01, 400.02, 400.03]


def api(method, path, token=None, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("satoken", token)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        try:
            return json.loads(e.read().decode())
        except Exception:
            return {"code": e.code, "msg": str(e)}


def login(user, pwd="123456"):
    return api("POST", "/api/auth/login", None, {"username": user, "password": pwd})["data"]["token"]


admin = login("admin")
finance = login("qa_finance")
member = login("qa_member")

# 1) 建一个专用分类，预算 500，避免污染演示分类
cat = api("POST", "/api/category", admin, {
    "bookId": BOOK_ID, "categoryName": "并发审核验证", "type": 2, "budgetAmount": BUDGET
})
if cat.get("code") != 200:
    raise SystemExit("建分类失败: %s" % cat)
cat_id = cat["data"]
print("分类 id=%s 预算=%s" % (cat_id, BUDGET))

# 2) 成员提交 3 张待审核报销单（金额不同，绕开「同额待审核」唯一键）
reimb_ids = []
for amt in AMOUNTS:
    r = api("POST", "/api/reimbursement", member, {
        "bookId": BOOK_ID, "categoryId": cat_id, "amount": amt, "reason": "并发审核验证"
    })
    if r.get("code") != 200:
        raise SystemExit("提交报销失败: %s" % r)
    reimb_ids.append(r["data"]["id"])
print("待审核单据: %s" % reimb_ids)

# 3) 三个审核请求同时发出
results = {}


def audit(rid):
    results[rid] = api("POST", "/api/reimbursement/%s/audit" % rid, finance, {"pass": True})


threads = [threading.Thread(target=audit, args=(rid,)) for rid in reimb_ids]
for t in threads:
    t.start()
for t in threads:
    t.join()

passed = [rid for rid, r in results.items() if r.get("code") == 200]
failed = {rid: r.get("msg") for rid, r in results.items() if r.get("code") != 200}
print("审核通过: %s" % passed)
print("被拒: %s" % failed)

# 4) 核对该分类本月实际支出
summary = api("GET", "/api/bill/summary?bookId=%s&month=%s" % (BOOK_ID, MONTH), admin)["data"]
used = sum(c["amount"] for c in summary["categoryStats"] if c["id"] == cat_id) \
    if "id" in (summary["categoryStats"][0] if summary["categoryStats"] else {}) else None
if used is None:
    # 汇总 VO 里只有 name/amount，用名称匹配
    used = next((c["amount"] for c in summary["categoryStats"] if c["name"] == "并发审核验证"), 0)
print("分类本月支出 = %s（预算 %s）" % (used, BUDGET))

ok = len(passed) == 1 and float(used) <= BUDGET + 0.001
print("结论: %s  —— 通过 %d 张，支出 %s %s 预算 %s"
      % ("PASS" if ok else "FAIL", len(passed), used, "<=" if float(used) <= BUDGET else ">", BUDGET))

# 5) 清理：作废生成的账单、撤销未审单据、删除分类
bill_page = api("GET", "/api/bill/page?bookId=%s&categoryId=%s&pageNum=1&pageSize=50" % (BOOK_ID, cat_id), admin)["data"]
for row in bill_page["records"]:
    api("DELETE", "/api/bill/%s" % row["id"], admin)
for rid in reimb_ids:
    api("POST", "/api/reimbursement/%s/cancel" % rid, member)
api("DELETE", "/api/category/%s" % cat_id, admin)
print("已清理验证数据")
raise SystemExit(0 if ok else 1)
