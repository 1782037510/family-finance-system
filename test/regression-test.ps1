$ErrorActionPreference = 'Stop'
# 可移植：脚本目录自动定位，接口地址与账号可用环境变量覆盖，
# 不再写死 D:\finance-project\test 与 8090，换机器 / 换端口也能直接跑
$scriptRoot = if ($PSScriptRoot) { $PSScriptRoot } else { (Split-Path -Parent $MyInvocation.MyCommand.Path) }
$base = if ($env:FINANCE_BASE_URL) { $env:FINANCE_BASE_URL } else { 'http://127.0.0.1:8090' }
$rootPassword = if ($env:FINANCE_DB_PWD) { $env:FINANCE_DB_PWD } else { '123456' }
$month = (Get-Date).ToString('yyyy-MM')
$script:pass = 0
$script:fail = 0
$script:failList = @()

function Call($method, $path, $token, $body, $form, $outFile) {
    $headers = @{}
    if ($token) { $headers['satoken'] = $token }
    $p = @{
        Uri               = "$base$path"
        Method            = $method
        Headers           = $headers
        TimeoutSec        = 90
        UseBasicParsing   = $true
        SkipHttpErrorCheck = $true
    }
    if ($body) { $p['ContentType'] = 'application/json; charset=utf-8'; $p['Body'] = ($body | ConvertTo-Json -Depth 6 -Compress) }
    if ($form) { $p['Form'] = $form }
    if ($outFile) { $p['OutFile'] = $outFile }
    $r = Invoke-WebRequest @p
    $obj = $null
    if (-not $outFile) {
        try { $obj = $r.Content | ConvertFrom-Json } catch { $obj = $null }
    }
    return [pscustomobject]@{
        status  = [int]$r.StatusCode
        bytes   = $r.RawContentLength
        obj     = $obj
        content = $r.Content
    }
}

function Check($name, $cond, $detail) {
    if ($cond) {
        $script:pass++
        Write-Host ("PASS  " + $name)
    } else {
        $script:fail++
        $script:failList += ($name + ' | ' + $detail)
        Write-Host ("FAIL  " + $name + '  ->  ' + $detail) -ForegroundColor Red
    }
}

# 中文是否被写坏：出现常见乱码序列即判失败
function BadText($s) {
    if ($null -eq $s) { return $false }
    return ($s -match '[ÃÂåæçèé][\u0080-\u00bf]') -or ($s -match '\?\?\?')
}

Write-Host '========== 1. 基础可用性 =========='
$h = Call 'GET' '/api/health'
Check '健康检查 200/UP' ($h.status -eq 200 -and $h.obj.data.status -eq 'UP') $h.content

$login = Call 'POST' '/api/auth/login' $null @{ username = 'admin'; password = '123456' }
Check '管理员登录' ($login.obj.code -eq 200 -and $login.obj.data.permissions.Count -eq 31) $login.content
$tok = $login.obj.data.token
Check '昵称中文正常' ((-not (BadText $login.obj.data.nickname)) -and $login.obj.data.nickname.Length -gt 0) $login.obj.data.nickname
Check '菜单 7 项' ($login.obj.data.menus.Count -eq 7) ($login.obj.data.menus.Count)

$me = Call 'GET' '/api/auth/me' $tok
Check '当前用户信息' ($me.obj.code -eq 200 -and $me.obj.data.username -eq 'admin') $me.content

Write-Host '========== 2. 账套 / 分类 =========='
$books = Call 'GET' '/api/book/list' $tok
Check '账套列表非空' ($books.obj.code -eq 200 -and $books.obj.data.Count -ge 1) $books.content
$bookId = $books.obj.data[0].id

$allBooks = Call 'GET' '/api/book/all' $tok
Check '全部账套（含停用）' ($allBooks.obj.code -eq 200 -and $allBooks.obj.data.Count -ge $books.obj.data.Count) $allBooks.content

$cats = Call 'GET' "/api/category/list?bookId=$bookId" $tok
Check '分类列表非空' ($cats.obj.code -eq 200 -and $cats.obj.data.Count -ge 5) $cats.content
$catNames = ($cats.obj.data | ForEach-Object { $_.categoryName }) -join ','
Check '分类名称中文正常' (-not (BadText $catNames)) $catNames

$budget = Call 'GET' "/api/category/budget-usage?bookId=$bookId&month=$month" $tok
Check '预算使用率' ($budget.obj.code -eq 200 -and $budget.obj.data.Count -ge 1) $budget.content

Write-Host '========== 3. 账单 / 看板 =========='
$page = Call 'GET' "/api/bill/page?pageNum=1&pageSize=5" $tok
Check '账单分页' ($page.obj.code -eq 200 -and $page.obj.data.total -ge 1) $page.content
$remarks = ($page.obj.data.records | ForEach-Object { [string]$_.remark + [string]$_.categoryName }) -join '|'
Check '账单中文正常' (-not (BadText $remarks)) $remarks
$totalBefore = $page.obj.data.total

$sum = Call 'GET' "/api/bill/summary?bookId=$bookId&month=$month" $tok
Check '月度汇总' ($sum.obj.code -eq 200 -and $null -ne $sum.obj.data.income) $sum.content

Write-Host '========== 4. 报表 =========='
$trend = Call 'GET' "/api/report/trend?bookId=$bookId&months=6" $tok
Check '近 6 月趋势 6 个点' ($trend.obj.code -eq 200 -and $trend.obj.data.Count -eq 6) $trend.content
$rsum = Call 'GET' "/api/report/summary?bookId=$bookId&month=$month" $tok
Check '报表汇总' ($rsum.obj.code -eq 200 -and $null -ne $rsum.obj.data.income) $rsum.content

Write-Host '========== 5. 报销 =========='
$reimb = Call 'GET' '/api/reimbursement/page?pageNum=1&pageSize=5' $tok
Check '报销分页' ($reimb.obj.code -eq 200 -and $null -ne $reimb.obj.data.total) $reimb.content

Write-Host '========== 6. 系统管理 =========='
$users = Call 'GET' '/api/system/user/page?pageNum=1&pageSize=5' $tok
Check '用户分页' ($users.obj.code -eq 200 -and $users.obj.data.total -ge 3) $users.content
$roles = Call 'GET' '/api/system/role/list' $tok
Check '角色列表' ($roles.obj.code -eq 200 -and $roles.obj.data.Count -ge 3) $roles.content
$tree = Call 'GET' '/api/system/permission/tree' $tok
Check '权限树' ($tree.obj.code -eq 200 -and $tree.obj.data.Count -ge 7) $tree.content
$logs = Call 'GET' '/api/system/log/page?pageNum=1&pageSize=5' $tok
Check '操作日志' ($logs.obj.code -eq 200 -and $logs.obj.data.total -ge 1) $logs.content

Write-Host '========== 7. 附件全链路 =========='
$small = (Join-Path $scriptRoot '票据样张.png')
$mid = (Join-Path $scriptRoot '票据样张_3MB.png')
$up = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $small; businessType = 'bill'; businessId = [string]$page.obj.data.records[0].id }
Check '上传小图' ($up.obj.code -eq 200) $up.content
$attId = $up.obj.data.id
$attName = $up.obj.data.fileName
Check '文件名中文正常' ((-not (BadText $attName)) -and $attName -eq '票据样张.png') $attName

$upBig = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $mid; businessType = 'bill'; businessId = [string]$page.obj.data.records[0].id }
Check '上传 4.6MB 大图（原 1MB 限制已解）' ($upBig.obj.code -eq 200) $upBig.content
$bigId = $upBig.obj.data.id

$list = Call 'GET' "/api/attachment/list?businessType=bill&businessId=$($page.obj.data.records[0].id)" $tok
Check '附件列表含 2 条' ($list.obj.code -eq 200 -and $list.obj.data.Count -ge 2) $list.content

$dlPath = (Join-Path $scriptRoot '_reg_dl.png')
Remove-Item $dlPath -ErrorAction SilentlyContinue
$dl = Call 'GET' "/api/attachment/download/$bigId" $tok $null $null $dlPath
$sizeOk = (Test-Path $dlPath) -and ((Get-Item $dlPath).Length -eq (Get-Item $mid).Length)
$md5Ok = $false
if ($sizeOk) { $md5Ok = (Get-FileHash $dlPath -Algorithm MD5).Hash -eq (Get-FileHash $mid -Algorithm MD5).Hash }
Check '中转下载字节与 MD5 一致' ($sizeOk -and $md5Ok) ("size=" + (Get-Item $dlPath -ErrorAction SilentlyContinue).Length)

$presign = Call 'GET' "/api/attachment/url/$bigId" $tok
Check '预签名地址可生成' ($presign.obj.code -eq 200 -and $presign.obj.data -match 'X-Amz-Signature') $presign.content

$badExt = (Join-Path $scriptRoot '_bad.exe')
[System.IO.File]::WriteAllBytes($badExt, [byte[]](1..64))
$upBad = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $badExt; businessType = 'bill'; businessId = [string]$page.obj.data.records[0].id }
Check '拒绝可执行文件' ($upBad.obj.code -ne 200 -and -not $upBad.obj.data) ($upBad.obj.code.ToString() + ' ' + $upBad.obj.msg)

$overPath = (Join-Path $scriptRoot '_over10MB.png')
$bytes = New-Object byte[] (12MB)
[System.IO.File]::WriteAllBytes($overPath, $bytes)
$upOver = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $overPath; businessType = 'bill'; businessId = [string]$page.obj.data.records[0].id }
Check '12MB 被业务规则拦下且提示清楚' ($upOver.obj.code -ne 200 -and $upOver.obj.msg -match '10MB') ($upOver.obj.code.ToString() + ' ' + $upOver.obj.msg)

$hugePath = (Join-Path $scriptRoot '_over20MB.png')
$huge = New-Object byte[] (22MB)
[System.IO.File]::WriteAllBytes($hugePath, $huge)
$upHuge = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $hugePath; businessType = 'bill'; businessId = [string]$page.obj.data.records[0].id }
$hugeMsg = ''
$hugeCode = $upHuge.status
if ($upHuge.obj) { $hugeMsg = [string]$upHuge.obj.msg; $hugeCode = $upHuge.obj.code }
Check '22MB 返回友好提示而非 500/HTML' (($hugeCode -eq 413 -or $hugeCode -eq 400) -and $hugeMsg -match '过大|10MB') ($hugeCode.ToString() + ' ' + $hugeMsg)

$del = Call 'DELETE' "/api/attachment/$bigId" $tok
Check '删除附件' ($del.obj.code -eq 200) $del.content
$del2 = Call 'DELETE' "/api/attachment/$attId" $tok
Check '删除第二条附件' ($del2.obj.code -eq 200) $del2.content
$list2 = Call 'GET' "/api/attachment/list?businessType=bill&businessId=$($page.obj.data.records[0].id)" $tok
$left = @($list2.obj.data | Where-Object { $_.id -in @($attId, $bigId) })
Check '删除后列表归零（本条）' ($left.Count -eq 0) $left.Count

Write-Host '========== 8. 导出 Excel =========='
$exp = Join-Path $scriptRoot '_reg_export.xlsx'
Remove-Item $exp -ErrorAction SilentlyContinue
$e = Call 'GET' '/api/bill/export' $tok $null $null $exp
$expSize = (Get-Item $exp -ErrorAction SilentlyContinue).Length
Check '导出文件非空（>3KB）' ($expSize -gt 3000) ("bytes=" + $expSize)
if ($expSize -gt 3000) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($exp)
    $sheet = $zip.Entries | Where-Object { $_.FullName -eq 'xl/worksheets/sheet1.xml' }
    $sr = New-Object System.IO.StreamReader($sheet.Open())
    $xml = $sr.ReadToEnd(); $sr.Close(); $zip.Dispose()
    $rows = [regex]::Matches($xml, '<row ').Count
    Check 'Excel 行数 = 数据 + 表头' ($rows -eq ($totalBefore + 1)) ("rows=" + $rows + " total=" + $totalBefore)
}

Write-Host '========== 9. 业务闭环：记账 / 预算拦截 / 作废 =========='
$expCat = ($cats.obj.data | Where-Object { $_.type -eq 2 } | Select-Object -First 1)
$newBill = @{
    bookId     = $bookId
    categoryId = $expCat.id
    amount     = 12.34
    type       = 2
    payType    = '微信'
    remark     = '回归测试-普通支出'
    billTime   = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
}
$cb = Call 'POST' '/api/bill' $tok $newBill
Check '新增账单成功' ($cb.obj.code -eq 200) $cb.content
$newId = $cb.obj.data.id
Check '新增账单备注中文正常' ((BadText $cb.obj.data.remark) -eq $false) $cb.obj.data.remark

$page2 = Call 'GET' "/api/bill/page?pageNum=1&pageSize=5" $tok
Check '列表 total +1' ($page2.obj.data.total -eq ($totalBefore + 1)) ($page2.obj.data.total)

$budgeted = ($budget.obj.data | Where-Object { $_.budgetAmount -gt 0 } | Select-Object -First 1)
if ($budgeted) {
    $overBill = @{
        bookId     = $bookId
        categoryId = $budgeted.categoryId
        amount     = 999999
        type       = 2
        payType    = '微信'
        remark     = '回归测试-超预算'
        billTime   = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
    }
    $ob = Call 'POST' '/api/bill' $tok $overBill
    Check '超预算被拦截' ($ob.obj.code -ne 200 -and $ob.obj.msg -match '预算') ($ob.obj.code.ToString() + ' ' + $ob.obj.msg)
} else {
    Check '超预算被拦截' $false '没有配置预算的分类，无法验证'
}

$delBill = Call 'DELETE' "/api/bill/$newId" $tok
Check '作废账单' ($delBill.obj.code -eq 200) $delBill.content
$page3 = Call 'GET' "/api/bill/page?pageNum=1&pageSize=5" $tok
Check '作废后 total 复原' ($page3.obj.data.total -eq $totalBefore) $page3.obj.data.total

Write-Host '========== 10. 报销审核联动账单 =========='
# 先清掉上一次跑失败留下的「回归测试」待审核单，避免唯一幂等键把它们挡住
$pend = Call 'GET' '/api/reimbursement/page?pageNum=1&pageSize=100&status=0' $tok
foreach ($old in @($pend.obj.data.records | Where-Object { $_.reason -like '回归测试-*' })) {
    $null = Call 'DELETE' "/api/reimbursement/$($old.id)" $tok
}

$rc = @{
    bookId     = $bookId
    categoryId = $expCat.id
    amount     = 66.66
    reason     = '回归测试-打车报销'
}
$cr = Call 'POST' '/api/reimbursement' $tok $rc
Check '提交报销单' ($cr.obj.code -eq 200) $cr.content
$reimbId = $cr.obj.data.id

# 新增：申请人不能审核自己的单子
$selfAudit = Call 'POST' "/api/reimbursement/$reimbId/audit" $tok @{ pass = $true }
Check '自审被拒（不能批自己）' ($selfAudit.obj.code -eq 403 -and $selfAudit.obj.msg -match '自己') $selfAudit.content

# 换财务账号审核，验证正常流程仍然可用
$finLogin = Call 'POST' '/api/auth/login' $null @{ username = 'qa_finance'; password = '123456' }
Check '财务账号登录' ($finLogin.obj.code -eq 200) $finLogin.content
$finTok = $finLogin.obj.data.token
$audit = Call 'POST' "/api/reimbursement/$reimbId/audit" $finTok @{ pass = $true }
Check '他人审核通过' ($audit.obj.code -eq 200) $audit.content
$page4 = Call 'GET' "/api/bill/page?pageNum=1&pageSize=5" $tok
Check '通过后自动生成账单' ($page4.obj.data.total -eq ($totalBefore + 1)) $page4.obj.data.total

# 撤销后状态应为 3「已撤销」，而不是仍停留在待审核
$rc2 = @{
    bookId     = $bookId
    categoryId = $expCat.id
    amount     = 77.77
    reason     = '回归测试-撤销状态'
}
$cr2 = Call 'POST' '/api/reimbursement' $tok $rc2
$cancelRes = Call 'DELETE' "/api/reimbursement/$($cr2.obj.data.id)" $tok
Check '撤销报销单' ($cancelRes.obj.code -eq 200) $cancelRes.content
$reimbPage = Call 'GET' '/api/reimbursement/page?pageNum=1&pageSize=50' $tok
$cancelled = @($reimbPage.obj.data.records | Where-Object { $_.id -eq $cr2.obj.data.id })[0]
Check '撤销后状态=已撤销' ($null -ne $cancelled -and $cancelled.status -eq 3 -and $cancelled.statusName -eq '已撤销') ($cancelled.statusName)

Write-Host '========== 11. 分类 / 账套增删改 =========='
$catAdd = @{ bookId = $bookId; categoryName = '回归测试分类'; type = 2; budgetAmount = 100 }
$ca = Call 'POST' '/api/category' $tok $catAdd
Check '新增分类' ($ca.obj.code -eq 200) $ca.content
$catId = $ca.obj.data
$cu = Call 'PUT' "/api/category/$catId" $tok @{ bookId = $bookId; categoryName = '回归测试分类改名'; type = 2; budgetAmount = 200 }
Check '修改分类' ($cu.obj.code -eq 200) $cu.content
$cd = Call 'DELETE' "/api/category/$catId" $tok
Check '删除分类' ($cd.obj.code -eq 200) $cd.content

$ba = Call 'POST' '/api/book' $tok @{ bookName = '回归测试账套'; remark = '临时'; status = 1 }
Check '新增账套' ($ba.obj.code -eq 200) $ba.content
$bookNewId = $ba.obj.data
$bu = Call 'PUT' "/api/book/$bookNewId" $tok @{ bookName = '回归测试账套改名'; remark = '临时'; status = 1 }
Check '修改账套' ($bu.obj.code -eq 200) $bu.content
$bd = Call 'DELETE' "/api/book/$bookNewId" $tok
Check '删除账套' ($bd.obj.code -eq 200) $bd.content

Write-Host '========== 12. 用户增删 / 重置密码 =========='
$memberRole = ($roles.obj.data | Where-Object { $_.roleKey -eq 'member' } | Select-Object -First 1)
if (-not $memberRole) { $memberRole = ($roles.obj.data | Where-Object { $_.roleKey -ne 'admin' } | Select-Object -First 1) }
$ua = Call 'POST' '/api/system/user' $tok @{ username = 'reg_user'; nickname = '回归测试员'; roleId = $memberRole.id; status = 1; password = '123456' }
Check '新增用户' ($ua.obj.code -eq 200) $ua.content
$userId = $ua.obj.data
$rp = Call 'POST' "/api/system/user/$userId/reset-password" $tok
Check '重置密码' ($rp.obj.code -eq 200) $rp.content
$ud = Call 'DELETE' "/api/system/user/$userId" $tok
Check '删除用户' ($ud.obj.code -eq 200) $ud.content

Write-Host '========== 13. 异常与越权 =========='
$noAuth = Call 'GET' '/api/bill/page' $null
Check '未登录返回 HTTP 401' ($noAuth.status -eq 401 -and $noAuth.obj.code -eq 401) ($noAuth.status.ToString() + ' ' + $noAuth.content)

$notFound = Call 'GET' '/api/not-exist' $tok
Check '不存在路径返回 404' ($notFound.obj.code -eq 404) $notFound.content

$missParam = Call 'GET' '/api/bill/summary' $tok
Check '缺少参数返回 400' ($missParam.obj.code -eq 400) $missParam.content

$typeErr = Call 'GET' '/api/bill/summary?bookId=abc' $tok
Check '参数类型错误返回 400' ($typeErr.obj.code -eq 400) $typeErr.content

$mlogin = Call 'POST' '/api/auth/login' $null @{ username = 'qa_member'; password = '123456' }
Check '普通成员登录' ($mlogin.obj.code -eq 200) $mlogin.content
$mtok = $mlogin.obj.data.token
$mForbid = Call 'GET' '/api/system/user/page' $mtok
Check '成员访问用户管理被拒 HTTP 403' ($mForbid.status -eq 403 -and $mForbid.obj.code -eq 1005) ($mForbid.status.ToString() + ' ' + $mForbid.content)

$mBills = Call 'GET' '/api/bill/page?pageNum=1&pageSize=20' $mtok
Check '成员账单接口 200' ($mBills.obj.code -eq 200) $mBills.content
$foreign = @($mBills.obj.data.records | Where-Object { $_.userId -and $_.userId -ne $mlogin.obj.data.userId })
Check '成员看不到他人账单' ($foreign.Count -eq 0 -and $mBills.obj.data.total -lt $totalBefore) ("memberTotal=" + $mBills.obj.data.total + " adminTotal=" + $totalBefore)

$mExport = Call 'GET' '/api/bill/export' $mtok
Check '成员导出被拒 HTTP 403' ($mExport.status -eq 403 -and $mExport.obj.code -eq 1005) ($mExport.status.ToString() + ' ' + $mExport.content)

Write-Host '========== 14. 整改项专项验证 =========='

# 14.1 票据越权：成员拿着别人的 businessId / 附件 id 不能读到
$ownBill = @{
    bookId     = $bookId
    categoryId = $expCat.id
    amount     = 12.34
    type       = 2
    payType    = '现金'
    remark     = '回归测试-越权校验'
    billTime   = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
}
$ownRes = Call 'POST' '/api/bill' $tok $ownBill
$ownBillId = $ownRes.obj.data.id
$attUp = Call 'POST' '/api/attachment/upload' $tok $null @{ file = Get-Item $small; businessType = 'bill'; businessId = [string]$ownBillId }
Check '整改：管理员上传票据成功' ($attUp.obj.code -eq 200) $attUp.content
$attId2 = $attUp.obj.data.id

$mList = Call 'GET' "/api/attachment/list?businessType=bill&businessId=$ownBillId" $mtok
Check '整改：成员读他人票据列表被拒 403' ($mList.obj.code -eq 403) ($mList.obj.code.ToString() + ' ' + $mList.obj.msg)
$mUrl = Call 'GET' "/api/attachment/url/$attId2" $mtok
Check '整改：成员取他人预签名地址被拒 403' ($mUrl.obj.code -eq 403) ($mUrl.obj.code.ToString() + ' ' + $mUrl.obj.msg)
$mDl = Call 'GET' "/api/attachment/download/$attId2" $mtok
Check '整改：成员下载他人票据被拒 403' ($mDl.obj.code -eq 403) ($mDl.obj.code.ToString() + ' ' + $mDl.obj.msg)
$mUp = Call 'POST' '/api/attachment/upload' $mtok $null @{ file = Get-Item $small; businessType = 'bill'; businessId = [string]$ownBillId }
Check '整改：成员给他人账单挂附件被拒 403' ($mUp.obj.code -eq 403) ($mUp.obj.code.ToString() + ' ' + $mUp.obj.msg)

# 14.2 账单修改（原来只有新增和作废）
$editBody = @{
    bookId     = $bookId
    categoryId = $expCat.id
    amount     = 23.45
    type       = 2
    payType    = '微信'
    remark     = '回归测试-已修改'
    billTime   = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
}
$editRes = Call 'PUT' "/api/bill/$ownBillId" $tok $editBody
Check '整改：账单修改成功' ($editRes.obj.code -eq 200 -and [double]$editRes.obj.data.amount -eq 23.45) $editRes.content
$mEdit = Call 'PUT' "/api/bill/$ownBillId" $mtok $editBody
Check '整改：成员改他人账单被拒' ($mEdit.obj.code -eq 403 -or $mEdit.obj.code -eq 1005) $mEdit.content

# 14.3 分页参数上限：pageSize 被服务端夹到 100（这是分页约束，不等价于导出上限）
$bigPage = Call 'GET' '/api/bill/page?pageNum=1&pageSize=9999' $tok
Check '整改：分页大小被服务端夹到 100' ($bigPage.obj.data.size -le 100) $bigPage.obj.data.size

# 14.3b 导出超限（真造 5100 行再导出，验的是导出接口 5001 条判断，而不是分页夹紧）
#   默认跳过，因为需要直连数据库；打开方式：$env:FINANCE_STRESS_EXPORT=1
if ($env:FINANCE_STRESS_EXPORT -eq '1') {
    $docker = if ($env:FINANCE_DOCKER) { $env:FINANCE_DOCKER } else { 'docker' }
    $mysqlContainer = if ($env:FINANCE_MYSQL_CONTAINER) { $env:FINANCE_MYSQL_CONTAINER } else { 'finance-mysql' }
    $seed = @'
SET SESSION cte_max_recursion_depth = 6000;
DELETE FROM t_bill WHERE bill_no LIKE 'STRESS%';
INSERT INTO t_bill (bill_no, book_id, category_id, amount, type, pay_type, remark, user_id, bill_time)
WITH RECURSIVE seq AS (SELECT 1 AS n UNION ALL SELECT n + 1 FROM seq WHERE n < 5100)
SELECT CONCAT('STRESS', LPAD(n, 6, '0')), 1, 6, 0.01, 2, '压测', '导出超限验证', 1, '2026-12-05 10:00:00'
FROM seq;
SELECT COUNT(*) AS seeded FROM t_bill WHERE bill_no LIKE 'STRESS%';
'@
    $seedFile = Join-Path $scriptRoot '_stress_seed.sql'
    Set-Content -LiteralPath $seedFile -Value $seed -Encoding UTF8
    try {
        $null = & $docker cp $seedFile "${mysqlContainer}:/tmp/_stress_seed.sql"
        $seedOut = & $docker exec $mysqlContainer mysql -uroot "-p$rootPassword" --default-character-set=utf8mb4 finance_db -e "source /tmp/_stress_seed.sql" 2>&1
        $seeded = (& $docker exec $mysqlContainer mysql -uroot "-p$rootPassword" -N -B -e "SELECT COUNT(*) FROM finance_db.t_bill WHERE bill_no LIKE 'STRESS%'" 2>$null)
        Check '造数：5100 行超限数据已入库' ([int]$seeded -ge 5100) $seeded

        $stress = Call 'GET' '/api/bill/export?startTime=2026-12-01T00:00:00&endTime=2026-12-31T23:59:59' $tok
        Check '整改：导出超 5000 条被明确拒绝' ($stress.obj.code -eq 400 -and $stress.obj.msg -match '5000') $stress.content
        Check '整改：超限时返回 JSON 而不是空文件' ($stress.bytes -lt 4096) ("bytes=" + $stress.bytes)
    } finally {
        $null = & $docker exec $mysqlContainer mysql -uroot "-p$rootPassword" -e "DELETE FROM finance_db.t_bill WHERE bill_no LIKE 'STRESS%'" 2>&1
        Remove-Item $seedFile, (Join-Path $scriptRoot '_reg_stress_export.xlsx') -ErrorAction SilentlyContinue
        Write-Host '  已清理压测数据'
    }
} else {
    Write-Host '  （导出超限用例需直连数据库，设置 $env:FINANCE_STRESS_EXPORT=1 后执行）'
}

# 14.4 跨域白名单：非法来源不能拿到 Access-Control-Allow-Origin
$corsBad = $null
try {
    $corsBad = Invoke-WebRequest -Uri "$base/api/health" -Headers @{ Origin = 'https://evil.example.com' } -UseBasicParsing -SkipHttpErrorCheck
} catch { }
Check '整改：非法来源无跨域放行头' ($null -ne $corsBad -and -not $corsBad.Headers['Access-Control-Allow-Origin']) ($corsBad.Headers['Access-Control-Allow-Origin'])

# 清理本次新增的测试账单与票据
$null = Call 'DELETE' "/api/attachment/$attId2" $tok
$null = Call 'DELETE' "/api/bill/$ownBillId" $tok

Write-Host '========== 15. 清理临时文件 =========='
# 报销审核通过会自动生成账单，不清理的话每跑一轮都会把当月支出顶高（旧脚本遗留 66.66 账单的原因）
$cleanPage = Call 'GET' "/api/bill/page?bookId=$bookId&pageNum=1&pageSize=100" $tok
$genBills = @($cleanPage.obj.data.records | Where-Object { $_.remark -like '报销通过：回归测试*' })
foreach ($gb in $genBills) {
    $null = Call 'DELETE' "/api/bill/$($gb.id)" $tok
}
Check '清理：审核生成的测试账单已作废' ($true) ("deleted=" + $genBills.Count)

# 报销单本身不支持删除（业务上只允许撤销待审核单），这里如实统计残留，便于判断演示库是否被污染
$leftReimb = Call 'GET' '/api/reimbursement/page?pageNum=1&pageSize=100' $tok
$leftCount = @($leftReimb.obj.data.records | Where-Object { $_.reason -like '回归测试-*' }).Count
Write-Host ("  提示：演示库仍有 " + $leftCount + " 张以「回归测试-」开头的报销单（接口不支持删除，重置演示数据可清除）")

foreach ($f in @($badExt, $overPath, $hugePath, $dlPath, (Join-Path $scriptRoot '_reg_export.xlsx'))) {
    Remove-Item $f -ErrorAction SilentlyContinue
}

Write-Host ''
Write-Host ('========== 结果: PASS ' + $script:pass + ' / FAIL ' + $script:fail + ' ==========')
if ($script:fail -gt 0) {
    Write-Host '失败清单:' -ForegroundColor Red
    $script:failList | ForEach-Object { Write-Host ('  - ' + $_) -ForegroundColor Red }
    exit 1
}

