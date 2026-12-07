# Предлагаемый пакет службы Windows

05.12: конкретные шаблоны подготовлены, **не исполнены и не проверены на Windows**.
Версия Windows Server остаётся невыбранной. Это подготовка B4, не приёмка поставки.

Механизм: WinSW2.12.0 x64 из официального releases, Java21 runtime собирается
jlink на Windows той же архитектуры. WinSW/runtime/установщики не включены в Git.
Источник: https://github.com/winsw/winsw/releases/tag/v2.12.0 . Скачать бинарник
вне проекта, проверить происхождение/официальный контрольный хеш; Build-Package
дополнительно сравнивает явно переданный ожидаемый SHA256. Не брать неизвестный exe.

```powershell
.\deploy\windows\Build-Package.ps1 -Jar <путь-к-bootJar> -WinSw <проверенный-WinSW-x64.exe> -ExpectedWinSwSha256 <официально-сверенный-хеш> -Output C:\NodeWatch-new
```

Скрипт не перезаписывает существующий Output, не устанавливает и не запускает
службу, не копирует секреты. При сбое оставляет неполный новый каталог для проверки.
Набор модулей jlink ещё требует проверки Spring/Hibernate/TLS/PowerShell на Windows.

Подготовить config/application.yml отдельно, с ACL только администратору и
служебной учётной записи. Секреты БД и PKCS12 не включать в исходники/логи/пакет
общего доступа. Можно использовать spring.config.import=configtree:... для чтения
секретов из отдельных защищённых файлов; переменные из dev/runbook не наследуются
автоматически службой при загрузке Windows. В конфиге явно задать datasource,
Kafka bootstrap, TLS keystore/password, bind и nodewatch.export.directory.
Для корректного завершения задать server.shutdown=graceful и
spring.lifecycle.timeout-per-shutdown-phase=30s. Файл регистрации содержит
опт-ин профили tls,audit-kafka,windows-collector. БД/брокер должны запускаться
собственными службами; их реальные service names/зависимости ещё предстоит задать
на выбранном стенде. Не выдумывать имена служб PostgreSQL/Kafka в XML.

Шаблон использует встроенную LocalService, НЕ LocalSystem. Это предложение
минимальной базовой учётной записи, права источников ещё не подтверждены:
нужны чтение app/runtime/config/TLS, запись logs/export-cache и доступ к CIM,
NetAdapter/журналам аудита. Security log обычно требует отдельно назначенных прав;
не выдавать произвольные административные права клиенту. Сначала проверить источники
под выбранной service identity, затем согласовать фактически необходимые права.

В повышенном PowerShell после подготовки ACL/конфига выполнить ЯВНО:

```powershell
.\deploy\windows\Install-Service.ps1 -Directory C:\NodeWatch-new
Start-Service NodeWatch
Get-Service NodeWatch
```

Удаление также отдельно: Stop-Service NodeWatch, затем
Uninstall-Service.ps1 -Directory C:\NodeWatch-new. Скрипт отказывается удалять
работающую службу. Пакет/секреты/БД и тома не удаляются. Эти команды в ходе
разработки на машине пользователя не исполнялись.

Приёмка: чистая Windows нужной архитектуры, запуск runtime, provisioning,
TLS/доверие клиента, права под LocalService, перезагрузка без входа пользователя,
БД/брокер down→up, сохранность метрик/state/Alert/checkpoint, остановка во время
CSV/сбора, повторная установка без потерь. Сравнить Win11 и выбранный Server.
Фактических результатов этих сценариев пока нет.
