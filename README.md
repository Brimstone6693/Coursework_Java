# AgentHub — курсовая работа

Маркетплейс ИИ-агентов: продавцы публикуют карточки агентов, покупатели
находят их в каталоге, тестируют в песочнице, покупают доступ и оставляют отзывы.
Администратор верифицирует продавцов и модерирует карточки и отзывы.

**Состав:** бэкенд на Java, **6 таблиц** в БД, **7 автоматизированных
бизнес-процессов**, серверные страницы.

**Сборка:** вручную — `javac` и `java`. Скриптов сборки в проекте нет.
Maven — опционально, `pom.xml` приложен.

**Документы проекта:** пояснительная записка — `Kursovaya_Otchet.docx`,
ER- и activity-диаграммы — `docs/uml/`, описание схемы БД — `docs/03-data-schema.md`,
снимки экранов — `screenshots/`.

---

## 1. Что нужно для сборки

| Компонент | Где взять | Зачем |
|---|---|---|
| JDK 8 или новее | `javac -version` | компилятор и JVM |
| `lib/mysql-connector-j-8.4.0.jar` | лежит в проекте | JDBC-драйвер MySQL, **единственная** внешняя библиотека |
| MySQL / MariaDB | сервер БД | хранение данных |

Импорты — только из JDK, никаких сервлетов и сторонних фреймворков:

| Пакет | Назначение |
|---|---|
| `com.sun.net.httpserver` | встроенный HTTP-сервер (модуль `jdk.httpserver`) |
| `java.sql` | JDBC: соединение, запросы |
| `java.security`, `javax.crypto` | PBKDF2-хеширование паролей |
| `java.time` | даты и таймеры |
| `java.util`, `java.io`, `java.net` | коллекции, ввод-вывод, URL |

Нет `servlet-api`, `jstl`, Spring — поэтому нет Tomcat и WAR.

---

## 2. Подготовка базы данных

MySQL должен быть запущен. Команда выполняется один раз:

**Windows (cmd или PowerShell):**

```bat
C:\xampp\mysql\bin\mysql.exe -u root < sql\schema.sql
```

**Linux / macOS:**

```bash
mysql -u root -p < sql/schema.sql
```

Скрипт создаёт базу `agenthub`, 6 таблиц, индексы и представление `v_catalog`.
**Внимание:** `sql/schema.sql` начинается с `DROP DATABASE IF EXISTS agenthub` —
старая база будет удалена.

Если root без пароля (как в XAMPP), уберите `-p`.
Другая база или пароль — задаются при запуске приложения (раздел 8).

---

## 3. Сборка и запуск

### 3.1. Вручную (основной способ)

Сборка — одна команда. Флаг `-sourcepath src` заставляет `javac` собрать все
классы, которые нужны `App`, поэтому перечислять 22 файла не требуется.

**Windows (cmd / PowerShell):**

```bat
javac -encoding UTF-8 -sourcepath src -cp "lib\mysql-connector-j-8.4.0.jar" -d out src\agenthub\App.java
java -cp "out;lib\mysql-connector-j-8.4.0.jar" agenthub.App
```

**Linux / macOS:**

```bash
mkdir -p out
javac -encoding UTF-8 -sourcepath src -cp lib/mysql-connector-j-8.4.0.jar -d out src/agenthub/App.java
java -cp "out:lib/mysql-connector-j-8.4.0.jar" agenthub.App
```

Разделитель в classpath: `;` в Windows, `:` в Linux/macOS — это единственное
различие команд.

Приложение печатает адрес и демо-доступы; откройте **http://localhost:8080/**
Демо-данные создаются автоматически при первом запуске, если каталог пуст.
Остановить — `Ctrl+C`.

Разбор команды:

| Параметр | Смысл |
|---|---|
| `-encoding UTF-8` | исходники и сообщения на русском |
| `-sourcepath src` | где искать остальные классы проекта |
| `-cp lib/...jar` | драйвер MySQL на этапе компиляции |
| `-d out` | каталог для `.class` |
| `src/agenthub/App.java` | точка входа, остальное подтянется само |
| `java -cp "out:...jar"` | классы проекта + драйвер во время работы |

Другой порт:

```bash
java -Dport=8081 -cp "out:lib/mysql-connector-j-8.4.0.jar" agenthub.App
```

### 3.2. Через Maven (альтернатива)

В проекте есть `pom.xml`; исходники подключены как `src` через `sourceDirectory`.
Нужен установленный Maven и интернет при первой сборке (скачивание драйвера и плагинов).

```bash
mvn compile exec:java     # собрать и сразу запустить
```

или собрать исполняемый jar вместе с драйвером:

```bash
mvn package
java -jar target/agenthub.jar
```

Остановить — `Ctrl+C`. Порт задаётся так:
`java -Dport=8081 -jar target/agenthub.jar`.

### 3.3. В IntelliJ IDEA

1. **File → Open** → папка проекта.
2. Правый клик по `src` → **Mark Directory as → Sources Root**.
3. **File → Project Structure → Libraries → + → Java** →
   `lib/mysql-connector-j-8.4.0.jar` → Add to module.
4. Открыть `src/agenthub/App.java`, нажать зелёный треугольник у `main`.

База данных готовится командой из раздела 2 — до запуска.

---

## 4. Демо-доступы

| Роль | Логин | Пароль |
|---|---|---|
| Покупатель | `buyer@agenthub.ru` | `buyer123` |
| Продавец | `seller@agenthub.ru` | `seller123` |
| Администратор | `admin@agenthub.ru` | `admin123` |

---

## 5. Структура проекта

22 Java-файла по слоям. Скриптов сборки нет — только исходники, `pom.xml`,
SQL и драйвер.

```
Coursework_Java/
├── src/agenthub/
│   ├── App.java                 точка входа: маршруты, планировщик, обработка ошибок
│   ├── Config.java              порт и параметры подключения к БД
│   │
│   ├── db/
│   │   ├── Db.java              соединение, запросы, вставка с ключом
│   │   └── Values.java          чтение значений из результата запроса
│   │
│   ├── web/
│   │   ├── Web.java             параметры, cookies, ответы, переадресация
│   │   ├── Auth.java            сессии, PBKDF2, проверка ролей
│   │   └── Html.java            каркас страницы, форматирование, CSS
│   │
│   ├── service/
│   │   ├── CatalogService.java  БП-4: поиск, фильтры, сортировка, пагинация
│   │   ├── SandboxService.java  БП-5: сессии, лимиты, авто-закрытие
│   │   ├── OrderService.java    БП-6: заказ, оплата, выдача доступа
│   │   ├── ReviewService.java   БП-7: отзывы, модерация, пересчёт рейтинга
│   │   ├── SellerService.java   БП-2/3: заявка, карточки продавца
│   │   ├── ModerationService.java БП-2/3: очереди и решения администратора
│   │   ├── Audit.java           журнал действий (audit_log)
│   │   └── DemoData.java        демонстрационные данные
│   │
│   ├── pages/
│   │   ├── AuthPages.java       вход, регистрация, выход
│   │   ├── CatalogPages.java    каталог, карточка агента
│   │   ├── SandboxPages.java    страница песочницы
│   │   ├── OrderPages.java      оформление, оплата, «Мои заказы», отзыв
│   │   ├── SellerPages.java     кабинет продавца
│   │   └── AdminPages.java      админ-панель
│   │
│   └── util/AppException.java   ошибка бизнес-правила с текстом для пользователя
│
├── pom.xml                      необязательная сборка через Maven
├── sql/schema.sql               6 таблиц, ограничения, индексы, представление
├── lib/mysql-connector-j-8.4.0.jar
├── screenshots/                 снимки экранов
└── README.md
```

**Правило зависимостей:** `pages` → `service` → `db`; `web` и `util` используют все.
Страницы не содержат SQL, сервисы не знают про HTTP.

---

## 6. База данных — 6 таблиц

| Таблица | Назначение |
|---|---|
| `users` | покупатели, продавцы, администраторы; статус верификации |
| `ai_agents` | карточки агентов; статус модерации, рейтинг |
| `orders` | заказы, оплата, выдача доступа |
| `reviews` | отзывы; `UNIQUE(order_id)` — один отзыв на заказ |
| `sandbox_sessions` | тестовые сессии: время и число запросов |
| `audit_log` | журнал действий: кто и когда изменил статус |

Ограничения БД дублируют правила кода: `chk_agents_published`, `chk_orders_paid`,
`chk_reviews_rating`, `chk_sandbox_period`, `chk_users_verification`.

---

## 7. Семь бизнес-процессов

| № | Процесс | Где реализован | Таблицы |
|---|---|---|---|
| БП-1 | Регистрация и вход | `AuthPages`, `Auth` | `users` |
| БП-2 | Верификация продавца | `SellerPages`, `SellerService`, `ModerationService` | `users` |
| БП-3 | Модерация карточки агента | `SellerService`, `ModerationService`, `AdminPages` | `ai_agents` |
| БП-4 | Поиск и фильтрация в каталоге | `CatalogService`, `CatalogPages` | `ai_agents`, `reviews` |
| БП-5 | Тестирование в песочнице | `SandboxService`, `SandboxPages`, `App` (планировщик) | `sandbox_sessions` |
| БП-6 | Оформление, оплата, активация | `OrderService`, `OrderPages` | `orders`, `ai_agents` |
| БП-7 | Отзывы и пересчёт рейтинга | `ReviewService`, `OrderPages`, `AdminPages` | `reviews`, `orders` |

Что автоматизировано:

- **пароли** — PBKDF2 с солью (120 000 итераций), в БД только хеш;
- **каталог** — только `APPROVED` + `is_published`, продавец не заблокирован;
  сортировка из белого списка, значения — параметрами;
- **песочница** — 15 минут и 6 запросов; просроченные сессии закрывает фоновая
  задача раз в минуту, а не браузер;
- **оплата** — при успехе заказ `ACTIVE`, фиксируются `payment_id`, `paid_at`,
  `access_granted_at`; отказ шлюза оставляет заказ неоплаченным;
- **рейтинг** — пересчитывается одним UPDATE при публикации отзыва;
- каждое изменение статуса пишется в `audit_log`.

---

## 8. Настройки

По умолчанию: порт `8080`, база `agenthub` на `127.0.0.1:3306`, `root` без пароля.
Меняются тремя способами: параметр `-D`, переменная окружения или `Config.java`.

| Настройка | Параметр `-D` | Переменная | По умолчанию |
|---|---|---|---|
| Порт | `port` | `AGENTHUB_PORT` | 8080 |
| Адрес БД | `db.url` | `AGENTHUB_DB_URL` | `jdbc:mysql://127.0.0.1:3306/agenthub...` |
| Пользователь | `db.user` | `AGENTHUB_DB_USER` | `root` |
| Пароль | `db.password` | `AGENTHUB_DB_PASSWORD` | пусто |

Пример — MySQL с паролем:

```bash
java -Ddb.password=secret -cp "out:lib/mysql-connector-j-8.4.0.jar" agenthub.App
```

---

## 9. Проверка

Приложение прогнано по всем сценариям на реальной MySQL (все проверки прошли):

- каталог: 4 карточки, поиск, фильтр по категории, сортировка, пагинация;
- вход и регистрация: верный и неверный пароль, занятый e-mail, повторная заявка;
- песочница: 6 запросов исчерпывают лимит, сессия закрывается, таймер и счётчик;
- заказ → оплата → «Активен» → «Завершить» → отзыв уходит на модерацию;
- отзыв по активному заказу отклоняется;
- админ: одобрение карточки (сразу в каталоге), публикация отзыва
  (рейтинг пересчитан), верификация нового продавца;
- отклонение карточки с комментарием и повторная отправка на модерацию;
- покупателю админ-панель недоступна (403).

Сборка проверена ручной командой из раздела 3.1 на чистом каталоге `out`
(22 исходника → 24 класса) и на JDK 21; код совместим с JDK 8.

---

## 10. Скриншоты

| Экран | Файл |
|---|---|
| Каталог | [screenshots/01-catalog.png](screenshots/01-catalog.png) |
| Карточка агента | [screenshots/02-agent.png](screenshots/02-agent.png) |
| Мои заказы | [screenshots/03-orders.png](screenshots/03-orders.png) |
| Песочница | [screenshots/04-sandbox.png](screenshots/04-sandbox.png) |
| Кабинет продавца | [screenshots/05-seller.png](screenshots/05-seller.png) |
| Админ-панель | [screenshots/06-admin.png](screenshots/06-admin.png) |

---

## 11. Если не работает

### `javac: command not found` / `javac не является внутренней командой`

Установите JDK (не JRE) и добавьте `bin` в `PATH`. Проверка: `javac -version`.

### `mysql: command not found`

Добавьте `bin` MySQL в `PATH` или вызывайте клиент по полному пути, например
`C:\xampp\mysql\bin\mysql.exe`. Проверка: `mysql --version`.

### `Access denied for user 'root'@'localhost'`

У root есть пароль. Для создания базы используйте `-p` (MySQL спросит пароль),
для приложения передайте его: `java -Ddb.password=ваш_пароль -cp ... agenthub.App`.

### Приложение печатает «НЕ УДАЛОСЬ ПОДКЛЮЧИТЬСЯ К БАЗЕ ДАННЫХ»

Проверьте по порядку: MySQL запущен → база создана (раздел 2) → логин и пароль
совпадают с настройками. Адрес и причина печатаются в консоли.

### `Address already in use: bind`

Порт 8080 занят (например, Tomcat). Запустите на другом порту:

```bash
java -Dport=8081 -cp "out:lib/mysql-connector-j-8.4.0.jar" agenthub.App
```

и откройте `http://localhost:8081/`.

### `error: cannot find symbol` при компиляции

Не указан драйвер в `-cp` или запуск идёт не из папки проекта. Проверьте, что
`lib/mysql-connector-j-8.4.0.jar` существует, и повторите команду целиком.

### `mvn: command not found`

Maven не установлен — используйте ручную сборку из раздела 3.1, она не требует
ничего, кроме JDK.

### `Could not resolve dependencies` в Maven

Нет доступа в интернет. Снова используйте ручную сборку — все нужные
библиотеки уже лежат в `lib/`.

### Каталог пустой

Демо-данные создаются только при пустой таблице `ai_agents`. Если карточки
удалены специально — выполните команду из раздела 2 заново (база пересоздастся).

### Кракозябры вместо русского текста

Исходники должны быть в UTF-8. При компиляции обязателен `-encoding UTF-8`,
при запуске — `-Dfile.encoding=UTF-8`. Если правила файлы в IDE, проверьте
кодировку (UTF-8 без BOM).

---

## 12. Документация и отчёт

| Файл | Что внутри |
|---|---|
| `Kursovaya_Otchet.docx` | пояснительная записка |
| `docs/uml/database_schema.puml`, `.png` | ER-диаграмма: 6 таблиц и связи |
| `docs/uml/business_processes.puml`, `.png` | activity-диаграмма: 7 процессов |
| `docs/03-data-schema.md` | описание полей, связей и ограничений |
| `screenshots/` | снимки экранов приложения |

Более ранняя версия на сервлетах и JSP осталась в истории git (предыдущий коммит).
Актуальный код — то, что лежит в `src/`.
