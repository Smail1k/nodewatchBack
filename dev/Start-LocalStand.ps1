param([switch]$Client)

$ErrorActionPreference = 'Stop'
$state = Join-Path $env:LOCALAPPDATA 'NodeWatch-dev'
$truststore = Join-Path $state 'client-trust.p12'
$tlsPasswordFile = Join-Path $state 'tls-password'

if ($Client) {
    $launcher = Join-Path $env:LOCALAPPDATA 'NodeWatch/NodeWatch.exe'
    if (!(Test-Path $launcher) -or !(Test-Path $truststore) -or !(Test-Path $tlsPasswordFile)) {
        throw 'Install the NodeWatch client and run this script without -Client first.'
    }
    $env:NODEWATCH_CLIENT_TRUSTSTORE = $truststore
    $env:NODEWATCH_CLIENT_TRUSTSTORE_PASSWORD = [IO.File]::ReadAllText($tlsPasswordFile)
    Write-Host 'Server URL: https://localhost:8443/api/v1'
    Start-Process -FilePath $launcher
    return
}

function Invoke-Checked {
    param([string]$Program, [string[]]$Arguments)
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed (exit $LASTEXITCODE)." }
}

function Initialize-PasswordFile {
    param([string]$Path)
    if (!(Test-Path $Path)) {
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        [IO.File]::WriteAllText($Path, [Convert]::ToBase64String($bytes))
    }
}

$docker = Get-Command docker.exe -ErrorAction SilentlyContinue
if (!$docker) { throw 'Install and start Docker Desktop in Linux containers mode.' }
$dockerOs = Invoke-Checked $docker.Source @('info', '--format', '{{.OSType}}')
if ($dockerOs -ne 'linux') { throw 'Switch Docker Desktop to Linux containers.' }

if (!$env:JAVA_HOME) {
    $jdk = Get-ChildItem 'C:/Program Files/Eclipse Adoptium' -Directory -Filter 'jdk-21*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if (!$jdk) { throw 'Set JAVA_HOME to a JDK 21 installation.' }
    $env:JAVA_HOME = $jdk.FullName
}
$java = Join-Path $env:JAVA_HOME 'bin/java.exe'
$keytool = Join-Path $env:JAVA_HOME 'bin/keytool.exe'

Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    Invoke-Checked '.\gradlew.bat' @('--no-daemon', 'bootJar')
    $jar = (Resolve-Path 'build/libs/nodewatch-0.1.0-SNAPSHOT.jar').Path

    New-Item -ItemType Directory -Force $state | Out-Null
    $dbPasswordFile = Join-Path $state 'db-password'
    Initialize-PasswordFile $dbPasswordFile
    Initialize-PasswordFile $tlsPasswordFile
    $env:NODEWATCH_DEV_DB_PASSWORD_FILE = $dbPasswordFile
    $env:NODEWATCH_DB_URL = 'jdbc:postgresql://127.0.0.1:55432/nodewatch_dev'
    $env:NODEWATCH_DB_USER = 'nodewatch_dev'
    $env:NODEWATCH_DB_PASSWORD = [IO.File]::ReadAllText($dbPasswordFile)
    $env:NODEWATCH_KAFKA_BOOTSTRAP_SERVERS = '127.0.0.1:29092'
    $compose = @('compose', '-f', 'dev/compose.yml')
    try {
        Invoke-Checked $docker.Source ($compose + @('up', '-d', '--wait'))
    } catch {
        & $docker.Source @compose logs --no-color --tail 60
        throw
    }
    Invoke-Checked $docker.Source ($compose + @('exec', '-T', 'kafka', '/opt/kafka/bin/kafka-topics.sh',
        '--bootstrap-server', 'kafka:9092', '--create', '--if-not-exists', '--topic', 'nodewatch.audit.v1',
        '--partitions', '1', '--replication-factor', '1'))

    $sql = $compose + @('exec', '-T', 'postgres', 'psql', '-XAt', '-v', 'ON_ERROR_STOP=1',
        '-U', 'nodewatch_dev', '-d', 'nodewatch_dev', '-c')
    $tableExists = Invoke-Checked $docker.Source ($sql + "SELECT to_regclass('public.administrator') IS NOT NULL")
    $adminExists = $tableExists -eq 't' -and
        (Invoke-Checked $docker.Source ($sql + 'SELECT EXISTS (SELECT 1 FROM public.administrator)')) -eq 't'
    if (!$adminExists) {
        Invoke-Checked $java @('-jar', $jar, '--spring.profiles.active=provision-admin', '--spring.main.web-application-type=none')
    }

    $keystore = Join-Path $state 'server.p12'
    $certificate = Join-Path $state 'server.crt'
    $env:NODEWATCH_TLS_PASSWORD = [IO.File]::ReadAllText($tlsPasswordFile)
    if (!(Test-Path $keystore)) {
        Invoke-Checked $keytool @('-genkeypair', '-alias', 'nodewatch-dev', '-keyalg', 'RSA', '-keysize', '3072',
            '-validity', '365', '-dname', 'CN=localhost', '-ext', 'SAN=dns:localhost,ip:127.0.0.1',
            '-storetype', 'PKCS12', '-keystore', $keystore, '-storepass:env', 'NODEWATCH_TLS_PASSWORD')
    }
    if (!(Test-Path $truststore)) {
        Invoke-Checked $keytool @('-exportcert', '-rfc', '-alias', 'nodewatch-dev', '-keystore', $keystore,
            '-file', $certificate, '-storepass:env', 'NODEWATCH_TLS_PASSWORD')
        Invoke-Checked $keytool @('-importcert', '-noprompt', '-alias', 'nodewatch-dev', '-file', $certificate,
            '-storetype', 'PKCS12', '-keystore', $truststore, '-storepass:env', 'NODEWATCH_TLS_PASSWORD')
    }

    $env:NODEWATCH_TLS_KEY_STORE = ([Uri]$keystore).AbsoluteUri
    $env:NODEWATCH_BIND_ADDRESS = '127.0.0.1'
    Write-Host 'After Spring starts, run this script with -Client in a second PowerShell window.'
    Invoke-Checked $java @('-jar', $jar, '--spring.profiles.active=tls,windows-collector,audit-kafka')
} finally {
    Pop-Location
}
