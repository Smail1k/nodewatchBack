param(
    [Parameter(Mandatory = $true)][datetime]$FromUtc,
    [Parameter(Mandatory = $true)][datetime]$ToUtc
)
$ErrorActionPreference = 'Stop'
if ($ToUtc -le $FromUtc) { throw 'Invalid period' }
# Только диагностика кандидатов; скрипт не включает каналы и не меняет политику аудита.
$channels = @(
    'Security',
    'Microsoft-Windows-Kernel-PnP/Configuration',
    'Microsoft-Windows-DeviceSetupManager/Admin',
    'Microsoft-Windows-UserPnp/DeviceInstall',
    'Microsoft-Windows-PrintService/Operational'
)
$report = @()
foreach ($channel in $channels) {
    try {
        $log = Get-WinEvent -ListLog $channel -ErrorAction Stop
        $records = @()
        $status = 'AVAILABLE'
        try {
            $records = @(Get-WinEvent -FilterHashtable @{
                LogName = $channel; StartTime = $FromUtc.ToUniversalTime(); EndTime = $ToUtc.ToUniversalTime()
            } -MaxEvents 500 -ErrorAction Stop | ForEach-Object {
                @{ recordId = $_.RecordId; eventId = $_.Id; provider = $_.ProviderName
                   occurredAt = $_.TimeCreated.ToUniversalTime().ToString('o') }
            })
        } catch {
            if ($_.FullyQualifiedErrorId -notlike 'NoMatchingEventsFound*') { $status = 'READ_FAILED' }
        }
        $report += @{ channel = $channel; status = $status; enabled = $log.IsEnabled
            truncatedAt500 = ($records.Count -ge 500); records = $records }
    } catch {
        $report += @{ channel = $channel; status = 'UNAVAILABLE'; enabled = $null; records = @() }
    }
}
$report | ConvertTo-Json -Depth 6
