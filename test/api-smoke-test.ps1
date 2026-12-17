# 家庭财务系统 · 接口冒烟与权限回归测试
#
# 用途：每次改完代码、重建数据库后，一条命令回归核心接口与权限边界。
# 用法：pwsh -File .\api-smoke-test.ps1
#       pwsh -File .\api-smoke-test.ps1 -BaseUrl http://127.0.0.1:8088
#
# 设计原则：
#   1. 只依赖三个固定账号（admin / qa_member / qa_finance），不依赖压测账号；
#   2. 会写数据的用例自己收尾清理，跑完业务数据不留痕；
#   3. 断言"业务码"，而不是只看 HTTP 状态码（本系统统一 200 + code）。

param(
    [string]$BaseUrl = "http://127.0.0.1:8088"
)

$script:pass = 0
$script:fail = 0
$script:rows = @()

function Login([string]$user) {
    $body = "{`"username`":`"$user`",`"password`":`"123456`"}"
    $r = Invoke-RestMethod "$BaseUrl/api/auth/login" -Method Post -ContentType 'application/json' -Body $body -TimeoutSec 15
    if ($r.code -ne 200) { throw "登录失败: $user -> $($r.msg)" }
    return $r.data.token
}

# 调用并断言业务码
function Check {
    param(
        [string]$Id,
        [string]$Desc,
        [string]$Expected,
        [string]$Method,
        [string]$Path,
        [string]$Token,
        [string]$Body = $null,
        [scriptblock]$Then = $null
    )
    $url = "$BaseUrl$Path"
    $actual = ""
    $detail = ""
    try {
        if ($Body) {
            $r = Invoke-RestMethod $url -Method $Method -Headers @{ satoken = $Token } -ContentType 'application/json' -Body $Body -TimeoutSec 20
        } else {
            $r = Invoke-RestMethod $url -Method $Method -Headers @{ satoken = $Token } -TimeoutSec 20
        }
        $script:last = $r
        $actual = [string]$r.code
        $detail = [string]$r.msg
    } catch {
        $payload = $_.ErrorDetails.Message
        if ($payload) {
            $j = $payload | ConvertFrom-Json
            $actual = [string]$j.code
            $detail = [string]$j.msg
        } else {
            $actual = "NO_RESPONSE"
            $detail = $_.Exception.Message
        }
    }

    $ok = $false
    if ($Expected.StartsWith("not:")) {
        $ok = ($actual -ne $Expected.Substring(4))
    } else {
        $ok = ($actual -eq $Expected)
    }

    if ($ok) { $script:pass++ } else { $script:fail++ }
    $script:rows += [PSCustomObject]@{
        用例 = $Id
        说明 = $Desc
        期望 = $Expected
        实际 = $actual
        结果 = $(if ($ok) { "PASS" } else { "FAIL" })
        返回信息 = $detail
    }
}

Write-Host "目标: $BaseUrl"
$admin = Login "admin"
$member = Login "qa_member"
$finance = Login "qa_finance"
Write-Host "账号就绪: admin / qa_member(普通成员) / qa_finance(财务管理员)"

# ---------------- A 鉴权 ----------------
Check "A1" "未登录访问账单分页" "401" GET "/api/bill/page" "invalid-token"
Check "A2" "普通成员查用户管理" "1005" GET "/api/system/user/page?pageNum=1&pageSize=10" $member
Check "A3" "普通成员删分类" "1005" DELETE "/api/category/2" $member
Check "A4" "普通成员导出账单" "1005" GET "/api/bill/export?bookId=1" $member
Check "A5" "普通成员查权限树" "1005" GET "/api/system/permission/tree" $member
Check "A6" "普通成员查审计日志" "1005" GET "/api/system/log/page?pageNum=1&pageSize=5" $member
Check "A7" "普通成员审核报销" "1005" POST "/api/reimbursement/9999/audit" $member '{"pass":true}'
Check "A8" "财务管理员查用户管理" "1005" GET "/api/system/user/page?pageNum=1&pageSize=10" $finance
Check "A9" "财务管理员改角色权限" "1005" PUT "/api/system/role/3/permissions" $finance '{"permIds":[1]}'
Check "A10" "财务管理员新增账套" "1005" POST "/api/book" $finance '{"bookName":"越权账套","status":1}'
Check "A11" "财务管理员作废账单" "1005" DELETE "/api/bill/1" $finance

# ---------------- B 参数与错误映射 ----------------
Check "B1" "缺少 bookId" "400" GET "/api/category/list" $admin
Check "B2" "bookId 类型错误" "400" GET "/api/category/list?bookId=abc" $admin
Check "B3" "不存在的接口路径" "404" GET "/api/not-exist" $admin
Check "B4" "POST 打只支持 GET 的接口" "400" POST "/api/category/list?bookId=1" $admin
Check "B5" "记账金额为 0" "400" POST "/api/bill" $admin '{"bookId":1,"categoryId":6,"amount":0,"type":2,"billTime":"2026-11-21T10:00:00"}'
Check "B6" "记账缺账套" "400" POST "/api/bill" $admin '{"categoryId":6,"amount":10,"type":2,"billTime":"2026-11-21T10:00:00"}'
Check "B7" "收支类型为 3" "400" POST "/api/bill" $admin '{"bookId":1,"categoryId":6,"amount":10,"type":3,"billTime":"2026-11-21T10:00:00"}'
Check "B8" "备注超过 200 字" "400" POST "/api/bill" $admin ("{`"bookId`":1,`"categoryId`":6,`"amount`":10,`"type`":2,`"remark`":`"" + ("测" * 201) + "`",`"billTime`":`"2026-11-21T10:00:00`"}")

# ---------------- C 数据权限隔离 ----------------
Check "C1" "admin 账单可见条数" "200" GET "/api/bill/page?bookId=1&pageNum=1&pageSize=20" $admin
$adminTotal = $script:last.data.total
Check "C2" "普通成员账单可见条数" "200" GET "/api/bill/page?bookId=1&pageNum=1&pageSize=20" $member
$memberTotal = $script:last.data.total
$isolated = ($memberTotal -lt $adminTotal) -and ($memberTotal -eq 0)
if ($isolated) { $script:pass++ } else { $script:fail++ }
$script:rows += [PSCustomObject]@{
    用例 = "C3"; 说明 = "行级数据隔离（成员只能看自己）"; 期望 = "成员=0 且 < admin"
    实际 = "admin=$adminTotal / 成员=$memberTotal"; 结果 = $(if ($isolated) { "PASS" } else { "FAIL" }); 返回信息 = ""
}

Check "C4" "admin 收支汇总" "200" GET "/api/bill/summary?bookId=1" $admin
$adminExpense = $script:last.data.expense
Check "C5" "普通成员收支汇总" "200" GET "/api/bill/summary?bookId=1" $member
$memberExpense = $script:last.data.expense
$sumIsolated = ([decimal]$memberExpense -eq 0) -and ([decimal]$adminExpense -gt 0)
if ($sumIsolated) { $script:pass++ } else { $script:fail++ }
$script:rows += [PSCustomObject]@{
    用例 = "C6"; 说明 = "汇总按行级权限过滤"; 期望 = "成员支出=0"
    实际 = "admin=$adminExpense / 成员=$memberExpense"; 结果 = $(if ($sumIsolated) { "PASS" } else { "FAIL" }); 返回信息 = ""
}

# ---------------- D 预算控制 ----------------
Check "D1" "读取预算使用情况" "200" GET "/api/category/budget-usage?bookId=1" $admin
$catelog = $script:last.data | Where-Object { $_.categoryName -eq "餐饮" }
$limit = [decimal]$catelog.budgetAmount
$used = [decimal]$catelog.usedAmount
$over = $limit - $used + 1
Check "D2" "超预算记账被拒" "1101" POST "/api/bill" $admin ("{`"bookId`":1,`"categoryId`":2,`"amount`":$over,`"type`":2,`"remark`":`"回归-超预算`",`"billTime`":`"2026-11-21T10:00:00`"}")

# ---------------- E 报销状态机（写入后自动清理） ----------------
# 事由带时间戳：系统对"同账套+同分类+同金额+同事由"的短时间重复提交会判 1201 防重，
# 固定文案会让脚本第二次运行就失败。
$reason = "回归测试-" + (Get-Date -Format "HHmmssfff")
Check "E1" "提交报销单" "200" POST "/api/reimbursement" $admin ("{`"bookId`":1,`"categoryId`":6,`"amount`":12,`"reason`":`"$reason`"}")
$reimbId = $script:last.data.id
Check "E2" "审核通过并生成账单" "200" POST "/api/reimbursement/$reimbId/audit" $admin '{"pass":true}'
Check "E3" "重复审核同一单" "1104" POST "/api/reimbursement/$reimbId/audit" $admin '{"pass":true}'
Check "E4" "撤销已通过的报销单" "1104" DELETE "/api/reimbursement/$reimbId" $admin

# 清理：把该报销单生成的账单作废
Check "E5" "查询报销生成的账单" "200" GET "/api/bill/page?bookId=1&pageNum=1&pageSize=50" $admin
$autoBill = $script:last.data.records | Where-Object { [decimal]$_.amount -eq 12 } | Select-Object -First 1
if ($autoBill) {
    Check "E6" "作废自动生成的账单" "200" DELETE "/api/bill/$($autoBill.id)" $admin
}

# ---------------- F 引用完整性 ----------------
Check "F1" "删除仍有账单的分类" "not:200" DELETE "/api/category/2" $admin
Check "F2" "删除仍有账单的账套" "not:200" DELETE "/api/book/1" $admin

# ---------------- G 账套状态 ----------------
Check "G1" "停用账套 2" "200" PUT "/api/book/2" $admin '{"bookName":"工作室台账","remark":"示例：小型工作室费用台账","status":0}'
Check "G2" "停用账套下记账被拒" "1105" POST "/api/bill" $admin '{"bookId":2,"categoryId":2,"amount":10,"type":2,"billTime":"2026-11-21T10:00:00"}'
Check "G3" "恢复账套 2" "200" PUT "/api/book/2" $admin '{"bookName":"工作室台账","remark":"示例：小型工作室费用台账","status":1}'

# ---------------- 汇总 ----------------
# 清理：已通过的报销单没有作废接口，用逻辑删除收尾，保证业务数据不留痕
$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
if (Test-Path $mysql) {
    & $mysql -u root -p123456 -e "use finance_db; update t_reimbursement set deleted=1 where reason like '回归测试%';" 2>$null | Out-Null
}

Write-Host ""
$script:rows | Where-Object { $_.结果 -eq "FAIL" } | Format-Table -AutoSize
$script:rows | Format-Table 用例, 说明, 期望, 实际, 结果 -AutoSize
Write-Host ("总计 {0} 条：PASS {1} / FAIL {2}" -f ($script:pass + $script:fail), $script:pass, $script:fail)

if ($script:fail -gt 0) { exit 1 }
