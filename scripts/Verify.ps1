<#
.SYNOPSIS
验证后端、前端及差异格式，不修改系统全局工具配置。
.PARAMETER JdkHome
当前验证进程使用的JDK21目录，缺省取JAVA_HOME。
.PARAMETER NodeExecutable
当前验证使用的Node可执行路径，需满足前端engine约束。
.PARAMETER NpmCli
npm-cli.js路径；留空时从已安装npm.cmd定位。
.PARAMETER MySql
要求显式隔离测试库，避免把跳过数据库测试当作完整通过。
#>
param(
    [string]$JdkHome = $env:JAVA_HOME,
    [string]$NodeExecutable = 'node',
    [string]$NpmCli = '',
    [switch]$MySql
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if ($JdkHome) {
    if (-not (Test-Path -LiteralPath (Join-Path $JdkHome 'bin\java.exe'))) { throw 'JdkHome必须指向JDK21目录' }
    $env:JAVA_HOME = $JdkHome
    $env:Path = (Join-Path $JdkHome 'bin') + ';' + $env:Path
}
if (-not $NpmCli) {
    $npmCommand = Get-Command npm.cmd -ErrorAction Stop
    $NpmCli = Join-Path (Split-Path $npmCommand.Source) 'node_modules\npm\bin\npm-cli.js'
}
if ($MySql) {
    $localConfig = Join-Path $projectRoot 'config\application-local.properties'
    if (Test-Path -LiteralPath $localConfig) {
        Get-Content -LiteralPath $localConfig | Where-Object { $_ -match '^APP_(TEST_)?DATABASE_' } | ForEach-Object {
            $pair = $_ -split '=', 2
            [Environment]::SetEnvironmentVariable($pair[0], $pair[1], 'Process')
        }
    }
    if (-not $env:APP_TEST_DATABASE_URL) { throw 'MySql验证必须显式配置隔离测试库，不能静默跳过' }
}
Push-Location $projectRoot
try {
    & mvn.cmd -f backend/pom.xml -pl test-drive-start -am verify -B -ntp
    if ($LASTEXITCODE -ne 0) { throw '后端验证失败；请先停止本项目运行中的JAR再构建' }
    Push-Location (Join-Path $projectRoot 'frontend')
    try {
        $env:Path = (Split-Path (Get-Command $NodeExecutable).Source) + ';' + $env:Path
        & $NodeExecutable $NpmCli ci --no-audit --no-fund
        if ($LASTEXITCODE -ne 0) { throw '前端依赖安装失败，请检查Node版本' }
        & $NodeExecutable $NpmCli run build
        if ($LASTEXITCODE -ne 0) { throw '前端类型检查或构建失败' }
    } finally { Pop-Location }
    git diff --check
    if ($LASTEXITCODE -ne 0) { throw '差异格式检查失败' }
    if (-not $MySql) { Write-Output '未请求MySQL验证；集成测试可能跳过，不代表数据库验收通过。' }
} finally { Pop-Location }
