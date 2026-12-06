# Домашняя библиотека на Spring Boot
[![CI](https://github.com/xoAge/library-spring/actions/workflows/ci.yml/badge.svg)](https://github.com/xoAge/library-spring/actions/workflows/ci.yml)

REST API для учёта домашней библиотеки: 
книги и авторы хранятся в PostgreSQL, доступ к данным через Spring Data JPA.
Приложение и база запускаются одной командой через Docker Compose, 
каждый pull request проверяется тестами в GitHub Actions.

Это переработка консольного проекта [library](https://github.com/xoAge/library) (чистый JDBC) на Spring. 
Переход шёл в четыре этапа:

1. Spring Boot + `JdbcTemplate`: пул соединений и Flyway настраиваются автоконфигурацией, 
DAO получают зависимости через конструктор.
2. Spring Data JPA: сущности вместо ручного маппинга строк, репозитории вместо DAO, 
исправлена проблема N+1.
3. REST API вместо консольного меню: контроллеры, DTO, единый формат ошибок, валидация запросов.
4. Docker и Docker Compose, тесты на трёх уровнях, CI на GitHub Actions, пагинация, документация Swagger.

## Технологии

- Java 21, Maven
- Spring Boot 4: Spring Web MVC, Spring Data JPA (Hibernate), Jakarta Validation
- PostgreSQL, HikariCP, Flyway - миграции схемы (Hibernate только проверяет схему: `ddl-auto=validate`)
- springdoc-openapi - документация API и Swagger UI
- JUnit 5, Mockito, MockMvc, Testcontainers
- Docker, Docker Compose, GitHub Actions
- Spring Security, JWT (Nimbus, HS256), BCrypt: регистрация, вход, роли USER и ADMIN

## Быстрый старт через Docker

Нужен только [Docker Desktop](https://www.docker.com/products/docker-desktop/).

**1.** Создать файл `.env` с паролем базы из образца:

```
cp .env.example .env
```

(в Windows: `copy .env.example .env`). 
Нужны четыре переменные: `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_USERNAME`, 
`ADMIN_PASSWORD`. Как сгенерировать `JWT_SECRET`, написано в разделе Безопасность.

**2.** Запустить приложение и базу:

```
docker compose up --build
```

При первом запуске Flyway создаст таблицы и добавит начальные данные (7 книг 4 авторов). 
Данные хранятся в томе Docker и сохраняются между перезапусками.

**3.** Открыть:

- Swagger UI: http://localhost:8080/swagger-ui.html
- список книг: http://localhost:8080/books

Остановить: `Ctrl+C` или `docker compose down`. 
Команда `docker compose down -v` дополнительно удаляет том, то есть все данные базы.

## API

### Книги

| Метод | Адрес | Что делает | Успех |
|---|---|---|---|
| `GET` | `/books` | все книги | `200` |
| `GET` | `/books?title=мастер` | поиск по части названия, без учёта регистра | `200` |
| `GET` | `/books?author=булгаков` | поиск по части имени автора | `200` |
| `GET` | `/books/{id}` | одна книга | `200` |
| `POST` | `/books` | добавить книгу | `201` |
| `PATCH` | `/books/{id}` | изменить переданные поля, остальные остаются как были | `204` |
| `DELETE` | `/books/{id}` | удалить книгу | `204` |

Пример тела для `POST /books`:

```json
{
  "title": "Мастер и Маргарита",
  "authorId": 1,
  "year": 1967,
  "isbn": "978-5-17-000000-0"
}
```

Ответ:

```json
{
  "id": 8,
  "title": "Мастер и Маргарита",
  "author": "Михаил Булгаков",
  "year": 1967,
  "isbn": "978-5-17-000000-0"
}
```

### Авторы

| Метод | Адрес | Что делает | Успех |
|---|---|---|---|
| `GET` | `/authors` | все авторы по алфавиту | `200` |
| `GET` | `/authors/stats` | авторы с количеством книг, включая авторов без книг | `200` |
| `POST` | `/authors` | добавить автора, тело `{ "name": "..." }` | `201` |

### Ошибки

Ошибки возвращаются в стандартном формате Problem Details (RFC 9457):

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "неверные данные в запросе",
  "instance": "/books",
  "errors": {
    "title": "название не должно быть пустым",
    "year": "год не раньше 1450"
  }
}
```

| Код | Когда |
|---|---|
| `400` | не прошла валидация, неверный JSON, id не числом |
| `401` | нет токена, он неверный или истёк; неверное имя или пароль при входе |
| `403` | токен верный, но действие доступно только `ADMIN` |
| `404` | нет книги или автора с таким id |
| `409` | повтор ISBN или имени автора |

## Безопасность

Доступ защищён Spring Security и JWT. 
Сессий нет: после входа клиент получает токен и присылает его в каждом запросе.

### Кто что может

| Действие | Аноним | USER | ADMIN |
| --- | --- | --- | --- |
| `GET /books`, `GET /authors` и их подадреса | да | да | да |
| `POST`, `PATCH`, `DELETE` на `/books` и `/authors` | `401` | `403` | да |
| `POST /auth/register`, `POST /auth/login` | да | да | да |
| любой другой адрес | `401` | да | да |

Новые эндпоинты по умолчанию закрыты. 
Чтобы открыть, правило нужно добавить в `SecurityConfig`.

### Регистрация и вход

| Метод | Адрес | Что делает | Успех |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | создать пользователя с ролью `USER` | `201` |
| `POST` | `/auth/login` | получить токен | `200` |

Тело обоих запросов:

```
{ "username": "anna", "password": "password123" }
```

Имя: 3-50 символов (латиница, цифры, `_ . -`). Пароль: 8-72 символа. 
Роль через API не задать: регистрация всегда создаёт `USER`.

Ответ входа:

```
{ "accessToken": "eyJ...", "tokenType": "Bearer", "expiresIn": 3600 }
```

Токен передаётся в заголовке `Authorization: Bearer <токен>` 
и действует 60 минут (`app.jwt.ttl-minutes`).

### Первый администратор

При старте приложение создаёт администратора из `ADMIN_USERNAME` и `ADMIN_PASSWORD` в `.env`, 
если такого пользователя ещё нет. 
Существующего пользователя оно не меняет. 
Если сменить пароль в `.env` после первого запуска, в базе он не обновится. 
Для учебной среды начать заново можно командой `docker compose down -v`.

### Секрет подписи

`JWT_SECRET` должен быть не короче 32 байт, иначе приложение не запустится. 
Сгенерировать (PowerShell):

```
$b = New-Object byte[] 48; 
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

Секрет хранится в `.env` и в репозиторий не попадает. 
Для тестов используется отдельный тестовый секрет в `src/test/resources/config/application.properties`. 
Если сменить `JWT_SECRET`, все выданные токены перестанут действовать.

### Swagger

В Swagger UI нажмите **Authorize** и вставьте токен из `/auth/login`, 
только сам токен, без слова `Bearer`. 
Методы POST, PATCH и DELETE помечены замком. Если токен истёк, 
а он остался в окне Authorize, то даже `GET` вернёт `401`: нажмите **Logout** в этом окне.

### Как это устроено

- Пароли хранятся только как BCrypt-хэш (таблица `users`, миграция `V4`), 
сам пароль нигде не сохраняется.
- Неверное имя и неверный пароль дают один и тот же ответ `401`, 
чтобы нельзя было узнать, существует ли имя.
- Токен подписан HS256. Содержит имя (`sub`), роль (`role`) и срок действия. 
Подделанные, просроченные токены и токены с алгоритмом `none` отвергаются, 
это проверяют тесты.

### Ограничения (проект учебный)

- Роль записана в токене. Если сменить роль в базе, 
старый токен действует со старой ролью до истечения срока.
- Выйти досрочно нельзя: токен не отзывается, он просто истекает. Refresh-токенов нет.
- Нет защиты от перебора паролей (rate limiting) и подтверждения почты. 
Регистрация открыта для всех.
- BCrypt учитывает первые 72 байта пароля: кириллица занимает 2 байта на символ.
- Токен передаётся открытым текстом. В реальной эксплуатации нужен HTTPS.

## Тесты

```
./mvnw verify
```

(в Windows: `.\mvnw.cmd verify`). 
Для интеграционных тестов должен быть запущен Docker: 
Testcontainers сам поднимает PostgreSQL в контейнере, локальная база не нужна.

| Уровень | Инструменты | Что проверяется |
|---|---|---|
| Unit | JUnit 5, Mockito | логика `LibraryService` с моками репозиториев |
| Веб-слой | `@WebMvcTest`, MockMvc | HTTP-коды, JSON, пагинация, валидация, ошибки |
| Интеграционные | `@SpringBootTest`, Testcontainers | весь путь HTTP -> контроллер -> сервис -> JPA -> PostgreSQL, миграции Flyway, ограничения базы |
| Безопасность (веб-слой) | `@WebMvcTest`, Spring Security Test | кто что может: аноним, USER, ADMIN; ответы 401 и 403 |
| Безопасность (интеграционные) | `@SpringBootTest`, Testcontainers | регистрация, вход, BCrypt в базе, поддельные и просроченные токены |

GitHub Actions запускает сборку и все тесты на каждый push в `main` 
и на каждый pull request; мерж в `main` возможен только при зелёной проверке.

## Запуск из IDE

1. Поднять только базу: `docker compose up -d db` (она будет доступна на порту `15432`).
2. В конфигурации запуска `LibrarySpringApplication` задать переменные окружения:
```
DB_PASSWORD=пароль_из_.env;
JWT_SECRET=секрет_из_.env;
ADMIN_USERNAME=admin;
ADMIN_PASSWORD=пароль_админа;
SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:15432/library_spring
```

3. Запустить `LibrarySpringApplication`.
   Пароль в репозитории не хранится: в `application.properties` стоит `${DB_PASSWORD}`, 
   файл `.env` добавлен в `.gitignore`.
