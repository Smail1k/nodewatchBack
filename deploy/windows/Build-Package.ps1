param(
    [Parameter(Mandatory=$true)][string]$Jar,
    [Parameter(Mandatory=$true)][string]$WinSw,
    [Parameter(Mandatory=$true)][ValidatePattern('^[0-9a-fA-F]{64}$')][string]$ExpectedWinSwSha256,
    [Parameter(Mandatory=$true)][string]$Output
)
$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Build this package on the target Windows architecture' }
if (Test-Path $Output) { throw 'Output must be a new directory' }
if (-not $env:JAVA_HOME) { throw 'JAVA_HOME must point to a Windows JDK 21' }
if (-not (Select-String -Path (Join-Path $env:JAVA_HOME 'release') -Pattern '^JAVA_VERSION="21[\."]' -Quiet)) { throw 'JDK 21 required' }
$jarPath = (Resolve-Path $Jar).Path
$wrapper = (Resolve-Path $WinSw).Path
if ((Get-FileHash $wrapper -Algorithm SHA256).Hash -ne $ExpectedWinSwSha256) { throw 'WinSW hash mismatch' }
New-Item -ItemType Directory -Path $Output | Out-Null
$root = (Resolve-Path $Output).Path
foreach ($name in @('app','config','logs')) { New-Item -ItemType Directory -Path (Join-Path $root $name) | Out-Null }
& (Join-Path $env:JAVA_HOME 'bin\jlink.exe') --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.management,jdk.charsets --bind-services --strip-debug --no-header-files --no-man-pages --output (Join-Path $root 'runtime')
if ($LASTEXITCODE -ne 0) { throw 'Runtime creation failed; incomplete output retained for inspection' }
Copy-Item $jarPath (Join-Path $root 'app\nodewatch.jar')
Copy-Item $wrapper (Join-Path $root 'NodeWatch.exe')
Copy-Item (Join-Path $PSScriptRoot 'NodeWatch.xml') (Join-Path $root 'NodeWatch.xml')
Copy-Item (Join-Path $PSScriptRoot 'Install-Service.ps1') $root
Copy-Item (Join-Path $PSScriptRoot 'Uninstall-Service.ps1') $root
Write-Output 'Package created, not installed. Supply protected config/application.yml and verify Windows runtime/TLS before registration.'
