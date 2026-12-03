<#
.SYNOPSIS
从后端仓库根目录验证Maven汇总工程及差异格式，不依赖Node或前端仓库。
.PARAMETER JdkHome
当前进程使用的JDK21目录，缺省取JAVA_HOME。
.PARAMETER MySql
要求显式隔离MySQL测试库，禁止把跳过数据库测试当作完整验收。
#>
param([string]$JdkHome = $env:JAVA_HOME, [switch]$MySql)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if ($JdkHome) {
    if (-not (Test-Path -LiteralPath (Join-Path $JdkHome 'bin\java.exe'))) { throw 'JdkHome必须指向JDK21目录' }
    $env:JAVA_HOME = $JdkHome
    $env:Path = (Join-Path $JdkHome 'bin') + ';' + $env:Path
}
if ($MySql) {
    $localConfig = Join-Path $projectRoot 'config\application-local.properties'
    if (Test-Path -LiteralPath $localConfig) {
        Get-Content -LiteralPath $localConfig | Where-Object { $_ -match '^APP_(TEST_)?DATABASE_' } | ForEach-Object {
            $pair = $_ -split '=', 2
            [Environment]::SetEnvironmentVariable($pair[0], $pair[1], 'Process')
        }
    }
    if (-not $env:APP_TEST_DATABASE_URL) { throw '需要显式隔离测试库，不能静默跳过' }
}
Push-Location $projectRoot
try {
    & mvn.cmd -f pom.xml -pl test-drive-start -am verify -B -ntp
    if ($LASTEXITCODE -ne 0) { throw '后端验证失败；构建前请先停止本项目运行中的JAR' }
    git diff HEAD --check
    if ($LASTEXITCODE -ne 0) { throw '差异格式检查失败' }
    if (-not $MySql) { Write-Output '未要求MySQL验证；集成测试可能跳过，不代表完整验收。' }
} finally { Pop-Location }
