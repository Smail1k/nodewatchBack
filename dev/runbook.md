# B0: локальный стенд и HTTPS

Статус 01.12.2026: команды подготовлены, запуск приложения НЕ подтверждён.
Gradle останавливается на DNS services.gradle.org; Docker daemon здесь недоступен.
Compose синтаксически проверен CLI v2.33.1, контейнеры не запускались.
Это локальный dev-стенд на Mac/Windows с Docker, а не утверждённая поставка
PostgreSQL/Kafka/службы на целевой Windows Server. Существующие базы не удалять.

## Сборка

На Windows 11 Pro x64 Docker Desktop может запускать контейнеры проекта
через Hyper-V. При установке выберите режим для всех пользователей и Hyper-V.
В Docker Desktop нужен режим Linux-контейнеров. Команда
`docker info --format '{{.OSType}}'` должна вывести `linux`.
[Установка Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/)

Из корня backend запустите в обычном PowerShell:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\dev\Start-LocalStand.ps1
```

Скрипт собирает backend, поднимает PostgreSQL и Kafka через Docker Compose,
создаёт топик, при первом запуске запрашивает администратора приложения и
запускает HTTPS с Windows-сборщиком. Оставьте это окно открытым.

После запуска Spring выполните из того же каталога во втором окне PowerShell:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\dev\Start-LocalStand.ps1 -Client
```

Адрес сервера в клиенте — `https://localhost:8443/api/v1`. Скрипт хранит
секреты и сертификаты в `%LOCALAPPDATA%\NodeWatch-dev`. Данные PostgreSQL и
Kafka хранятся в именованных томах Compose. Для уже созданной базы используйте
её исходный пароль в файле `db-password` в указанном каталоге.

JDK 21, JAVA_HOME на этот JDK, доступ к services.gradle.org и Maven Central:

```powershell
.\gradlew.bat clean check bootJar
```

На Mac: `./gradlew clean check bootJar`. Пропущенные opt-in интеграционные тесты
не равны успешной проверке PostgreSQL. Следующие команды выполнять после восстановления среды.

## PostgreSQL и Kafka

Compose фиксирует PostgreSQL 17.7 и Apache Kafka 3.9.2 для dev-стенда.
Это технический выбор воспроизводимого стенда, не проверенная версия целевой VM.
PostgreSQL использует Docker secret из файла вне проекта; не записывать значение в YAML.
На Windows в PowerShell создать НОВЫЙ каталог секретов, не используя существующий:

```powershell
$secretDir = Join-Path $env:TEMP ('nodewatch-secrets-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $secretDir | Out-Null
$secretPath = Join-Path $secretDir 'db-password'
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 32
$rng.GetBytes($bytes)
$rng.Dispose()
[IO.File]::WriteAllText($secretPath, [Convert]::ToBase64String($bytes))
$env:NODEWATCH_DEV_DB_PASSWORD_FILE = $secretPath
docker compose -f dev/compose.yml config -q
docker compose -f dev/compose.yml up -d --wait
docker compose -f dev/compose.yml ps
docker compose -f dev/compose.yml exec postgres pg_isready -U nodewatch_dev -d nodewatch_dev
docker compose -f dev/compose.yml exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists --topic nodewatch.audit.v1 --partitions 1 --replication-factor 1
docker compose -f dev/compose.yml exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --describe --topic nodewatch.audit.v1
```

Dev-роль образа PostgreSQL является администратором этой изолированной базы;
для реальной поставки нужна отдельная роль приложения с минимальными правами.
Порты опубликованы только на loopback: PostgreSQL 55432, Kafka 29092.
Kafka PLAINTEXT предназначен для локального dev-стенда, не для открытой сети.

```powershell
$env:NODEWATCH_DB_URL = 'jdbc:postgresql://127.0.0.1:55432/nodewatch_dev'
$env:NODEWATCH_DB_USER = 'nodewatch_dev'
$env:NODEWATCH_DB_PASSWORD = [IO.File]::ReadAllText($secretPath)
$env:NODEWATCH_KAFKA_BOOTSTRAP_SERVERS = '127.0.0.1:29092'
```

Тома именованы и сохраняются после `docker compose -f dev/compose.yml down`.
Не применять `down -v`, не форматировать и не удалять существующие тома.
Смена файла пароля не меняет пароль уже существующей PostgreSQL; использовать
исходный секрет или отдельную явную административную процедуру смены пароля.

Для тестов создать ОТДЕЛЬНУЮ базу (повторный createdb вернёт ошибку существования,
не заменит её) и указать NODEWATCH_TEST_DB_*:

```powershell
docker compose -f dev/compose.yml exec postgres createdb -U nodewatch_dev nodewatch_test
$env:NODEWATCH_TEST_DB_URL = 'jdbc:postgresql://127.0.0.1:55432/nodewatch_test'
$env:NODEWATCH_TEST_DB_USER = 'nodewatch_dev'
$env:NODEWATCH_TEST_DB_PASSWORD = [IO.File]::ReadAllText($secretPath)
$env:NODEWATCH_TEST_KAFKA = 'true'
.\gradlew.bat check bootJar
```

Включённый AuditKafkaIntegrationTest поднимает собственный embedded broker,
не использует основной Kafka. AuthIntegrationTest требует отсутствия администратора
в тестовой БД. Flyway применяет миграции в тестовой базе; это не рабочая БД.

## Сертификат и доверие

Для локального стенда создайте собственный сертификат с SAN localhost/127.0.0.1.
Храните PKCS12 и файл пароля вне репозитория.

Воспроизводимый генератор для Mac/Python/JDK:
`python3 scripts/create-dev-tls.py /absolute/new/private/directory`.
Он отказывается перезаписывать каталог; пароль не выводится и не передаётся в argv.

На Windows без Python выполнить keytool в НОВОМ частном каталоге вне проекта:

```powershell
$tlsDir = Join-Path $env:TEMP ('nodewatch-tls-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tlsDir | Out-Null
keytool -genkeypair -alias nodewatch-dev -keyalg RSA -keysize 3072 -validity 30 -dname 'CN=localhost' -ext 'SAN=dns:localhost,ip:127.0.0.1' -storetype PKCS12 -keystore "$tlsDir/server.p12"
keytool -exportcert -rfc -alias nodewatch-dev -keystore "$tlsDir/server.p12" -file "$tlsDir/server.crt"
keytool -printcert -file "$tlsDir/server.crt"
```

Пароль keytool запрашивает скрыто. Затем для запуска сервера задать его снова
в скрытом вводе и включить профиль tls:

```powershell
$secret = Read-Host 'Server keystore password' -AsSecureString
$env:NODEWATCH_TLS_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
$env:NODEWATCH_TLS_KEY_STORE = ([Uri](Resolve-Path "$tlsDir/server.p12").Path).AbsoluteUri
java -jar build/libs/nodewatch-0.1.0-SNAPSHOT.jar --spring.profiles.active=provision-admin --spring.main.web-application-type=none
java -jar build/libs/nodewatch-0.1.0-SNAPSHOT.jar --spring.profiles.active=tls,audit-kafka
```

Профиль tls слушает 127.0.0.1:8443 по умолчанию. **Предполагаемый dev-адрес:**
https://localhost:8443/api/v1. Не считать его фактическим доступным адресом до
успешного запуска/проверки. Для Windows VM использовать её реальное DNS/IP,
внести его в SAN при создании сертификата и явно задать NODEWATCH_BIND_ADDRESS.
Проверку hostname/цепочки сертификата не отключать.

Владельцу frontend передаётся ТОЛЬКО server.crt и сверенный отпечаток, не server.p12
и не пароль сервера. Импорт в ОТДЕЛЬНЫЙ PKCS12 клиента, без изменения глобального cacerts:

```powershell
$clientStore = Join-Path $env:TEMP 'nodewatch-client-trust.p12'
keytool -importcert -alias nodewatch-dev -file "$tlsDir/server.crt" -storetype PKCS12 -keystore "$clientStore"
$env:NODEWATCH_CLIENT_TRUSTSTORE = $clientStore
$clientSecret = Read-Host 'Client truststore password' -AsSecureString
$env:NODEWATCH_CLIENT_TRUSTSTORE_PASSWORD = [Net.NetworkCredential]::new('', $clientSecret).Password
```

Перед подтверждением импорта сравнить fingerprint. Эти имена env согласованы с frontend.
Если запускать JVM напрямую, тот же truststore задаётся через javax.net.ssl.trustStore,
javax.net.ssl.trustStoreType=PKCS12, javax.net.ssl.trustStorePassword, но пароль не
передавать аргументом командной строки; клиент настраивает его программно из env.
Отдельный truststore заменяет стандартный набор доверия этой JVM.

## Проверки готовности

После реального запуска проверить цепочку сертификата без обхода проверки,
вход/выход/expiry, обзор до измерений (null/UNKNOWN), отсутствие доступа без входа,
журнал событий и Kafka→PostgreSQL. Использовать opt-in тесты и клиент,
фиксировать адрес/версии/команды и результаты в PROGRESS.
Наличие сертификата и Compose config не подтверждает эти сценарии.
