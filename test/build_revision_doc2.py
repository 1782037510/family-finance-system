# -*- coding: utf-8 -*-
"""生成《家庭财务系统 修改介绍与解释2（陈广）》Word 文档。

沿用 1 稿模板（老师给的《1稿修改介绍与解释.docx》）的样式：清空正文但保留
标题/正文/表格样式，再按 3 稿的实际整改内容重写。
"""
import os

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Pt

# 模板：沿用 1 稿成品的样式（其样式本身克隆自老师给的《1稿修改介绍与解释.docx》）
TEMPLATE = r"C:\Users\c'g\Doubao\chats\2026-11-13\new-chat-1\家庭财务系统_修改介绍与解释（陈广）.docx"
OUT = r"C:\Users\c'g\Doubao\chats\2026-11-13\new-chat-1\家庭财务系统_修改介绍与解释2（陈广）.docx"


def clear_body(doc):
    body = doc.element.body
    for child in list(body):
        if child.tag == qn('w:sectPr'):
            continue
        body.remove(child)


def set_cn_font(run, size=None, bold=None):
    run.font.name = "微软雅黑"
    run._element.rPr.rFonts.set(qn('w:eastAsia'), "微软雅黑")
    if size:
        run.font.size = Pt(size)
    if bold is not None:
        run.bold = bold


def add_heading(doc, text, level=1):
    p = doc.add_heading(level=level)
    p.alignment = WD_ALIGN_PARAGRAPH.LEFT
    run = p.add_run(text)
    set_cn_font(run, size=16 if level == 1 else 13, bold=True)
    return p


def add_para(doc, text, bold=False, indent=True, size=10.5):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(6)
    p.paragraph_format.line_spacing = 1.4
    if indent:
        p.paragraph_format.first_line_indent = Pt(21)
    run = p.add_run(text)
    set_cn_font(run, size=size, bold=bold)
    return p


_ITEM_NO = [0]


def add_item(doc, text, ordered=False, size=10.5):
    # 模板里没有 List Bullet / List Number 样式，手动做项目符号与编号
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.line_spacing = 1.35
    p.paragraph_format.left_indent = Pt(21)
    p.paragraph_format.first_line_indent = Pt(-12)
    if ordered:
        _ITEM_NO[0] += 1
        prefix = "%d. " % _ITEM_NO[0]
    else:
        prefix = "· "
    run = p.add_run(prefix + text)
    set_cn_font(run, size=size)
    return p


def add_table(doc, header, rows, widths=None):
    t = doc.add_table(rows=1, cols=len(header))
    try:
        t.style = 'Table Grid'
    except KeyError:
        pass
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    hdr = t.rows[0].cells
    for i, h in enumerate(header):
        hdr[i].text = ""
        run = hdr[i].paragraphs[0].add_run(h)
        set_cn_font(run, size=9, bold=True)
    for row in rows:
        cells = t.add_row().cells
        for i, v in enumerate(row):
            cells[i].text = ""
            run = cells[i].paragraphs[0].add_run(str(v))
            set_cn_font(run, size=9)
    doc.add_paragraph()
    return t


doc = Document(TEMPLATE)
clear_body(doc)

# ---------------- 标题 ----------------
title = doc.add_paragraph()
title.alignment = WD_ALIGN_PARAGRAPH.CENTER
r = title.add_run("家庭财务系统 修改介绍与解释（3 稿）")
set_cn_font(r, size=18, bold=True)

sub = doc.add_paragraph()
sub.alignment = WD_ALIGN_PARAGRAPH.CENTER
r = sub.add_run("《基于 SpringBoot + Vue3 的家庭财务系统设计与实现》\n软件技术教研室 · 陈广（27 届）")
set_cn_font(r, size=10.5)

# ---------------- 一 ----------------
add_heading(doc, "一、本轮修改概况")
add_para(doc, "3 稿针对《同行检查意见与建议2》的 19 条意见（建议答辩前处理 4 条、可以完善 5 条、表述与细节 6 条）"
              "以及附表 1 的 15 行问题清单、附表 2 的 23 条声明核对表，逐条处理。"
              "处理原则是：能被代码和实测证明的就改到底；改不动的、属于设计取舍的，写进《已知限制与后续规划》，"
              "不再用“已完成”去覆盖“部分实现”。")
add_para(doc, "本轮实际改动 24 处：后端 11 处（预算锁时机与当前读、审计旧值上下文、撤销权限口径、重置密码清锁、"
              "分类列表权限、附件 zip 魔数、预签名中文文件名、导出禁缓存、actuator 收敛、数据范围归一化、弱默认口令清除），"
              "前端 8 处（blob 统一判定与去重提示、票据下载错误识别、导出复用、金额千分位 3 处、上传提示补 xls、"
              "报表跨月与请求序号、分类页月份复用、登录页去预填），工程与脚本 5 处（03 幂等化、compose 只挂 01/02、"
              "回归脚本参数化与真造数、浏览器脚本修账套路由、清理过程文件与 72MB 日志）。")
add_para(doc, "交付包重打：只收源码、配置、sql、测试脚本、截图与本说明，共 150 个文件、约 5MB；"
              "2 稿为 16,450 个条目、约 249MB。已排除 node_modules（15,928 个）、target、dist、两份 96.5MB 的 jar、"
              "27 个 .log/.err、.idea、perf 压测结果与 .env。", bold=True)

# ---------------- 二 ----------------
add_heading(doc, "二、意见逐条整改（对应附表 1 的 15 行问题清单）")
add_para(doc, "下表左三列沿用检查意见的原始描述，第四列是本轮的实际处理与验证方式；"
              "状态只有三种：已修改（代码/脚本已变并有实测）、已改正表述（能力不变，文档写实）、列入已知限制。")

rows = [
    ("高", "交付包含 node_modules/target/dist/.env/日志/.idea/perf，与“已排除、不含明文口令”不符",
     "重打 3 稿 zip：150 个文件约 5MB，只含 finance-server/src、finance-web/src、sql、test、验收截图与本文档；"
     "删除根目录 27 个日志（含 72MB 的 backend-run.log）、perf、.idea 与 .env 不入包；"
     "application-docker.yml 去掉 DB_PASSWORD=123456、MINIO_ACCESS_KEY/SECRET_KEY=minioadmin 三处弱默认，改为 ${DB_PASSWORD} 直取；"
     "登录页删除 admin/123456 预填，提示改为按 VITE_DEMO_TIP 条件显示“演示环境”",
     "已修改"),
    ("高", "全新库 initdb：01 与 03 重复加列报 1060；local-data.sql（旧结构）覆盖后无 pending_key/唯一索引，且带 perf1..perf40",
     "03_upgrade_review.sql 全部改为幂等：先查 information_schema.COLUMNS / STATISTICS，再用 PREPARE 执行，重复跑不报错；"
     "docker-compose 只挂 01_schema.sql 与 02_init_data.sql 两个文件，local-data.sql、_check.sql 不再进 initdb；"
     "README 写明“全新库=01+02，03 只给已有库升级，local-data 仅本地演示”；02 里财务角色数据范围改为 3；"
     "README 给出清理 perf 账号的 SQL。实测：新建临时库跑 01+02+03 输出 FIRST_OK，再跑一遍 03 输出 SECOND_OK，11 张表齐全",
     "已修改"),
    ("高", "“锁在事务结束后释放”在审核路径不成立；“实测 1496.50”与脚本场景 1186.50 不符",
     "先复现再修：写 test/concurrency_audit.py（预算 500，3 张 400.01/400.02/400.03 同时审核），"
     "修复前 3 张全部通过、该分类支出 1200.06，突破预算——与意见判断一致。定位到两个原因："
     "①锁在 doCreate 的 finally 里释放，早于 audit() 的事务提交；②MySQL 默认 REPEATABLE READ，"
     "审核事务开头的普通查询已定死快照，后一个请求即使等到锁也读不到前一笔。"
     "修复：解锁挂到 afterCompletion；预算统计改 FOR UPDATE 当前读；改单时新旧两个额度格子一起加锁并按字符串排序。"
     "修复后同一脚本只通过 1 张、支出 400.01，后两张返回“已用 400.01 元，本次 400.02 元，超出预算”。"
     "数字口径见第五节",
     "已修改"),
    ("高", "审计只有请求入参与异常文本，无前后快照、作废只记 id；traceId 仍在折叠面板，“不再暴露链路 ID”说满",
     "新增 OperateLogContext（线程内传递旧值），修改账单、作废账单、审核报销、撤销报销在改动前把旧值放进去，"
     "切面取走写 before_data，方法结束清理。实测：修改账单日志 before_data={\"amount\":9.99,...}、"
     "after_data=[{\"amount\":19.99,...}]；作废日志 before_data 为完整旧值（含单据号、分类、金额、时间）。"
     "traceId 仍在“技术详情（研发排障用）”折叠面板内（默认收起），已改成如实表述并列入已知限制",
     "已修改"),
    ("中", "数据范围两档只在展示层：schema 注释、DTO、种子数据仍含 2，无迁移",
     "01_schema.sql 的 data_scope 注释改为“1 仅本人 3 全部账套（2 为历史值）”；02_init_data.sql 财务角色改 3；"
     "RoleSaveDTO 注释同步；SystemServiceImpl 增加 normalizeDataScope，写入 2 时归一为 3；"
     "03 增加 UPDATE t_role SET data_scope=3 WHERE data_scope=2。实测演示库三角色为 3/3/1",
     "已修改"),
    ("中", "重置密码未清 lock_until（MP 默认 NOT_NULL）",
     "resetPassword 改为 LambdaUpdateWrapper 显式 set(User::getLockUntil, null)。"
     "实测：把 qa_member 的 lock_until 设为 15 分钟后、失败次数 5，调用重置接口后 lock_until 为 NULL、失败次数 0",
     "已修改"),
    ("中", "票据下载把业务错误 JSON 存成文件；导出 403 英文提示且双重弹错；撤销权限前后端口径不同",
     "api/request.ts 抽出 ensureBlob（JSON 内容体→抛中文错误并提示）、saveBlob、readBlobError、toastError/isNotified；"
     "attachment.ts 下载与 bill.ts 导出都改用它；拦截器给已提示的错误打标记，页面 catch 不再重复弹；"
     "403 且响应是 blob 时先读文件流里的 msg，读不到才用“没有操作权限，请联系管理员”；"
     "后端 export 增加 Cache-Control: no-store；撤销口径统一为“仅本人”，管理员改用驳回。"
     "实测：请求不存在的附件返回 HTTP 200 + {\"code\":404,\"msg\":\"附件不存在或已删除\"}，前端识别为错误、不再落盘",
     "已修改"),
    ("中", "回归脚本硬编码路径/端口/日期、遗留数据、导出超限假用例；浏览器回归未覆盖账套页",
     "regression-test.ps1 改用 $PSScriptRoot 定位、接口地址/账号/口令可用环境变量覆盖；"
     "把“14.3 导出超限”改名为分页夹紧，另加 14.3b：直连数据库真造 5100 行再导出，断言返回“超过 5000 条”且响应 <4KB、不产生空文件，"
     "跑完自动清理（需显式 FINANCE_STRESS_EXPORT=1）；ui_regression.py 的 /book 改 /accountBook，"
     "断言停留在该路由、页面含账套名、截图与看板 MD5 不同，并新增 console.error 监听；"
     "截图改为按时间戳建子目录，不再清空历史证据；并发脚本新增 concurrency_audit.py 并明确其清理边界",
     "已修改"),
    ("中", "“返回 403/404/400”多为 HTTP 200 业务码；CategoryController /list 无权限与归属校验",
     "README 与本文档统一写“业务码（HTTP 200）”，只有未登录 401、权限点不足 403、路径不存在 404、参数校验失败 400 用 HTTP 状态；"
     "CategoryController /list 补 @SaCheckPermission({menu:bill, menu:category}, OR)，保证记账与报销页面的分类下拉不受影响",
     "已修改"),
    ("低", "金额 3 处 toFixed(2) 无千分位；上传提示漏 xls",
     "bill/index.vue、reimbursement/index.vue、dashboard/index.vue 三处全部改走 formatMoney/yuan；"
     "票据上传校验提示与底部说明都补上 xls（后端本就接收 xls）",
     "已修改"),
    ("低", "报表未同步看板修复（跨月、无序号、无 catch）；分类页重复 currentMonth",
     "report/index.vue 的 currentMonth 改为 ref，每次加载用 localMonth() 刷新；loadAll 增加请求序号，旧请求结果丢弃；"
     "补 catch 并走 toastError；category/index.vue 删除自写的 currentMonth，改用 utils/format 的 localMonth",
     "已修改"),
    ("低", "无障碍表述与代码不符：仅布局 3 处 aria-label",
     "未补全站图标按钮的 aria-label（工作量大、收益低），按意见把表述改成“布局地标补了 aria-label、窄屏侧栏收起，"
     "图标按钮与键盘全链路无障碍未做”，并写进已知限制",
     "已改正表述"),
    ("低", "zip 魔数只判 PK、孤儿对象、presign 原始文件名、死表 t_idempotent、任意 DuplicateKeyException、update 只锁新键、no-store、actuator/8080",
     "已改：zip 魔数要求 PK\\x03\\x04 且含 [Content_Types].xml；PresignUrlBuilder 按 RFC 5987 输出 ASCII 兜底名 + filename*=UTF-8''；"
     "update 的新旧额度格子都加锁；导出加 no-store；actuator 只暴露 health 且关闭 show-details。"
     "未改：孤儿对象清理、t_idempotent 死表、DuplicateKeyException 精确区分，均列入已知限制",
     "部分修改"),
    ("低", "措辞大于实现：看板“均有空态与合计行”、预签名下载、TreeMap 注释",
     "三处按实际写：空态只有趋势图有、合计行只在报表分类排行；下载走带 token 的后端中转，预签名用于缩略图与看图；"
     "菜单树实际是 LinkedHashMap + 排序。1 稿文档里的对应句子已在本轮全部改准",
     "已改正表述"),
    ("低", "test/ 与 验收截图/ 残留过程文件、本机路径脚本、8088 旧图",
     "删除 test 下的 login.json、bill.json、dbg.py、shot_submit.py、_dl_check.png、票据样张_旧占位图.png、"
     "_同行意见_还原.txt 与硬编码本机路径的旧文档脚本；根目录日志全部删除；截图目录只保留第 2 次提交截图与最新一轮回归结果",
     "已修改"),
]
add_table(doc, ["级别", "问题（摘要）", "3 稿处理与验证", "状态"], rows)

# ---------------- 三 ----------------
add_heading(doc, "三、《修改介绍与解释1》余留声明的核对结果（对应附表 2 的 D1–D23）")
add_para(doc, "检查意见指出 1 稿有 8 条声明与实现不符或表述过满（D4、D5、D9、D12、D14、D15、D16、D23）。"
              "3 稿的处理是：能用代码补上的补上（D5、D9、D15、D16），属于事实变更的改准（D4、D12、D14、D23），"
              "其余 15 条经复核成立，保持原表述。")

d_rows = [
    ("D1", "报销状态 0/1/2/3、通过生成账单、驳回需填原因", "成立", "01_schema.sql 状态注释；audit 状态机条件更新"),
    ("D2", "账单增改废、列表合计与金额排序", "成立", "BillServiceImpl.update；bill/index.vue 合计行"),
    ("D3", "票据 jpg/png/pdf/xlsx ≤10MB、预签名、缩略图看大图", "已改准", "后端另收 xls；下载走后端中转 blob，预签名用于缩略图与看图"),
    ("D4", "看板与报表“均有空态提示与合计行”", "已改准", "空态仅趋势图有；合计行仅报表分类排行有"),
    ("D5", "审计“记录修改前后快照”", "已修复", "新增 OperateLogContext，修改/作废/审核/撤销写入真实旧值（实测 before_data 含旧金额）"),
    ("D6", "数据范围两档、历史 2 归并为全部", "已补迁移", "02 改 3；DTO 注释同步；写入 2 归一为 3；03 有 UPDATE 2→3"),
    ("D7", "11 张表、31 个权限点、7 个菜单", "成立", "01/02 与菜单构建一致；t_idempotent 为无引用死表，已列已知限制"),
    ("D8", "接口回归 74 项、浏览器 15 项、可重复执行", "已增强", "本轮实测接口 77 项 PASS（默认 75 项 + 造数用例 2 项）、浏览器 20 项 PASS（新增账套页与 console 断言）；脚本已参数化"),
    ("D9", "三线程 400×3 放行 2 笔、落库 1496.50", "已改准", "2 稿数字与脚本场景不符；3 稿改用可复现的并发审核场景（预算 500、3×400），修复后只过 1 张、支出 400.01"),
    ("D10", "幂等：生成列 + 唯一索引，重复提交 1201", "成立并加固", "01 有定义；03 幂等化后不再与 01 冲突；initdb 不再执行旧结构 dump"),
    ("D11", "票据五入口归属校验、成员读他人 403", "成立", "返回 HTTP 200 + 业务码 403（口径已在文档写清）"),
    ("D12", "交付包不含明文口令、已排除 target/dist/node_modules/.env/日志", "已修复", "3 稿 zip 150 文件约 5MB，无 node_modules/target/dist/jar/.env/日志；配置无弱默认；登录页无预填"),
    ("D13", "金额统一两位小数与千分位", "已修复", "三处遗留 toFixed 全部改 formatMoney"),
    ("D14", "日志页不再暴露链路 ID", "已改准", "列表不展示；traceId 收在“技术详情（研发排障用）”折叠面板，默认收起"),
    ("D15", "预算判断与插入同锁内、锁在事务结束后释放", "已修复", "解锁改到 afterCompletion；预算统计改 FOR UPDATE；并发审核实测通过"),
    ("D16", "作废/修改历史由审计承载、详情可看字段级变化", "已修复", "作废、审核、撤销均写旧值；修改记录完整旧实体"),
    ("D17", "关键路径显式 catch，次要依赖拦截器", "已修复", "票据下载、导出、报表加载均 catch；拦截器与页面提示去重"),
    ("D18", "图标按钮补 aria-label、900px 侧栏收起", "部分", "900px 断点成立；仅布局 3 处 aria-label，图标按钮未补（已知限制）"),
    ("D19", "交付包结构 finance-server/finance-web/sql（01/02/03）", "成立并修正", "initdb 只跑 01+02；03 为幂等升级；local-data 移出 initdb 且不入包"),
    ("D20", "文件头魔数校验、按真实字节写 contentType、伪装返回 1301", "成立并加固", "zip 判定改为 PK\\x03\\x04 + [Content_Types].xml"),
    ("D21", "导出 5001 条判断 + 前端 JSON 错误识别", "成立并加固", "实测造 5100 行导出被拒（响应 <4KB、无空文件）；前端 ensureBlob 统一判定"),
    ("D22", "部署实测：五容器健康、health UP、8090 首页 200", "已复验", "docker compose ps 五容器 healthy；/api/health 返回 UP；8090 首页 200；票据上传下载与导出均实测通过"),
    ("D23", "仓库已排除 target/dist/node_modules/.env 与日志", "已修复", "同 D12"),
]
add_table(doc, ["编号", "原声明（摘要）", "3 稿状态", "依据"], d_rows)

# ---------------- 四 ----------------
add_heading(doc, "四、本轮实测记录")
add_para(doc, "所有结论都来自实际运行，不是静态推断。测试环境：Docker Desktop 四容器 + MySQL 8.0.34，"
              "后端镜像由 finance-server-1.0.0.jar 构建，前端 Nginx 监听 8090，浏览器用 Edge headless。")

v_rows = [
    ("容器与健康检查", "docker compose build/up + /api/health", "五容器 healthy，/api/health 返回 UP，8090 首页 200"),
    ("全新库初始化", "临时库执行 01+02+03，再跑一遍 03", "FIRST_OK / SECOND_OK，11 张表齐全，角色数据范围 3/3/1，无 1060 报错"),
    ("接口回归", "test/regression-test.ps1", "77 项全 PASS（默认 75 项 + 导出超限造数 2 项，后者需 FINANCE_STRESS_EXPORT=1）"),
    ("浏览器回归", "test/ui_regression.py", "20 项全 PASS（含票据上传下载字节一致、导出为真 xlsx、账套页路由与截图 MD5、无 console.error）"),
    ("并发审核抢预算", "test/concurrency_audit.py（预算 500，3×400）", "修复前 3 张全过、支出 1200.06；修复后 1 张通过、支出 400.01，另两张提示超预算"),
    ("审计旧值", "改一张 9.99 的账单为 19.99 再作废", "before_data 记录 9.99 的完整旧实体；作废日志记录 19.99 的完整旧实体"),
    ("重置密码清锁", "锁定 15 分钟后调用重置接口", "lock_until 变 NULL，login_fail_count 归零"),
    ("下载错误识别", "请求不存在的附件 ID", "后端 HTTP 200 + JSON 404；前端按错误提示，不再把 JSON 存成文件"),
    ("导出超限", "造 5100 行后导出当月", "返回“超过 5000 条，请缩小时间范围”，响应 <4KB，不产生空文件；测完自动清理"),
]
add_table(doc, ["验证项", "方法", "结果"], v_rows)

# ---------------- 五 ----------------
add_heading(doc, "五、需要更正的四处表述")
add_para(doc, "1. 关于 1496.50。1 稿写“三线程各 400 元、放行 2 笔、落库支出 1496.50”，与脚本场景"
              "（已用 386.50，放行 2 笔应为 1186.50）对不上，这一点意见是对的。原因是当时在已用 696.50 的演示库上跑，"
              "两个数字来自两次不同的环境。3 稿不再引用这两个数字，改用可复现的场景：分类预算 500 元，3 张 400 元报销单同时审核，"
              "修复后只通过 1 张、支出 400.01 元。")
add_para(doc, "2. 关于预算锁。1 稿写“锁在事务结束之后才释放”，实际只在无事务的直连记账路径成立；"
              "报销审核路径的解锁早于事务提交，且受 REPEATABLE READ 快照影响。3 稿已按上面的方式修复并用并发脚本验证，"
              "不再是“理论上仍有窗口”。")
add_para(doc, "3. 关于审计快照。1 稿写“记录修改前后快照”，实际只记请求入参。3 稿补了 OperateLogContext，"
              "修改、作废、审核、撤销都会留下真实旧值；仍未做的是字段级 diff 展示（日志详情展示两段 JSON 而不是高亮差异），"
              "这一条列入已知限制。")
add_para(doc, "4. 关于链路 ID。1 稿写“日志页不再暴露链路 ID”，实际是列表不展示、详情折叠面板里仍有。"
              "3 稿统一表述为“链路 ID 与原始 JSON 收在技术详情折叠面板（默认收起），供研发排障”。")

# ---------------- 六 ----------------
add_heading(doc, "六、3 稿交付物")
add_item(doc, "3稿_陈广_finance-project.zip：150 个文件、约 5MB。含 finance-server/src、finance-web/src、sql（01/02/03）、"
              "test（4 个回归脚本 + 2 张测试票据）、验收截图（第 2 次提交 9 张 + 最新一轮回归截图）、README 与本说明。")
add_item(doc, "README.md：启动步骤、端口与账号、数据库初始化到底用哪套脚本、测试脚本用法、已知限制与后续规划。")
add_item(doc, "本说明文档：意见逐条处理、声明核对、实测记录、表述更正、已知限制。")
add_item(doc, "未入包但可复现的内容：编译产物 jar、node_modules、dist、.env、运行日志、perf 压测结果。"
              "按 README 执行 mvn package 与 npm install && npm run build 即可重建。")

# ---------------- 七 ----------------
add_heading(doc, "七、已知限制与后续规划")
items = [
    ("审计详情", "日志详情展示两段 JSON（修改前/修改后），未做字段级高亮 diff；后续可按键比对生成差异视图。"),
    ("链路 ID", "traceId 仍在“技术详情（研发排障用）”折叠面板内，默认收起；如要求完全不展示，删除该折叠区即可。"),
    ("HTTP 状态码口径", "业务异常统一 HTTP 200 + body.code（1101 超预算、1103 状态已变更、1201 重复提交等），"
                    "只有 401/403/404/400 四类用 HTTP 状态。答辩时按此口径描述。"),
    ("数据范围", "只保留两档（1 仅本人 / 3 全部账套），历史值 2 由服务端归一为 3；未实现“按账套授权”的第三档。"),
    ("批量操作", "账单与报销只能逐条作废/撤销，没有批量接口。"),
    ("数据库兜底", "预算只由 Redis 锁 + 应用层校验 + FOR UPDATE 当前读保证，未加触发器或 CHECK 约束；绕过应用直连改库无法拦截。"),
    ("孤儿对象", "上传成功但数据库写入失败时，对象存储里会留下无引用的文件，暂无定时清理任务。"),
    ("死表", "t_idempotent 为早期幂等设计遗留，当前代码无引用，保留结构未删以免影响历史数据。"),
    ("命名历史", "对象存储已换 RustFS，后端仍用 minio-java SDK、配置前缀仍叫 minio.*，不影响功能。"),
    ("无障碍", "仅布局地标（logo、菜单、用户菜单）有 aria-label，页面内图标按钮与键盘全链路未做。"),
    ("压测与演示账号", "perf1..perf40、qa_* 只存在于本地演示数据，正式初始化（01+02）不含；"
                  "演示如需彻底清理可执行 DELETE FROM t_user WHERE username LIKE 'perf%'。"),
    ("脚本定位", "回归脚本已参数化，但仍依赖演示账号与演示数据；并发脚本属一次性验证，尚未接入 CI。"),
]
for name, text in items:
    add_item(doc, "%s：%s" % (name, text), ordered=True)

add_para(doc, "以上限制都在 README 的“已知限制与后续规划”里同步列出，答辩时可直接对照说明。")

os.makedirs(os.path.dirname(OUT), exist_ok=True)
doc.save(OUT)
print("已生成：" + OUT)
print("大小：%.1f KB" % (os.path.getsize(OUT) / 1024))
