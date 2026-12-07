param([Parameter(Mandatory=$true)][string]$Directory)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path $Directory).Path
# Скрипт только регистрирует явно подготовленный пакет; файлы/секреты не создаёт и не заменяет.
foreach ($file in @('NodeWatch.exe','NodeWatch.xml','runtime\bin\java.exe','app\nodewatch.jar','config\application.yml')) {
    if (-not (Test-Path (Join-Path $root $file) -PathType Leaf)) { throw "Missing package file: $file" }
}
if (Get-Service -Name NodeWatch -ErrorAction SilentlyContinue) { throw 'NodeWatch service already exists' }
& (Join-Path $root 'NodeWatch.exe') install
if ($LASTEXITCODE -ne 0) { throw 'Service registration failed' }
Write-Output 'Service registered. Start explicitly after checking account permissions and dependencies.'
