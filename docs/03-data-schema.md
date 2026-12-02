# Пункт 3. Разработка схемы хранения данных

Документ описывает структуру БД маркетплейса ИИ-агентов: состав таблиц, назначение
полей, связи и принятые проектные решения.

- ER-диаграмма: [database_schema.puml](uml/database_schema.puml) · [database_schema.png](uml/database_schema.png)
- DDL (MySQL): [schema.sql](../sql/schema.sql)
- Бизнес-процессы: [business_processes.puml](uml/business_processes.puml) · [business_processes.png](uml/business_processes.png)

---

## 1. Общая модель

Предметная область — маркетплейс, где продавцы публикуют карточки ИИ-агентов,
покупатели тестируют их в песочнице, покупают доступ и оставляют отзывы.
Администратор верифицирует продавцов и модерирует контент.

Модель содержит **5 сущностей**:

| № | Таблица | Назначение |
|---|---|---|
| 1 | `users` | Пользователи: покупатели, продавцы, админы |
| 2 | `ai_agents` | Карточки ИИ-агентов |
| 3 | `orders` | Заказы, подписки, оплаты |
| 4 | `reviews` | Отзывы и рейтинги |
| 5 | `sandbox_sessions` | Сессии тестирования агентов в песочнице |

Центральная сущность — `ai_agents`. Она связана с продавцом (`users`), с продажами
(`orders`), с обратной связью (`reviews`) и с пробными запусками (`sandbox_sessions`).
`orders` выступает связующим звеном между покупателем и агентом, а также
источником права на отзыв.

**Принципиальное решение по заданию:** верификация продавца и модерация агента
реализованы **статусными полями** — `users.seller_verification_status` и
`ai_agents.moderation_status`. Отдельные таблицы `seller_verifications` и
`agent_moderation` не вводятся: это состояния одной и той же сущности, а не
самостоятельные объекты. Такой подход упрощает выборки каталога и не требует
дополнительных JOIN.

---

## 2. Описание таблиц

### 2.1. `users` — пользователи

Хранит все три роли в одной таблице. Роль определяется полем `role`.

| Поле | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, autoincrement | Идентификатор |
| `email` | VARCHAR(255) | UNIQUE, NOT NULL | Логин; уникален, хранится в нижнем регистре |
| `password_hash` | VARCHAR(255) | NOT NULL | Хеш пароля (bcrypt/Argon2), сам пароль не хранится |
| `role` | ENUM `UserRole` | NOT NULL | `BUYER` / `SELLER` / `ADMIN` |
| `seller_verification_status` | ENUM `VerificationStatus` | NULL | Статус верификации; `NULL` для не-продавцов |
| `full_name` | VARCHAR(150) | | Отображаемое имя |
| `phone` | VARCHAR(30) | | Контакт |
| `is_blocked` | BOOLEAN | NOT NULL | Блокировка аккаунта админом |
| `email_verified_at` | TIMESTAMPTZ | | Подтверждение e-mail |
| `created_at` | TIMESTAMPTZ | NOT NULL | Дата регистрации |
| `updated_at` | TIMESTAMPTZ | | Дата последнего изменения |

**Статусы верификации:** `NOT_SUBMITTED` → `PENDING` → `APPROVED` / `REJECTED`
(при отказе продавец может подать заявку повторно, статус возвращается в `PENDING`).

**Ограничение:** `CHECK (role = 'SELLER' OR seller_verification_status IS NULL)` —
статус верификации имеет смысл только для продавца.

**Индексы:** `(role)`, `(seller_verification_status)`, `LOWER(email)`.

---

### 2.2. `ai_agents` — карточки ИИ-агентов

| Поле | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK | Идентификатор |
| `seller_id` | BIGINT | FK → `users.id`, NOT NULL | Владелец карточки |
| `title` | VARCHAR(200) | NOT NULL | Название агента |
| `description` | TEXT | NOT NULL | Описание возможностей |
| `category` | VARCHAR(100) | NOT NULL | Отрасль / категория (для фильтра) |
| `price_model` | ENUM `PriceModel` | NOT NULL | `ONE_TIME` / `SUBSCRIPTION` / `PER_REQUEST` |
| `price` | NUMERIC(12,2) | NOT NULL, ≥ 0 | Цена |
| `moderation_status` | ENUM `ModerationStatus` | NOT NULL | `DRAFT` / `PENDING` / `APPROVED` / `REJECTED` |
| `rating_avg` | NUMERIC(3,2) | 0…5, по умолчанию 0 | Средний рейтинг (денормализация) |
| `moderation_comment` | TEXT | | Причина отклонения / замечания модератора |
| `moderated_by` | BIGINT | FK → `users.id` | Кто проверил |
| `moderated_at` | TIMESTAMPTZ | | Когда проверил |
| `is_published` | BOOLEAN | NOT NULL | Опубликована ли карточка в каталоге |
| `created_at` | TIMESTAMPTZ | NOT NULL | Дата создания |
| `updated_at` | TIMESTAMPTZ | | Дата изменения |

**Статусы модерации:** `DRAFT` (черновик продавца) → `PENDING` (отправлен на проверку)
→ `APPROVED` (опубликован) / `REJECTED` (отклонён с комментарием; можно исправить и
отправить заново).

**Почему `is_published` отдельно от `moderation_status`:** статус отвечает на вопрос
«одобрено ли», а `is_published` — «показывать ли сейчас». Продавец может снять
одобренную карточку с публикации, не начиная модерацию заново.

**`rating_avg` — денормализованное поле.** Считается как
`AVG(reviews.rating)` по опубликованным отзывам. Хранится в карточке, чтобы каталог
сортировался по рейтингу без группировки всех отзывов на каждый запрос. Согласованность
обеспечивает триггер `trg_recalc_agent_rating` (см. `schema.sql`).

**Индексы:** `(moderation_status, is_published)`, `(category, price)`,
`(rating_avg DESC)`, `(seller_id)` — под фильтры и сортировки каталога.

---

### 2.3. `orders` — заказы, подписки, оплаты

| Поле | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK | Идентификатор |
| `buyer_id` | BIGINT | FK → `users.id`, NOT NULL | Покупатель |
| `agent_id` | BIGINT | FK → `ai_agents.id`, NOT NULL | Купленный агент |
| `order_type` | ENUM `OrderType` | NOT NULL | `ONE_TIME` / `SUBSCRIPTION` |
| `amount` | NUMERIC(12,2) | NOT NULL, ≥ 0 | Сумма к оплате (фиксируется на момент заказа) |
| `status` | ENUM `OrderStatus` | NOT NULL | Статус заказа |
| `payment_id` | VARCHAR(100) | UNIQUE, NULL | Идентификатор платежа в биллинге |
| `paid_at` | TIMESTAMPTZ | | Момент оплаты |
| `access_granted_at` | TIMESTAMPTZ | | Момент выдачи доступа к агенту |
| `expires_at` | TIMESTAMPTZ | | Окончание подписки (только для `SUBSCRIPTION`) |
| `created_at` | TIMESTAMPTZ | NOT NULL | Дата создания |
| `updated_at` | TIMESTAMPTZ | | Дата изменения |

**Жизненный цикл статуса:**

```
CREATED → AWAITING_PAYMENT → PAID → ACTIVE → COMPLETED
                ↓                        ↓
            CANCELLED               REFUNDED
```

**Ключевые ограничения:**

- `CHECK (status IN ('CREATED','AWAITING_PAYMENT','CANCELLED') OR (payment_id IS NOT NULL AND paid_at IS NOT NULL))` —
  оплаченный заказ не может существовать без платёжных реквизитов. Это защита от
  рассинхронизации с биллингом.
- `CHECK (expires_at IS NULL OR order_type = 'SUBSCRIPTION')` — срок действия только у подписки.
- `payment_id UNIQUE` — повторная обработка вебхука платёжной системы не создаст дубль.

**Почему `amount` хранится в заказе:** цена агента может измениться после покупки.
Сумма должна остаться исторической, поэтому она копируется в заказ в момент оформления,
а не подтягивается из `ai_agents` при чтении.

**Индексы:** `(buyer_id, status)`, `(agent_id, status)`, `(payment_id)`.

---

### 2.4. `reviews` — отзывы и рейтинги

| Поле | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK | Идентификатор |
| `order_id` | BIGINT | FK → `orders.id`, **UNIQUE**, NOT NULL | Заказ, по которому отзыв |
| `buyer_id` | BIGINT | FK → `users.id`, NOT NULL | Автор |
| `agent_id` | BIGINT | FK → `ai_agents.id`, NOT NULL | Оцениваемый агент |
| `rating` | SMALLINT | NOT NULL, 1…5 | Оценка |
| `comment` | TEXT | | Текст отзыва |
| `status` | ENUM `ReviewStatus` | NOT NULL | `PENDING` / `PUBLISHED` / `REJECTED` |
| `moderated_by` | BIGINT | FK → `users.id` | Модератор |
| `moderated_at` | TIMESTAMPTZ | | Время проверки |
| `created_at` | TIMESTAMPTZ | NOT NULL | Дата создания |
| `updated_at` | TIMESTAMPTZ | | Дата изменения |

**`order_id UNIQUE` — ключевое ограничение.** Один отзыв на один заказ. Это
исключает накрутку рейтинга и делает связь `orders 1 — 0..1 reviews` строгой на
уровне БД, а не только в коде приложения.

**Дублирование `buyer_id` и `agent_id`.** Формально их можно получить через
`orders`, но они продублированы осознанно: это позволяет строить индексы
непосредственно под запросы «отзывы агента» и «отзывы покупателя» без JOIN с
`orders`. Целостность обеспечивается на уровне приложения при вставке
(`buyer_id` = `orders.buyer_id`, `agent_id` = `orders.agent_id`).

**Индексы:** `(agent_id, status)`, `(buyer_id)`, частичный `(status) WHERE status = 'PENDING'`
для очереди модерации.

---

### 2.5. `sandbox_sessions` — сессии тестирования

| Поле | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK | Идентификатор |
| `user_id` | BIGINT | FK → `users.id`, NOT NULL | Кто тестирует |
| `agent_id` | BIGINT | FK → `ai_agents.id`, NOT NULL | Что тестирует |
| `started_at` | TIMESTAMPTZ | NOT NULL | Начало сессии |
| `expires_at` | TIMESTAMPTZ | NOT NULL | Конец сессии (start + лимит времени) |
| `status` | ENUM `SandboxStatus` | NOT NULL | `ACTIVE` / `EXPIRED` / `CLOSED` |
| `requests_count` | INT | NOT NULL, ≥ 0 | Сколько запросов уже сделано |
| `max_requests` | INT | NOT NULL, > 0 | Лимит запросов для сессии |
| `last_request_at` | TIMESTAMPTZ | | Время последнего запроса |
| `closed_reason` | VARCHAR(100) | | `time_limit` / `request_limit` / `user_closed` |

**Ограничение:** `CHECK (expires_at > started_at)`.

**Два независимых лимита:** по времени (`expires_at`) и по числу запросов
(`requests_count` против `max_requests`). Сессия закрывается по любому из них.

**Автоматическое закрытие.** Частичный индекс `(expires_at) WHERE status = 'ACTIVE'`
обслуживает регулярную задачу `close_expired_sandbox_sessions()`, которая переводит
просроченные сессии в `EXPIRED`. Индекс частичный, потому что закрытые сессии
планировщику не нужны — он смотрит только на активные.

**Почему лимит `max_requests` хранится в сессии, а не берётся из карточки:** лимит
может зависеть от тарифа и меняться. Зафиксировав его при создании сессии, мы
гарантируем, что правила не изменятся на середине тестирования.

---

## 3. Связи между таблицами

| Связь | Кратность | Реализация | Смысл |
|---|---|---|---|
| `users` → `ai_agents` | 1 : 0..* | `ai_agents.seller_id` | Продавец размещает карточки |
| `users` → `ai_agents` | 0..1 : 0..* | `ai_agents.moderated_by` | Админ модерирует карточку |
| `users` → `orders` | 1 : 0..* | `orders.buyer_id` | Покупатель оформляет заказы |
| `ai_agents` → `orders` | 1 : 0..* | `orders.agent_id` | Агента покупают |
| `orders` → `reviews` | 1 : 0..1 | `reviews.order_id` UNIQUE | Заказ порождает не более одного отзыва |
| `users` → `reviews` | 1 : 0..* | `reviews.buyer_id` | Покупатель пишет отзывы |
| `ai_agents` → `reviews` | 1 : 0..* | `reviews.agent_id` | Агент получает отзывы |
| `users` → `reviews` | 0..1 : 0..* | `reviews.moderated_by` | Админ модерирует отзывы |
| `users` → `sandbox_sessions` | 1 : 0..* | `sandbox_sessions.user_id` | Пользователь тестирует |
| `ai_agents` → `sandbox_sessions` | 1 : 0..* | `sandbox_sessions.agent_id` | Агента тестируют |

**Логическая (не FK) связь:** `ai_agents.rating_avg` ← агрегат `reviews.rating`.
На диаграмме показана пунктирной зависимостью `<<derive>>`.

**Правила удаления (ON DELETE):**

- `ai_agents.seller_id` → `RESTRICT`: нельзя удалить продавца с карточками.
- `orders.buyer_id`, `orders.agent_id` → `RESTRICT`: история заказов неприкосновенна.
- `reviews.order_id` → `CASCADE`: удаление заказа уносит его отзыв.
- `sandbox_sessions.*` → `CASCADE`: сессии — вспомогательные данные.
- `moderated_by` → `SET NULL`: уход модератора не должен ломать записи.

---

## 4. Нормализация и осознанные денормализации

Схема приведена к **3-й нормальной форме**: атомарные атрибуты, нет частичных и
транзитивных зависимостей от ключа. Категория агента вынесена строкой в карточку —
отдельная таблица `categories` не нужна, так как у категории нет собственных
атрибутов; при необходимости (иерархия, справочник) она добавляется без изменения
остальных таблиц.

Денормализации сделаны намеренно, ради производительности чтения:

| Денормализация | Причина | Как поддерживается |
|---|---|---|
| `ai_agents.rating_avg` | Сортировка и фильтр каталога по рейтингу без агрегации | Триггер на `reviews` |
| `reviews.buyer_id`, `reviews.agent_id` | Индексы под «отзывы агента / покупателя» без JOIN | Приложение при вставке |
| `orders.amount` | Историческая цена на момент покупки | Копируется при создании заказа |

---

## 5. Соответствие бизнес-процессам

| № | Процесс | Таблицы | Ключевые операции |
|---|---|---|---|
| БП-1 | Регистрация и аутентификация | `users` | `INSERT users`, проверка `is_blocked`, RBAC по `role` |
| БП-2 | Верификация продавца | `users` | `UPDATE seller_verification_status` |
| БП-3 | Модерация карточки агента | `ai_agents` | `UPDATE moderation_status`, `is_published` |
| БП-4 | Поиск и фильтрация в каталоге | `ai_agents`, `reviews` | `WHERE moderation_status='APPROVED'`, сортировка по `price`/`rating_avg` |
| БП-5 | Тестирование в песочнице | `sandbox_sessions`, `ai_agents`, `users` | `INSERT` сессии, инкремент `requests_count`, cron-закрытие |
| БП-6 | Оформление, оплата, активация | `orders`, `ai_agents`, `users` | `INSERT orders`, `payment_id`, `access_granted_at` |
| БП-7 | Отзывы и пересчёт рейтинга | `reviews`, `orders`, `ai_agents` | `INSERT reviews`, триггер пересчёта `rating_avg` |

---

## 6. Примеры запросов

**Каталог с фильтрами и сортировкой (БП-4):**

```sql
SELECT a.id, a.title, a.category, a.price_model, a.price, a.rating_avg,
       COUNT(r.id) FILTER (WHERE r.status = 'PUBLISHED') AS reviews_count
  FROM ai_agents a
  LEFT JOIN reviews r ON r.agent_id = a.id
 WHERE a.moderation_status = 'APPROVED'
   AND a.is_published = TRUE
   AND a.category = :category
   AND a.price BETWEEN :min AND :max
 GROUP BY a.id
 ORDER BY a.rating_avg DESC, a.price ASC
 LIMIT :size OFFSET :offset;
```

**Пересчёт рейтинга после публикации отзыва (БП-7):**

```sql
UPDATE ai_agents
   SET rating_avg = COALESCE((
         SELECT ROUND(AVG(rating)::numeric, 2)
           FROM reviews
          WHERE agent_id = :agent_id AND status = 'PUBLISHED'
       ), 0.00)
 WHERE id = :agent_id;
```

**Закрытие просроченных сессий песочницы (БП-5, cron):**

```sql
UPDATE sandbox_sessions
   SET status = 'EXPIRED', closed_reason = 'time_limit'
 WHERE status = 'ACTIVE' AND expires_at < NOW();
```
