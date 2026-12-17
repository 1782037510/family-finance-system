# -*- coding: utf-8 -*-
"""按老师给的《修改介绍与解释》版式，生成陈广家庭财务系统那一份。

做法：复制模板 → 复用模板段落做「原型」克隆，保证字号、行距、缩进一致；
表格按模板行克隆补足 20 条问题，列宽按 A4 正文宽度重排。
"""
import copy
import os
import shutil

from docx import Document
from docx.shared import Cm, Pt
from docx.oxml.ns import qn

SRC = r"C:\Users\c'g\Downloads\1稿修改介绍与解释.docx"
OUT = r"C:\Users\c'g\Doubao\chats\2026-11-13\new-chat-1\家庭财务系统_修改介绍与解释（陈广）.docx"

shutil.copyfile(SRC, OUT)
doc = Document(OUT)
body = doc.element.body


def set_text(p, text):
    """把段落文字换掉，保留第一个 run 的字体设置。"""
    if hasattr(p, "_p"):
        p = p._p
    runs = p.findall(qn('w:r'))
    if not runs:
        r = p.makeelement(qn('w:r'), {})
        t = p.makeelement(qn('w:t'), {})
        t.text = text
        r.append(t)
        p.append(r)
        return
    for extra in runs[1:]:
        p.remove(extra)
    r = runs[0]
    ts = r.findall(qn('w:t'))
    if ts:
        ts[0].text = text
        for extra in ts[1:]:
            r.remove(extra)
    else:
        t = r.makeelement(qn('w:t'), {})
        t.text = text
        r.append(t)


def para_text(p):
    return "".join(t.text or "" for t in p.iter(qn('w:t')))


paras = [p for p in body.findall(qn('w:p'))]

# 关键锚点
idx = {}
for i, p in enumerate(paras):
    txt = para_text(p).strip()
    if txt.startswith("一、修改介绍"):
        idx["s1"] = i
    elif txt.startswith("二、意见回复"):
        idx["s2"] = i
    elif txt.startswith("三、验证结论"):
        idx["s3"] = i
    elif txt.startswith("表1"):
        idx["caption"] = i

# 原型段落：正文 / 小标题 / 要点
proto_body = None
proto_item = None
for p in paras:
    txt = para_text(p).strip()
    if txt.startswith("专升本复习有三个真实痛点"):
        proto_body = p
    if txt.startswith("答疑解惑：手写 Agent Loop"):
        proto_item = p
if proto_body is None or proto_item is None:
    raise SystemExit("模板原型段落没找到")

# ---------- 标题 ----------
set_text(paras[0], "《基于SpringBoot+Vue3的家庭财务系统设计与实现》")
set_text(paras[1], "修改介绍与解释（陈广）")

# ---------- 一、修改介绍 ----------
sec1 = [
    ("h", "1. 为什么做这个项目"),
    ("b", "家庭记账的痛点很具体：月底对不上账、报销要跑纸质签字、预算超了才被发现、票据照片散在手机相册里。本系统把这几件事放进一个可自部署的系统：逐笔记账、按分类设月度预算、报销走线上审批、票据挂到单据上能预览能下载、按月出统计。目标是「换台机器也能跑起来、给老师演示时每一步都点得动」。"),
    ("h", "2. 做成了什么"),
    ("b", "系统采用 Vue 3 + TypeScript + Vite + Element Plus 前端，Spring Boot 3 + MyBatis-Plus + Sa-Token 后端，MySQL 8 存业务数据，Redis 做分布式锁与幂等，MinIO 存票据，Docker Compose 一键拉起五个容器（对外入口 8090）。核心能力："),
    ("i", "记账与预算：收入、支出按账套记账；分类可设月度预算，写入前校验剩余额度；账单支持新增、修改、作废，列表带本页合计与金额排序。"),
    ("i", "报销审批：提交、审核、撤销三段式。审核通过自动生成账单，驳回需填原因；状态为 0 待审核、1 已通过、2 已驳回、3 已撤销。"),
    ("i", "票据附件：支持 jpg、png、pdf、xlsx，单张不超过 10MB；私有桶预签名下载，弹窗内缩略图可点开看大图。"),
    ("i", "报表看板：当月收入支出结余、近 6 个月趋势、支出分类排行，均有空态提示与合计行。"),
    ("i", "系统管理：用户、角色、权限树、数据范围（仅本人、全部）、操作审计（记录修改前后快照，可按模块与时间检索）。"),
    ("i", "工程基础：11 张表、31 个权限点、7 个菜单；接口回归脚本 74 项、浏览器回归脚本 15 项，可重复执行。"),
    ("h", "3. 本次针对同行意见的重点整改"),
    ("b", "同行意见集中在并发、权限、密钥、易用性四类，共 15 条主要意见、20 条问题清单。本次逐条落地，已修改 16 条、部分修改 4 条，并对能实测的每一条都做了实测："),
    ("i", "并发：预算校验与账单落库放进同一把 Redis 锁，锁外不再插入账单。三线程同时记 400 元实测只放行 2 笔，第三笔返回 1101 超预算，落库支出 1496.50 未越过 1500 的预算线。"),
    ("i", "幂等：报销单增加数据库生成列 pending_key 与唯一索引 uk_reimb_pending，同一人同账套同分类同金额的待审单在库层被挡住，重复提交返回 1201。"),
    ("i", "越权：票据的上传、列表、预签名、下载、删除五个入口统一校验单据归属与数据范围，成员读他人票据一律 403。"),
    ("i", "密钥：配置文件改为环境变量占位，docker compose 用 ${DB_PASSWORD:?} 强制注入，仓库补 .gitignore 与 .env.example，交付包不再带明文口令。"),
    ("i", "易用性：金额统一两位小数与千分位；看板与报表卡片样式统一；趋势图补空态；票据弹窗加缩略图；用户管理改「编辑 + 更多」；日志页不再暴露链路 ID。"),
]

# ---------- 二、意见回复 ----------
sec2 = [
    ("h", "1. 关于「数据库层加原子占位兜底」"),
    ("b", "意见要求预算并发做到「加锁范围覆盖落库，数据库层加原子占位兜底」。前半句已经改：预算判断与插入账单在同一把锁内、同一事务提交，锁在事务结束之后才释放。后半句只在报销幂等上落了地——pending_key 生成列加唯一索引；预算总额是「求和不超过阈值」，唯一索引表达不了，需要在 t_bill 上加触发器，先锁分类行再做 SUM 校验。触发器和 MyBatis 的事务边界、批量导入会互相干扰，改动风险大于收益，本次没做，列入后续规划。目前的并发实测已经能拦住超额写入。"),
    ("h", "2. 关于「作废记录可查」"),
    ("b", "意见要求账单补「编辑与作废列表」。编辑已经补上（PUT /api/bill/{id}，带 bill:edit 权限、修改时排除自身金额重算预算、禁止修改报销生成的账单）。作废与修改的历史由操作审计承载：t_operate_log 存修改前后的 JSON，日志页可按模块、操作人、时间筛选，详情里能看到字段级变化。但没有单独的「作废账单」列表页，按月几十条的数据量下审计日志够用，独立列表列入后续。"),
    ("h", "3. 关于「异步未捕获异常」"),
    ("b", "全站请求经统一拦截器处理 401、403 与业务错误码；导出、上传、修改这些关键路径改成显式 catch，把后端返回的中文原因弹给用户，不再出现「导出完成但没有文件」。页面里的次要异步（例如切换账套时下拉项的懒加载）仍依赖全局拦截器，没有逐处手写 try/catch。这是覆盖率问题，不是功能缺陷，后续随页面重构一并补。"),
    ("h", "4. 关于「表格批量操作」与「无障碍」"),
    ("b", "表格已补合计行与金额排序，没有做多选批量作废：账单按月几十条，批量误操作的代价高于省下的点击。无障碍只做了基础项——图标按钮补 aria-label，窗口窄于 900px 时侧栏收起为图标、菜单折叠；键盘 Tab 全链路可达、焦点样式统一、读屏验证都没做，这部分要按 WCAG 逐项过，本次没投入，如实写在这里。"),
    ("h", "5. 关于「检查材料里的源码目录名」"),
    ("b", "老师材料里写的 2源代码/personal-affairs-manager 是早期命名，交付包现在叫 finance-project：后端 finance-server、前端 finance-web、数据库脚本在 sql/（01_schema.sql 建表、02_init_data.sql 初始化数据、03_upgrade_review.sql 本次增量整改）。启动方式是 docker compose up -d，前端 8090、后端 8080，健康检查 /api/health 返回 UP。"),
]

# ---------- 三、验证结论 ----------
sec3 = [
    ("b", "接口回归：test/regression-test.ps1 共 74 项全部通过，覆盖自审拦截、他人审核、撤销状态、票据越权四连拒、分页上限夹紧、跨域白名单。"),
    ("b", "浏览器回归：test/ui_regression.py（Playwright + Edge）共 15 项全部通过，全程无 5xx 响应、无前端运行时异常。"),
    ("b", "并发实测：三线程同抢餐饮预算，2 笔成功 1 笔被拦（1101），支出 1496.50，未越过 1500。"),
    ("b", "部署实测：docker compose 五个容器健康，/api/health 返回 UP，8090 首页 200；票据预签名可下载、缩略图可预览。"),
    ("b", "数据与打包：11 张表、31 个权限点；仓库已排除 target、dist、node_modules、.env 与运行日志，交付包不含明文口令与公网地址。"),
    ("b", "说明：本系统为课程设计作品，演示数据为虚构的家庭记账样例，票据为自制样张，仅用于学习与演示。"),
]


def clear_between(start_p, end_p):
    """删除 start 之后、end 之前的段落。"""
    node = start_p.getnext()
    while node is not None and node is not end_p:
        nxt = node.getnext()
        if node.tag == qn('w:p'):
            body.remove(node)
        node = nxt


def insert_before(anchor, kind, text):
    proto = proto_body if kind != "i" else proto_item
    new_p = copy.deepcopy(proto)
    set_text(new_p, text)
    anchor.addprevious(new_p)


p_s1 = paras[idx["s1"]]
p_s2 = paras[idx["s2"]]
p_cap = paras[idx["caption"]]
p_s3 = paras[idx["s3"]]

clear_between(p_s1, p_s2)
for kind, text in sec1:
    insert_before(p_s2, kind, text)

clear_between(p_s2, p_cap)
for kind, text in sec2:
    insert_before(p_cap, kind, text)

# 第三节在表格之后，锚点是 p_s3，删到正文末尾（保留 sectPr 不在 body 循环里）
node = p_s3.getnext()
while node is not None:
    nxt = node.getnext()
    if node.tag == qn('w:p'):
        body.remove(node)
    node = nxt
for kind, text in sec3:
    insert_before(body.find(qn('w:sectPr')), kind, text)

# ---------- 表1 修复清单 ----------
rows = [
    ("高-1", "已修改", "报销可自审自批", "审核接口比对申请人，相同则返回 403「不能审核自己提交的报销单」；前端隐藏审核按钮、显示「待他人审核」。回归实测通过。"),
    ("高-2", "已修改", "预算校验存在并发漏洞", "预算判断与账单插入放进同一把 Redis 锁，事务提交后才释放。三线程各 400 元实测：2 笔成功、1 笔 1101，支出 1496.50 ≤ 1500。库层触发器见意见回复第 1 条。"),
    ("高-3", "已修改", "附件可越权访问", "上传、列表、预签名、下载、删除统一校验单据归属与数据范围；成员访问他人票据四项均返回 403，实测通过。"),
    ("高-4", "已修改", "撤销状态与删除标记矛盾", "撤销由「置删除标记」改为 status=3「已撤销」并 version+1，记录保留可查；前端筛选、标签、按钮同步。"),
    ("高-5", "已修改", "口令与密钥明文入库", "dev/prod 配置改 ${DB_USER}、${DB_PASSWORD}、${MINIO_SECRET_KEY} 占位；compose 用 :? 强制注入；补 .gitignore 与 .env.example。"),
    ("高-6", "已修改", "导出静默截断 5000 条", "导出固定取 5001 条做判断，超限直接报「本次导出超过 5000 条，请缩小时间范围或按账套分批导出」，不再静默截断。"),
    ("高-7", "已修改", "跨域全开放且带凭证", "改为 app.cors.allowed-origins 白名单（默认 localhost 与 127.0.0.1 的 5173、8090），非法来源响应无放行头，实测通过。"),
    ("中-8", "已修改", "报销幂等缺唯一约束", "新增生成列 pending_key（status=0 且有值时拼接人、账套、分类、金额）与唯一索引 uk_reimb_pending，重复提交返回 1201。"),
    ("中-9", "部分修改", "账单缺修改与作废记录", "已补 PUT /api/bill/{id}：bill:edit 权限、预算重算排除自身金额、禁止修改报销生成的账单；作废与修改历史由审计日志承载，独立「作废列表」未做。"),
    ("中-10", "已修改", "导出文件名被前端丢弃", "从 Content-Disposition 解析文件名（含 filename*=UTF-8''），错误响应识别为 JSON 并抛中文提示，不再把错误存成打不开的 xlsx。"),
    ("中-11", "已修改", "时区取月错误", "新增 localMonth() 按本地时区取 YYYY-MM，看板与报表统一替换，不再用国际标准时间。"),
    ("中-12", "已修改", "请求竞态无序号保护", "去掉 onMounted 里重复的汇总请求，watch([账套, 月份]) 作为唯一入口，summarySeq 序号丢弃过期响应。"),
    ("中-13", "已修改", "数据范围选项无实际语义", "精简为「仅本人 / 全部」两档，历史 dataScope=2 归并为全部；后端 dataScope 实际参与票据归属判断。"),
    ("中-14", "已修改", "上传类型校验可绕过", "增加文件头校验（JPEG/PNG、%PDF、ZIP/OLE），并按真实字节写回 contentType；伪装文件返回 1301。"),
    ("中-15", "部分修改", "多处异步未捕获异常", "统一拦截器处理 401/403 与业务码；导出、上传、修改改为显式 catch 并提示真实原因；页面次要异步仍依赖全局拦截器。"),
    ("低-16", "已修改", "菜单未按排序字段输出", "菜单树构建改 LinkedHashMap，roots 与 children 均按 sort、id 排序，菜单顺序固定。"),
    ("低-17", "已修改", "日志页暴露研发字段", "列表去掉链路 ID 与原始 JSON；详情页把 traceId、修改前后 JSON 收进「技术详情」折叠面板；新增变更快照列。"),
    ("低-18", "已修改", "金额格式三种写法", "新增 formatMoney 与 yuan 两个格式化函数，全站金额统一两位小数与千分位。"),
    ("低-19", "部分修改", "无合计行、无排序、无批量", "账单加本页合计行与金额排序；报表分类排行加金额与占比合计；多选批量作废未做。"),
    ("低-20", "部分修改", "无障碍与响应式缺失", "图标按钮补 aria-label；窄于 900px 侧栏收起、菜单折叠；键盘全链路可达与焦点样式未做。"),
]

table = doc.tables[0]
# 补足行数：目标是 1 表头 + 20 条
while len(table.rows) < len(rows) + 1:
    new_tr = copy.deepcopy(table.rows[-1]._tr)
    table._tbl.append(new_tr)

widths = [Cm(1.7), Cm(1.9), Cm(4.2), Cm(9.2)]
for ci, w in enumerate(widths):
    table.columns[ci].width = w

for ri, data in enumerate(rows, start=1):
    row = table.rows[ri]
    for ci, value in enumerate(data):
        cell = row.cells[ci]
        cell.width = widths[ci]
        p = cell.paragraphs[0]
        set_text(p, value)
        # 表格内统一 9 磅，避免长文本把行撑得太高
        for r in p.runs:
            r.font.size = Pt(9)
        for extra in cell.paragraphs[1:]:
            extra._element.getparent().remove(extra._element)

# 表头字号对齐正文
for cell in table.rows[0].cells:
    for p in cell.paragraphs:
        for r in p.runs:
            r.font.size = Pt(9)

doc.save(OUT)
print("已生成：%s（%d 字节）" % (OUT, os.path.getsize(OUT)))