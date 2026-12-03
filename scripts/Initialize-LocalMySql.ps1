#requires -Version 7.2
<#
.SYNOPSIS
在本项目忽略目录建立独立MySQL开发/测试实例，不覆盖已有配置或数据。
.PARAMETER MySqlHome
本机MySQL发行目录，需要包含bin/mysqld.exe与bin/mysql.exe。
.PARAMETER Port
绑定127.0.0.1的独立实例端口，默认13307；已占用时明确拒绝。
#>
param([Parameter(Mandatory)][string]$MySqlHome, [int]$Port = 13307)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$configDirectory = Join-Path $projectRoot 'config'
$configPath = Join-Path $configDirectory 'application-local.properties'
if (Test-Path -LiteralPath $configPath) { Write-Output '本地配置已存在，不覆盖；请确认对应MySQL实例已启动。'; return }
if ($Port -lt 1024 -or $Port -gt 65535) { throw '端口必须在1024至65535之间' }
if (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) { throw '目标端口已被占用，不操作现有数据库' }
$mysqlServer = Join-Path $MySqlHome 'bin\mysqld.exe'
$mysqlClient = Join-Path $MySqlHome 'bin\mysql.exe'
if (-not (Test-Path -LiteralPath $mysqlServer) -or -not (Test-Path -LiteralPath $mysqlClient)) { throw '需要MySQL8.0.16+发行目录' }
$dataDirectory = [IO.Path]::GetFullPath((Join-Path $projectRoot '.artifacts\mysql-data'))
if (-not $dataDirectory.StartsWith($projectRoot + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) { throw '数据目录越界' }
if ((Test-Path -LiteralPath $dataDirectory) -and (Get-ChildItem -LiteralPath $dataDirectory -Force)) { throw '数据目录非空，拒绝初始化或覆盖' }
New-Item -ItemType Directory -Path $dataDirectory -Force | Out-Null
& $mysqlServer --no-defaults "--basedir=$MySqlHome" "--datadir=$dataDirectory" --initialize-insecure --console
if ($LASTEXITCODE -ne 0) { throw 'MySQL初始化失败' }
Start-Process -FilePath $mysqlServer -ArgumentList @('--no-defaults',"--basedir=`"$MySqlHome`"","--datadir=`"$dataDirectory`"","--port=$Port",'--bind-address=127.0.0.1','--mysqlx=0','--default-time-zone=+00:00','--log-error=server.log') -WindowStyle Hidden | Out-Null
for ($attempt = 0; $attempt -lt 30; $attempt++) {
    if (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) { break }
    Start-Sleep -Milliseconds 300
}
$password = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
$demoPassword = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(18))
$sql = @"
ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';
CREATE DATABASE test_drive CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE test_drive_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'test_drive'@'localhost' IDENTIFIED BY '$password';
GRANT ALL ON test_drive.* TO 'test_drive'@'localhost';
GRANT ALL ON test_drive_test.* TO 'test_drive'@'localhost';
"@
$sql | & $mysqlClient --no-defaults --host=127.0.0.1 "--port=$Port" --user=root
if ($LASTEXITCODE -ne 0) { throw '数据库/账户建立失败，不写入成功配置' }
New-Item -ItemType Directory -Path $configDirectory -Force | Out-Null
$configuration = @"
APP_DATABASE_URL=jdbc:mysql://127.0.0.1:$Port/test_drive?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8
APP_DATABASE_USERNAME=test_drive
APP_DATABASE_PASSWORD=$password
APP_TEST_DATABASE_URL=jdbc:mysql://127.0.0.1:$Port/test_drive_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8
APP_TEST_DATABASE_USERNAME=test_drive
APP_TEST_DATABASE_PASSWORD=$password
app.demo.enabled=true
app.demo.password=$demoPassword
"@
[IO.File]::WriteAllText($configPath,$configuration,[Text.UTF8Encoding]::new($false))
Write-Output '独立MySQL开发/测试库已建立，随机凭据只保存在Git忽略的本地配置。'
