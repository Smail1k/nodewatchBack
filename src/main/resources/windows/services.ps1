$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
$items = @(Get-CimInstance Win32_Service -OperationTimeoutSec 4 | ForEach-Object {
    @{ name = $_.Name; displayName = $_.DisplayName; state = $_.State }
})
@{ services = $items } | ConvertTo-Json -Depth 4 -Compress
