# Место сад

Веб-приложение для заявлений, родителей, оплаты и прогноза DJL.

## Структура

- `frontend/` — React + Vite. Компоненты и страницы в `src/features/`, общий HTTP-клиент в `src/api/`, общие компоненты в `src/components/`, стили в `src/styles/`.
- `backend/` — Spring Boot, REST API, PostgreSQL, миграции Flyway, DJL и тесты. Внутри Java-пакета: `controller`, `service`, `repository`, `domain`, `dto`, `security`, `config`, `forecast`.
- `desktop/` — сохранённый старый JavaFX-клиент, отдельная программа.
- `android-client/` — Android-клиент на Java для КР №4; использует backend REST API из КР №3.
- `scripts/` — запуск, остановка и проверенная сборка сайта.
- `docs/` — документация и сохранённые экспорты данных.

## Запуск сайта

Нужен Docker. Настройки сервера хранятся в корневом `.env` (пример — `.env.example`). Секреты во фронтенд не передаются.

```sh
./scripts/start.sh
```

Открыть http://localhost:8080. Docker собирает React, затем включает результат в Spring Boot. PostgreSQL и кеш DJL остаются в именованных томах при обновлении приложения.

Чтобы перенести сохранённую Excel-выгрузку в таблицу заявлений Android-клиента, после запуска Docker выполните один раз:

```sh
python3 scripts/import_database_export.py
```

Скрипт читает `docs/exports/database_export.xlsx`, сопоставляет родителей и заявления, а повторный запуск не создаёт дубликаты.

Остановка без удаления базы:

```sh
./scripts/stop.sh
```

## Разработка React

При работающем backend:

```sh
cd frontend
npm ci
npm run dev
```

Vite откроет адрес http://localhost:5173 и передаст запросы `/api` на порт 8080. Страницы кабинета и оплаты находятся на `/` и `/checkout.html`; прежние ссылки на оплату сохраняются.

## Сборка и тесты

Нужны Node.js 22.12+ и Java 21+, Maven.

```sh
./scripts/build.sh
```

Отдельные команды: `npm --prefix frontend test`, `npm --prefix frontend run build`, `mvn -f backend/pom.xml clean verify`. Перед Maven нужна сборка React: backend берёт публичные файлы из `frontend/dist`, исходники JS/JSX в Java-ресурсах больше не дублируются. Итог: `backend/target/kindergarten-backend-1.0.0.jar`.

Подробности API, DJL и оплаты — `backend/README.md`. Кнопка тестовой оплаты проверяет API Bybit и явно сообщает, что деньги не списывались. Настоящая оплата подтверждается только сервером.

## Android-приложение

Откройте `android-client` в Android Studio. Сначала запустите backend через `./scripts/start.sh`, затем используйте Android Emulator: debug API по умолчанию доступен по `http://10.0.2.2:8080/api/`. Подробная инструкция по SDK, телефону, сборке APK и функциям — [android-client/README.md](android-client/README.md).

Назначение каждого исходного файла: [docs/PROJECT-FILES.txt](docs/PROJECT-FILES.txt).
