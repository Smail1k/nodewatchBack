$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
$result = @{ hostname = $null; cpu = $null; ram = $null; disks = $null; networks = $null }
try { $result.hostname = (Get-CimInstance Win32_ComputerSystem -OperationTimeoutSec 2).Name } catch { }
try {
    $cpu = Get-CimInstance Win32_PerfRawData_PerfOS_Processor -Filter "Name='_Total'" -OperationTimeoutSec 2
    $result.cpu = @{ idle = $cpu.PercentProcessorTime.ToString(); time = $cpu.Timestamp_Sys100NS.ToString() }
} catch { }
try {
    $os = Get-CimInstance Win32_OperatingSystem -OperationTimeoutSec 2
    $result.ram = @{ totalKiB = $os.TotalVisibleMemorySize.ToString(); freeKiB = $os.FreePhysicalMemory.ToString() }
} catch { }
try {
    $result.disks = @(Get-CimInstance Win32_Volume -Filter 'DriveType=3' -OperationTimeoutSec 2 | ForEach-Object {
        @{ id = $_.DeviceID; label = $_.Name; totalBytes = $_.Capacity; freeBytes = $_.FreeSpace }
    })
} catch { }
try {
    $result.networks = @(Get-NetAdapter -IncludeHidden | ForEach-Object {
        $adapter = $_
        try {
            $stats = Get-NetAdapterStatistics -InputObject $adapter
            @{ id = $adapter.InterfaceGuid.ToString(); label = $adapter.Name;
               received = $stats.ReceivedBytes.ToString(); sent = $stats.SentBytes.ToString();
               time = [Diagnostics.Stopwatch]::GetTimestamp().ToString();
               frequency = [Diagnostics.Stopwatch]::Frequency.ToString() }
        } catch { @{ id = $adapter.InterfaceGuid.ToString(); label = $adapter.Name;
                     received = $null; sent = $null; time = $null; frequency = $null } }
    })
} catch { }
$result | ConvertTo-Json -Depth 6 -Compress
