# Домашнее задание 1. HTTP-сервис

**ФИО**:

**Группа**:

**Предметная область**:Покемоновские карточки

URL: `http://localhost:8080`

## Эндпоинты

**Карточки**
- `GET /cards` — список (`?rarity=`, `?name=`)
- `POST /cards` — создать `{name, type, rarity, art}`
- `GET /cards/{id}` — получить
- `PUT /cards/{id}` — обновить `{name, type, rarity, art}`
- `DELETE /cards/{id}` — удалить

**Игроки**
- `GET /players` — список (`?name=`)
- `POST /players` — создать `{name}`
- `GET /players/{id}` — получить
- `PUT /players/{id}` — переименовать `{name}`
- `DELETE /players/{id}` — удалить

**Казик**
- `GET /players/{id}/cards` — коллекция игрока
- `POST /players/{id}/draw` — выбить карточку (80% COMMON / 20% LEGENDARY)
```bash
docker compose up -d
mvn spring-boot:run               
```

Встроенный админ: логин `admin`, пароль `MincrafMonster30000`.

## Вход и регистрация

Все запросы, кроме `POST /auth/register`, требуют HTTP Basic (`curl -u логин:пароль ...`).

- `POST /auth/register` — `{login, password}`, роль всегда USER
- `GET /auth/me` — кто я

## Эндпоинты

**Карточки**
- `GET /cards` — список (`?rarity=`, `?name=`) — любой вошедший
- `POST /cards` — создать `{name, type, rarity, art}` — только ADMIN
- `GET /cards/{id}` — получить
- `PUT /cards/{id}` — обновить `{name, type, rarity, art}` — только ADMIN
- `DELETE /cards/{id}` — удалить — только ADMIN

**Игроки** (владелец — тот, кто создал; ADMIN видит всех)
- `GET /players` — публичный список (`?include=cards` — с коллекциями, USER видит только своих)
- `POST /players` — создать `{name}`
- `GET /players/{id}` — получить (`?include=cards`)
- `PUT /players/{id}` — переименовать `{name}`
- `DELETE /players/{id}` — удалить

**Казик** (только владелец игрока)
- `GET /players/{id}/cards` — коллекция игрока
- `POST /players/{id}/draw` — выбить карточку (80% COMMON / 20% LEGENDARY)
- `PUT /players/{id}/favorite` — избранная `{"cardId": 1}`
- `DELETE /players/{id}/favorite` — сбросить избранную
- `POST /players/{id}/transfer` — передать карточку `{"toPlayerId": .., "cardId": ..}` (от своего игрока любому)

**Админ**
- `GET /admin/users`, `GET /admin/users/{id}` — пользователи
- `PUT /admin/users/{id}/role` — `{"role":"ADMIN"}`
- `DELETE /admin/users/{id}` — удалить пользователя (вместе с игроками)
- `PUT /admin/players/{id}/owner` — `{"userId": 1}` — сменить владельца игрока

