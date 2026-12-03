<#
.SYNOPSIS
按Git源码清单生成ZIP；包含项目技能，排除凭据、数据库及构建缓存。
.OUTPUTS
源码包路径与SHA-256，输出位于本项目.artifacts目录。
#>
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$outputDirectory = Join-Path $projectRoot '.artifacts'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
$outputPath = Join-Path $outputDirectory 'test-drive-system-source.zip'
Push-Location $projectRoot
try {
    $files = @(git -c core.quotePath=false ls-files --cached --others --exclude-standard | Sort-Object -Unique)
    if ($LASTEXITCODE -ne 0 -or -not $files.Count) { throw '无法获取源码清单' }
    Add-Type -AssemblyName System.IO.Compression
    $stream = [IO.File]::Open($outputPath, [IO.FileMode]::Create)
    $zip = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($file in $files) {
            if ($file -match '(^|/)(target|node_modules|dist|\.git|\.artifacts)/|application-local|(^|/)\.env($|\.(?!example$))') {
                throw "源码清单含本地配置或生成物：$file"
            }
            $source = [IO.Path]::GetFullPath((Join-Path $projectRoot $file))
            if (-not $source.StartsWith($projectRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { throw '源码路径越界' }
            if (-not [IO.File]::Exists($source)) { continue }
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $source, ('test-drive-system/' + $file.Replace('\','/'))) | Out-Null
        }
    } finally { $zip.Dispose(); $stream.Dispose() }
    Get-FileHash -LiteralPath $outputPath -Algorithm SHA256 | Select-Object Path, Hash
} finally { Pop-Location }
