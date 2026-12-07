# Вход и обзор: первый HTTP-этап

Статус: исходники реализованы, Spring/MVC/PostgreSQL пока не проверены запуском.
DNS Gradle всё ещё блокирует полную сборку. Это не подтверждённая интеграция с клиентом.

## Первичная настройка

После сборки и настройки переменных PostgreSQL из README выполнить в локальном
интерактивном терминале:

```sh
java -jar build/libs/nodewatch-0.1.0-SNAPSHOT.jar --spring.profiles.active=provision-admin --spring.main.web-application-type=none
```

Команда создаёт одного администратора и закрывает контекст приложения.
Логин вводится с сохранением регистра, пароль (не короче 12 символов) и повтор
вводятся скрыто через System.console. Секрет не передаётся через argv или env.
Без настоящей консоли команда завершается ошибкой: запуск через Gradle/IDE
для этой операции не предполагается. Не включать одновременно профиль audit-kafka.
Повторный запуск не заменяет существующий пароль. Вставка атомарна и защищена
singleton PK; сброс/смена пароля пока не реализованы. Роль PostgreSQL и
администратор приложения — разные учётные записи.

PasswordEncoder Spring Security хранит версионированный PBKDF2-хеш с солью
(`pbkdf2@SpringSecurity_v5_8`), исходный пароль в БД не записывается.
Фактические затраты хеширования необходимо измерить на Windows-стенде.

## Маршруты

| Метод | Путь | Поведение |
| --- | --- | --- |
| POST | /api/v1/auth/login | JSON login/password → Bearer/accessToken/expiresAt/serverTime |
| POST | /api/v1/auth/logout | Отзыв текущего bearer-токена, 204; отозванный токен — 401 |
| GET | /api/v1/overview | Состояние из БД без подстановки метрик |
| GET | /api/v1/metrics/latest | Последнее измерение или sample=null/UNKNOWN |

На login не передавать старый Authorization: bearer-фильтр проверяет предъявленный
токен даже на публичном пути. Формат — `Authorization: Bearer <accessToken>`;
сессия действует 8 часов. Cookies, HTTP Basic и форма Spring-входа отключены,
контекст безопасности не сохраняется в HttpSession. CSRF выключен для этого
stateless API, использующего только явный bearer-заголовок.
Сетевой доступ требует TLS по общему контракту; каркас по умолчанию остаётся
на loopback HTTP 8080. Сертификаты/развёртывание TLS пока не подготовлены.

Проверку пароля выполняет DaoAuthenticationProvider/UserDetailsService.
BearerTokenAuthenticationFilter и локальный OpaqueTokenIntrospector обращаются
к сессиям PostgreSQL; внешний OAuth-сервер и доменная интеграция не требуются.
Неверный пароль/логин и неверная/истёкшая/отозванная сессия — JSON 401 без
раскрытия существования логина. Недоступность хранилища — JSON 503.
Ошибки содержат только code/message/requestId; пароли, токены и SQL не возвращаются.
Ответы сессии не кэшируются. Защита от перебора входа ещё требует отдельной реализации.

## Обзор и неизвестность

V5 создаёт metric_sample, service_observation и alert. Их наличие не означает,
что сборщики и движок правил уже реализованы.
Обзор выбирает последнее измерение по measured_at/id и оценивает его свежесть
по времени измерения. Без записи sample=null, lastMeasuredAt=null, state=UNKNOWN.
Ответ 200 не делает данные свежими. Имя хоста пока null: Mac не подставляется
вместо контролируемого Windows Server.

Список служб читается из configuration.services monitoring_settings; без настройки
он пуст. Выбранная служба без наблюдения имеет UNKNOWN и measuredAt=null.
Старое наблюдение сохраняет собственное время, которое клиент обязан учитывать.
activeAlertCount — реальный COUNT состояния ACTIVE в БД; 0 не доказывает,
что ещё не подключённый движок правил не обнаружил бы проблемы.
Индексированные JSON-образцы метрик должны записываться будущим сборщиком
строго по контракту; текущий HTTP-этап не создаёт фиктивных образцов.

`docs/api/examples/*.json` — иллюстрации контрактов, не захваченные HTTP-ответы.
Пример с activeAlertCount=0 соответствует пустой таблице оповещений.

## Проверки

SecurityConfigurationTest — MVC slice с mock AuthenticationManager/introspector:
успех/отказ входа, доступ без входа, истёкший токен, logout, 503 при отказе
хранилища, null/UNKNOWN и отсутствие cookie. Это не проверка реальной БД.
OverviewReaderTest — отсутствие измерений, отсутствие наблюдения выбранной
службы, граница 30 секунд и реальный вызов подсчёта оповещений (Mockito).

AuthIntegrationTest — opt-in SpringBootTest/MockMvc с настоящими Security,
PBKDF2/JPA и отдельной PostgreSQL. Задать NODEWATCH_TEST_DB_URL/USER/PASSWORD
и запустить `./gradlew test --tests '*AuthIntegrationTest'`. Нужна выделенная
тестовая БД без администратора; изменения данных откатываются, миграции остаются.
Тест создаёт администратора, проверяет защиту от повторной настройки, вход,
обзор, выход и отказ отозванному токену. Он не проверяет настоящий TCP/TLS.
Ни один новый Spring/JUnit/интеграционный тест пока не выполнен из-за DNS Gradle.

Основание: [Spring Security — DaoAuthenticationProvider](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html),
[opaque bearer](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/opaque-token.html).
