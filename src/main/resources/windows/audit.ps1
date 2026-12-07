$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
$channel = $env:NODEWATCH_PROBE_CHANNEL
if ($channel -notin @('Security', 'System', 'Application')) { throw 'Invalid channel' }
[long]$cursor = 0
if (-not [long]::TryParse($env:NODEWATCH_PROBE_CURSOR, [ref]$cursor) -or $cursor -lt 0) { throw 'Invalid cursor' }
function Read-Events([string]$query, [bool]$oldest, [long]$limit) {
    try {
        @(Get-WinEvent -LogName $channel -FilterXPath $query -Oldest:$oldest -MaxEvents $limit -ErrorAction Stop)
    } catch {
        if ($_.FullyQualifiedErrorId -like 'NoMatchingEventsFound*') { return @() }
        throw
    }
}
function Xml-Hash([string]$xml) {
    $hash = [System.Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($xml)))).Replace('-', '').ToLowerInvariant() }
    finally { $hash.Dispose() }
}
$newest = @(Read-Events '*' $false 1)
$oldest = @(Read-Events '*' $true 1)
if (($newest.Count -eq 0) -ne ($oldest.Count -eq 0)) { throw 'Log changed while reading' }
[long]$last = 0
[long]$first = 0
$lastHash = $null
if ($newest.Count -gt 0) {
    $last = $newest[0].RecordId
    $first = $oldest[0].RecordId
    $lastHash = Xml-Hash ($newest[0].ToXml())
}
$anchorHash = $null
if ($cursor -gt 0) {
    $anchor = @(Read-Events "*[System[EventRecordID=$cursor]]" $false 1)
    if ($anchor.Count -gt 0) { $anchorHash = Xml-Hash ($anchor[0].ToXml()) }
}
$events = @()
if ($last -gt $cursor) {
    $batch = @(Read-Events "*[System[(EventRecordID > $cursor) and (EventRecordID <= $last)]]" $true 32)
    $events = @($batch | ForEach-Object { @{ recordId = $_.RecordId; xml = $_.ToXml() } })
}
# Повторная проверка исходного newest защищает от clear/повторного использования ID во время batch.
if ($last -gt 0) {
    $check = @(Read-Events "*[System[EventRecordID=$last]]" $false 1)
    if ($check.Count -eq 0 -or (Xml-Hash ($check[0].ToXml())) -ne $lastHash) { throw 'Log changed while reading' }
}
@{ oldest = $first; newest = $last; anchorHash = $anchorHash; events = $events } | ConvertTo-Json -Depth 5 -Compress
