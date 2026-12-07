# Матрица аудита Windows: 14 направлений

05.12.2026: проектирование источников по документации Microsoft, **не подтверждённый
охват Windows-сборщика**. Сейчас есть Kafka→JPA транспорт, но EventLog-reader,
устойчивый checkpoint и исполнение FAILED_LOGINS/событийных правил ещё не добавлены.
Ни одно направление не снимается из согласованного объёма из-за этого статуса.

Для всех направлений: локальное чтение каналов от service identity, права доступа
к журналам назначает администратор стенда. Успех от имени интерактивного администратора
не доказывает доступ LocalService. Не повышать автоматически права приложения.
Настройки audit policy/SACL ниже — инструкция стенда, не команды, выполняемые NodeWatch.

| Категория API | Предлагаемый источник/настройка | Ограничение и сценарий проверки |
| --- | --- | --- |
| AUTHENTICATION | Security, Security-Auditing 4624/4625/4634/4647; Audit Logon/Logoff | Сравнить успешный вход/выход/неуспех, SID/LogonId. Subject и Target не смешивать. Отсутствие logout не доказывает активную сессию |
| COMMAND | Security 4688/4689; Audit Process Creation/Termination | Новый процесс не все введённые команды, не результат shell-команды. Встроенные команды могут не создавать процесс. CommandLine может содержать секреты: не сохранять без отдельной фильтрации |
| RESOURCE_ACCESS | Security 4656/4663/5140/5145; File System/File Share/Detailed File Share + SACL | Проверить разрешённый/отклонённый доступ к выбранной папке. Открытие handle/проверка доступа не равны изменению содержимого |
| FILE_REGISTRY_PERMISSIONS | Security 4657/4660/4670, SACL; Audit Registry/File System | Проверить выбранный registry value и ACL/файл. Старые/новые значения реестра могут содержать секреты и не должны автоматически копироваться в payload |
| ACCOUNT | Security 4720/4722/4725/4726/4740/4767, User Account Management | Проверить локальный тестовый аккаунт: create/enable/disable/delete/lock/unlock. Доменный сценарий не подразумевается |
| GROUP_PRIVILEGES | Security 4732/4733/4672, Security Group Management/Special Logon | Проверить добавление в локальную административную группу по SID, не локализованному имени. 4672 показывает назначенные привилегии входа, не доказанное их использование |
| CONFIGURATION_FILE | Выбранные пути + Security File System/SACL, события доступа/изменения | Изменить конкретный выбранный файл. Право WriteData не доказывает точный diff; при необходимости отдельный контроль хеша, инициатор без события неизвестен |
| SERVICE | System Service Control Manager 7045/события состояния; Security 4697 при настроенном аудите | Установить/изменить/остановить тестовую службу. Смена состояния без actor не приписывается пользователю; ID/поля удаления/конфигурации отдельно проверить |
| SCHEDULER_AUTORUN | Security 4698/4699/4702 и TaskScheduler Operational; registry Run/RunOnce через SACL | Создать/изменить/удалить тестовое задание и выбранный autorun-ключ; один канал не покрывает все механизмы автозапуска |
| AUDIT | Security 1102/4719, System/EventLog/состояние собственного reader | Очистить тестовый журнал/сменить политику. Потеря связи со сборщиком не доказывает злонамеренную остановку. Пропуски/переполнение должны диагностироваться отдельно |
| REMOTE_CONNECTION | Security 4624/4625 с LogonType, TerminalServices Operational; OpenSSH-канал при установленном SSH | Проверить RDP и неуспех; SSH не заявлять без установленного/проверенного источника. IP/TargetUser не считать доказанным actor |
| NETWORK_FIREWALL | Security, Windows Firewall/Network Operational; политики MPSSVC/Filtering Platform | Изменить тестовое правило firewall и сетевой параметр. Каналы/события и права уточнить на выбранном Server; соединение и изменение конфигурации различать |
| SOFTWARE | Application MsiInstaller 11707 и другие документированные Installer-события | Проверить MSI install/remove и отдельно EXE/portable/MSIX. MSI-журнал не доказывает охват всех установщиков; нужные дополнительные источники ещё определить |
| DEVICE_CONNECTION | Security 6416, Audit PNP Activity; дополнительные PnP/DeviceSetup-каналы по результатам | Отдельно мышь, принтер, сканер, накопитель, доступные физические/виртуальные подключения. Новое распознанное устройство не гарантирует событие каждого повторного подключения. Отключение не согласовано |

## Checkpoint/outbox: требуемая следующая реализация

Недостаточно publish→checkpoint без сохранения нормализованного сообщения:
при повторе после ошибки БД receivedAt/конфигурация могут измениться и вызвать
конфликт UUID. Следует атомарно сохранить неизменный envelope в JPA-outbox и
позицию чтения, затем публиковать outbox в Kafka с тем же UUID/содержимым до ack.
Ack брокера не равен записи потребителем в БД. Нужен backpressure при заполнении
outbox, без скрытого пропуска источника. Этот механизм здесь ещё не реализован.

EventRecordID переиспользуется после очистки журнала. Одного ID недостаточно:
нужна идентичность эпохи/контроль anchor и стабильный идентификатор события.
При oldest>checkpoint/смене anchor/сбросе newest фиксировать gap, не выдумывать
потерянные события; учитывать, что очистка может произойти между опросами.
Проверить перезапуск, очистку/переполнение, недоступность БД/брокера и повторную
доставку. Окончательная политика FAILED_LOGINS (Target SID/qualified name, окно,
повторы оповещения/восстановление) также требует проектирования, не подменять
её некорректным подсчётом actor или повторно доставленных ID.

Источники:
- [Advanced audit policy](https://learn.microsoft.com/en-us/windows-server/identity/ad-ds/plan/security-best-practices/advanced-audit-policy-configuration)
- [4625 и поля Subject/Target](https://learn.microsoft.com/windows/security/threat-protection/auditing/event-4625)
- [Command line auditing](https://learn.microsoft.com/en-us/windows-server/identity/ad-ds/manage/component-updates/command-line-process-auditing)
- [4657](https://learn.microsoft.com/en-us/previous-versions/windows/it-pro/windows-10/security/threat-protection/auditing/event-4657)
- [4663](https://learn.microsoft.com/en-us/previous-versions/windows/it-pro/windows-10/security/threat-protection/auditing/event-4663)
- [PNP](https://learn.microsoft.com/windows/security/threat-protection/auditing/audit-pnp-activity)
- [Installer](https://learn.microsoft.com/en-us/windows/win32/msi/event-logging)

## Реализованные исходники05.12 (обновление статуса)

WindowsAuditReader/WindowsProbe audit.ps1 получают batch32 oldest-first из трёх
каналов Security/System/Application. Политики и каналы не изменяются приложением.
Передача cursor только whitelist+число через environment фиксированного скрипта,
не исполняемый пользовательский текст. Ошибки доступа не превращаются в empty success.
Snapshot сверяет newest повторно, Java сравнивает anchor SHA256 и bounds, новые
ID после clear/overwrite получают новую epoch и persisted gap; затем повторно читается
retained диапазон. Один EventRecordID без epoch не считается уникальным.

V13 AuditCaptureService фиксирует envelope/checkpoint вместе, relay публикует
неизменную строку. Подробнее PROGRESS и kafka.md. Это уже исходники механизма,
предыдущее описание «ещё не реализован» устарело; PG/Windows всё ещё не проверены.
Первые batch читаются с retained oldest, не с текущего времени; возможен backlog.
Вызовы источника bounded8+1с/1MiB; слишком большой batch/XML отклоняется без усечения.
Нет гарантии восстановления записей, уже удалённых из Windows-журнала.

WindowsAuditNormalizer сопоставляет перечисленные в switch ID с14категориями,
недокументированные/нераспознанные ID пропускает с продвижением checkpoint.
Это осознанный allowlist, НЕ полный охват всех действий категории. Сохраняются только
выбранные EventData поля; Message/CommandLine/TaskContent/OldValue/NewValue/SDDL и
произвольный XML не сохраняются. XXE/DTD/external schema отключены. 4625 — отдельные
qualified targetAccount/subjectAccount; actor неизвестен. Domain неизвестен — цель
не объединяется с другими неизвестными. Времена нормализуются до микросекунд PostgreSQL.
6416 actor тоже неизвестен: системный reporter не физический инициатор подключения.

EventRuleService:4732 сверяет SID ЦЕЛЕВОЙ группы S-1-5-32-544, MemberSid — объект;
4672 не превращается в выдачу прав.4657 выбранный registry root/подключи (HKLM/HKU
aliases; HKCU без подтверждённого SID не разрешается автоматически).4663 выбранный
точный путь и AccessMask WriteData/AppendData/DELETE — факт использованного права,
не доказательство diff. Read access не вызывает FILE_CHANGED.1102/4719/6416 дают
EVENT без восстановления. Длинный objectId>255 заменяется стабильным object:SHA256,
полный объект остаётся в reason; hash не обеспечивает анонимизацию.

Фикстуры/JUnit проверяют нормализацию, границы/правила, XXE, отсутствие запрещённых
полей и gap-переходы; они не исполняют PowerShell/EventLog. Сценарий реального стенда:
[windows-audit-acceptance.md](windows-audit-acceptance.md).

Дополнительные PNP источники для каждого повторного подключения ещё НЕ выбраны.
scripts/windows/inspect-audit-channels.ps1 подготовлен для поиска событий кандидатов
на выбранной версии Server, без включения каналов/сбора Message/XML. Кандидаты не
подключены к reader и не выдаются за реализованный охват. Требование любых устройств,
включая мышь/принтер/сканер, остаётся открытым до такого выбора и испытаний.

Реализация Get-WinEvent сверена с [Microsoft PowerShell5.1](https://learn.microsoft.com/en-us/powershell/module/microsoft.powershell.diagnostics/get-winevent?view=powershell-5.1).
Subject/Target4625 сверены с [Microsoft4625](https://learn.microsoft.com/en-us/previous-versions/windows/it-pro/windows-10/security/threat-protection/auditing/event-4625).
