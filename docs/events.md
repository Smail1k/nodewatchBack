# Журнал аудита — HTTP-чтение

Статус: исходники добавлены 29.11.2026, сборка и запуск не подтверждены.
Используется AuditEvent/EventPage согласованного API `0.1.0-draft.2`.
Нет новых публичных форматов, миграций или вымышленных Windows-событий.

- `GET /api/v1/events` — период from/to обязателен, `[from,to)`, from раньше to.
- Фильтры category/outcome — точные enum; actor/object — буквальная подстрока
  без учёта регистра. Все условия AND. Неизвестные значения не совпадают
  с заданной подстрокой; `%` и `_` не являются шаблонами.
- page начинается с 0, size по умолчанию 50, максимум 200; order asc/desc,
  по умолчанию desc. Сортировка occurredAt, затем UUID в том же направлении.
- Ответ: serverTime, items, page, size, totalElements для всей выборки.
  Пустая страница допустима; при поступлении событий страницы не являются
  неизменяемым снимком между HTTP-запросами.
- `GET /api/v1/events/{id}` — исходное нормализованное событие или 404.
- Неизвестные/повторные параметры, неверный enum/UUID/период/страница — 400.
  Просмотр по ID не принимает query-параметры.
- Нужен bearer администратора: без него 401, при отказе БД 503.

EventController только адаптирует HTTP; EventQuery/EventPage — отдельные DTO.
EventReader выполняет чтение в readOnly-транзакции. AuditEventSpecifications
формирует Criteria-предикаты; JpaSpecificationExecutor выполняет запрос,
пагинацию и подсчёт. JSONB-функция извлекает поля аудита из payload.
Поиск подстроки выполняется через locate, а не через неэкранированный LIKE.
Возвращаемые payload проходят существующий строгий AuditEventCodec.

Общий обработчик ResponseStatusException исправлен: теперь сохраняет HTTP-статус,
включая 404, вместо прежней ошибочной подстановки 400. Ошибки приведения параметров
и Spring binding возвращают согласованное тело VALIDATION_ERROR.

Новые тесты написаны, но не запускались:

- EventControllerTest: запрет без входа, binding/defaults, неверные фильтры,
  повтор/неизвестный параметр, период и 404/400 для ID.
- AuditEventQueryIntegrationTest: настоящие JSONB/Criteria/PostgreSQL,
  `[from,to)`, AND/UNKNOWN, `%_` как литерал и сортировка одинакового времени
  по UUID через границу страницы. Требует отдельной NODEWATCH_TEST_DB_*,
  иначе отключён. Тестовые строки — фикстуры SQL-фильтров, не Windows-аудит.

Запуск после восстановления сборки: `./gradlew test` с переменными тестовой БД
из README. Проверки core и статическая сверка пакетов/импортов прошли;
полная сборка пока завершается на DNS Gradle до компиляции.
Не измерены производительность фильтрации JSONB и большие объёмы журнала.
CSV, автоматическая очистка и реальные Windows-источники ещё не завершены.

Основание: [Spring Data JPA Specifications](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html),
[PostgreSQL JSON](https://www.postgresql.org/docs/16/functions-json.html).
