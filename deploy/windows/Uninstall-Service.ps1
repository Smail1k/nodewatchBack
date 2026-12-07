param([Parameter(Mandatory=$true)][string]$Directory)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path $Directory).Path
$service = Get-Service -Name NodeWatch -ErrorAction Stop
if ($service.Status -ne 'Stopped') { throw 'Stop NodeWatch explicitly before uninstalling' }
& (Join-Path $root 'NodeWatch.exe') uninstall
if ($LASTEXITCODE -ne 0) { throw 'Service removal failed' }
# Каталоги приложения, секреты и базы данных намеренно не удаляются.
