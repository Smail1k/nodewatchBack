# NodeWatch backend

Наблюдение за одним Windows Server: Java/Spring → PostgreSQL → клиент Kotlin/Compose.
Backend собирает метрики, состояния служб и события Windows. В проекте есть
14 операций API, правила оповещений, очистка истории и шаблон Windows-службы.
Данные API защищены bearer-сессией. Для HTTPS предусмотрен профиль `tls`.

Исходники и тесты скомпилированы на Java 21 с локальными зависимостями.
Полная сборка Gradle, интеграция с PostgreSQL и Kafka, сетевое подключение клиента
и приёмка на Windows Server остаются открытыми.
См. [инструкцию запуска](dev/runbook.md) и [сценарий проверки Windows](docs/windows-audit-acceptance.md).

## Основа

- Java 21, Spring Boot 3.5.16, Gradle Wrapper 8.14.2.
- Spring Boot, MVC, Security, Data JPA/Hibernate, Flyway; PostgreSQL JDBC управляется BOM Spring Boot.
- Core/Context обеспечивают контейнер и внедрение зависимостей, ORM — интеграцию Hibernate.
- Spring Test/Boot Test — тестовый контекст и MVC-проверки, JUnit/Mockito — проверки сервиса.
- Spring Kafka подключён для согласованного потока «сборщик → Kafka → обработчик аудита»;
  публикация/обработка и запись аудита реализованы в коде, но запуск пока не проверен.
  Настройка и проверки описаны в [docs/kafka.md](docs/kafka.md).
- Flyway управляет схемой; Hibernate только проверяет её (`ddl-auto=validate`).
  Open EntityManager in View отключён; транзакции задаются в сервисах.
- Версия PostgreSQL и версия Windows Server пока не выбраны.
- `src/main/java/ru/nodewatch` — приложение, конфигурация, независимая логика.
- Пакеты слоёв: `controller` (HTTP), `service` (логика/транзакции),
  `dto` (отдельные модели), `repository` (Spring Data), `entity` (JPA).
  `web` содержит общую обработку HTTP-ошибок/валидации, `security` — адаптеры безопасности,
  `audit` — кодек и Kafka-приёмник. Сервисы и DTO в контроллеры не вкладываются.
- `src/main/resources/db/migration` — последовательные миграции Flyway.
- `src/test/java` — проверки общей логики и HTTP-безопасности.
- `docs/api/openapi.json` — единственный предлагаемый источник контракта API.
- `docs/` — контракт, развёртывание и сценарии проверки.
- `scripts/check-core.sh` — проверка независимой логики без скачивания зависимостей.

Технический выбор версий сделан при создании каркаса; ранее он не был утверждён.
Совместимость Java 21 и Gradle 8 с выбранной веткой Spring описана в
[официальных требованиях](https://docs.spring.io/spring-boot/3.5/system-requirements.html).
Gradle Wrapper JAR извлечён из установленного Gradle 8.14.2;
стандартные Apache-2.0 launcher-скрипты взяты из локального проекта `board`.
Для первой полной сборки требуется доступ к services.gradle.org и Maven Central.

Стиль: UTF-8, четыре пробела в Java, два в JSON/YAML/Markdown, настройки в `.editorconfig`.
Автоматический Java-форматтер пока не настроен. Checkstyle не активирован.

## Сборка и проверки

Установить JDK 21 и указать `JAVA_HOME`. На macOS, например:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./gradlew clean check bootJar
./scripts/check-core.sh
```

На Windows в PowerShell с JDK 21 в `JAVA_HOME`:

```powershell
.\gradlew.bat clean check bootJar
```

`check` включает JUnit-проверки сессий, аудита, запрета анонимного доступа и `coreTest`.
`scripts/check-core.sh` компилирует только независимую логику с `--release 21`
и запускает те же проверки `DomainChecks`. Она не проверяет Spring и БД.

При блокировке Gradle доступна дополнительная проверка с явно подготовленным
локальным списком JAR: `python3 scripts/check-cached-java.py --classpath-file /path/to/classpath`.
В файле — пути JAR через системный разделитель classpath; скрипт не разрешает
версии/транзитивные зависимости вместо Gradle. Все main/test компилируются JDK21,
запускаются DomainChecks/JUnit без opt-in PostgreSQL/Kafka. Лог и SHA256 состава —
`build/reports/cached-java/`. Успех этой проверки не создаёт bootJar и не подтверждает
совместимость разрешённого Gradle dependency graph, HTTP/TLS или Windows.


`SessionRepositoryIntegrationTest` проверяет JPA/Hibernate на отдельной тестовой
PostgreSQL. Для включения задать `NODEWATCH_TEST_DB_URL`, `NODEWATCH_TEST_DB_USER`
и `NODEWATCH_TEST_DB_PASSWORD`, затем запустить `./gradlew test`.
Использовать только выделенную тестовую БД: Flyway применяет миграции;
изменения данных внутри тестов откатываются. Без URL эти тесты пропускаются.

Синтаксическая проверка контракта установленным Postman CLI:

```sh
postman spec lint docs/api/openapi.json --issueType syntax --no-report-events -o json
```

В текущей среде после результата линтера CLI аварийно завершается на обращении
к Keychain; до исправления среды эта команда не считается полностью пройденной.

## База и запуск каркаса

Нужна отдельная PostgreSQL, доступная backend. Из `psql` под администратором БД:

```sql
CREATE ROLE nodewatch LOGIN;
\password nodewatch
CREATE DATABASE nodewatch OWNER nodewatch;
```

Пароль вводится интерактивно. Это роль БД, а не администратор приложения.
Задать переменные `NODEWATCH_DB_URL`, `NODEWATCH_DB_USER`, `NODEWATCH_DB_PASSWORD`
по [.env.example](.env.example). Spring не загружает `.env` автоматически:
переменные задаются в окружении процесса/IDE. Не включать реальные секреты в команду,
историю shell, клиент или систему контроля версий.

```sh
./gradlew bootRun
# Или после bootJar:
java -jar build/libs/nodewatch-0.1.0-SNAPSHOT.jar
```

Flyway применяет `V1__foundation.sql`: таблицы единственного администратора и настроек.
Начальные логин/пароль автоматически не создаются;
первичная настройка и HTTP-маршруты описаны в [docs/auth.md](docs/auth.md).
Отсутствие обязательных настроек БД или недоступность PostgreSQL препятствует запуску;
автономное накопление при отказе БД пока не реализовано и не обещано.
По умолчанию сервер слушает только `127.0.0.1:8080`.
Сетевое подключение клиента и TLS будут подготовлены на этапе интеграции.

## API и дальнейшая разработка

Контракт [OpenAPI](docs/api/openapi.json), [семантика](docs/api/README.md)
и [CSV](docs/api/csv.md) версии `0.1.0-draft.2` **согласованы с frontend для реализации**.
Никакие категории аудита не исключены. Тестовые значения на Mac не заменяют
наблюдение Windows Server.

Установка/удаление службы Windows пока не подготовлены: сначала требуется выбрать
механизм регистрации, служебную учётную запись, поставку runtime и версию Server.
Проверяемые условия развёртывания перечислены в [deployment.md](docs/deployment.md).

Транзакционные CPU/RAM-правила и автоматическая очистка добавлены в исходниках,
но не проверены с БД; ограничения и тесты — [docs/B3-B4.md](docs/B3-B4.md).

05.12: DISK_LOW/SERVICE_STOPPED,5начальных правил и crash CSV-spool добавлены
в исходниках; подробности — docs/B3-B4.md. Предлагаемая Windows-поставка —
[deploy/windows/README.md](deploy/windows/README.md), матрица аудита —
[docs/AUDIT_SOURCES.md](docs/AUDIT_SOURCES.md). Полная сборка/БД/Windows не подтверждены.
