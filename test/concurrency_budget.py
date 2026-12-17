# -*- coding: utf-8 -*-
"""并发验证：预算锁是否真的锁住了写入。

场景：餐饮分类预算 1500，本月已用 386.50，剩余 1113.50。
同时发起 3 笔 400 元的支出（合计 1200 > 剩余），正确行为是最多 2 笔成功。
若锁没覆盖落库，3 笔都会成功、预算被击穿。
"""
import json
import threading
import urllib.request

BASE = "http://127.0.0.1:8080"


def post(path, body, token=None, method="POST"):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("satoken", token)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        return {"code": e.code, "msg": e.read().decode()[:200]}


login = post("/api/auth/login", {"username": "admin", "password": "123456"})
token = login["data"]["token"]

before = json.loads(
    urllib.request.urlopen(
        urllib.request.Request(
            BASE + "/api/bill/summary?bookId=1&month=2026-12", headers={"satoken": token}
        )
    ).read().decode()
)["data"]
print("并发前：收入 %s 支出 %s" % (before["income"], before["expense"]))

results = []
lock = threading.Lock()


def worker(i):
    r = post(
        "/api/bill",
        {
            "bookId": 1,
            "categoryId": 2,
            "amount": 400,
            "type": 2,
            "payType": "微信",
            "remark": "并发预算验证-%d" % i,
            "billTime": "2026-12-14T10:00:0%d" % i,
        },
        token,
    )
    with lock:
        results.append((i, r.get("code"), r.get("msg")))


threads = [threading.Thread(target=worker, args=(i,)) for i in range(1, 4)]
for t in threads:
    t.start()
for t in threads:
    t.join()

for i, code, msg in sorted(results):
    print("请求 %d -> code=%s %s" % (i, code, msg))

ok = [r for r in results if r[1] == 200]
print("成功 %d 笔，被拦 %d 笔" % (len(ok), len(results) - len(ok)))

after = json.loads(
    urllib.request.urlopen(
        urllib.request.Request(
            BASE + "/api/bill/summary?bookId=1&month=2026-12", headers={"satoken": token}
        )
    ).read().decode()
)["data"]
print("并发后：支出 %s（餐饮 386.50 + 成功笔数 x 400，应 ≤ 1500 预算）" % after["expense"])

# 清理本次验证数据
page = json.loads(
    urllib.request.urlopen(
        urllib.request.Request(
            BASE + "/api/bill/page?pageNum=1&pageSize=50", headers={"satoken": token}
        )
    ).read().decode()
)["data"]
for row in page.get("records", []):
    if str(row.get("remark", "")).startswith("并发预算验证"):
        post("/api/bill/%s" % row["id"], None, token, method="DELETE")
        print("已作废清理：%s %s" % (row["id"], row["remark"]))