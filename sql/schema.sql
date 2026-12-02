-- ============================================================================
--  AgentHub — маркетплейс ИИ-агентов. Схема базы данных (MySQL 8 / MariaDB 10.4+)
--  Курсовая работа: 6 таблиц, 7 автоматизированных бизнес-процессов.
--
--  Запуск:  mysql -u root < sql/schema.sql
-- ============================================================================

DROP DATABASE IF EXISTS agenthub;
CREATE DATABASE agenthub CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE agenthub;

-- ----------------------------------------------------------------------------
-- 1. users — покупатели, продавцы, администраторы.
--    Верификация продавца хранится статусом в этой же таблице (отдельная
--    таблица не нужна — это состояние пользователя, а не отдельная сущность).
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id                         INT AUTO_INCREMENT PRIMARY KEY,
    email                      VARCHAR(255) NOT NULL,
    password_hash              VARCHAR(255) NOT NULL,
    role                       ENUM('BUYER','SELLER','ADMIN') NOT NULL DEFAULT 'BUYER',
    seller_verification_status ENUM('NOT_SUBMITTED','PENDING','APPROVED','REJECTED') NULL,
    full_name                  VARCHAR(150) NOT NULL,
    phone                      VARCHAR(30)  NULL,
    company                    VARCHAR(150) NULL,
    inn                        VARCHAR(12)  NULL,
    is_blocked                 TINYINT(1)   NOT NULL DEFAULT 0,
    created_at                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                 DATETIME     NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    -- статус верификации имеет смысл только для продавца
    CONSTRAINT chk_users_verification
        CHECK (role = 'SELLER' OR seller_verification_status IS NULL)
) ENGINE = InnoDB;

CREATE INDEX idx_users_role   ON users (role);
CREATE INDEX idx_users_verify ON users (seller_verification_status);

-- ----------------------------------------------------------------------------
-- 2. ai_agents — карточки ИИ-агентов.
--    Модерация — статус moderation_status; публикация — флаг is_published.
-- ----------------------------------------------------------------------------
CREATE TABLE ai_agents (
    id                 INT AUTO_INCREMENT PRIMARY KEY,
    seller_id          INT           NOT NULL,
    title              VARCHAR(200)  NOT NULL,
    description        TEXT          NOT NULL,
    category           VARCHAR(100)  NOT NULL,
    price_model        ENUM('ONE_TIME','SUBSCRIPTION','PER_REQUEST') NOT NULL DEFAULT 'ONE_TIME',
    price              DECIMAL(12,2) NOT NULL,
    moderation_status  ENUM('DRAFT','PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'DRAFT',
    rating_avg         DECIMAL(3,2)  NOT NULL DEFAULT 0.00,
    moderation_comment VARCHAR(500)  NULL,
    moderated_by       INT           NULL,
    moderated_at       DATETIME      NULL,
    is_published       TINYINT(1)    NOT NULL DEFAULT 0,
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME      NULL,
    CONSTRAINT fk_agents_seller    FOREIGN KEY (seller_id)    REFERENCES users (id),
    CONSTRAINT fk_agents_moderator FOREIGN KEY (moderated_by) REFERENCES users (id),
    CONSTRAINT chk_agents_price CHECK (price >= 0),
    CONSTRAINT chk_agents_rating CHECK (rating_avg BETWEEN 0 AND 5),
    -- опубликовать можно только одобренную карточку
    CONSTRAINT chk_agents_published
        CHECK (is_published = 0 OR moderation_status = 'APPROVED')
) ENGINE = InnoDB;

CREATE INDEX idx_agents_seller  ON ai_agents (seller_id);
CREATE INDEX idx_agents_catalog ON ai_agents (moderation_status, is_published);
CREATE INDEX idx_agents_cat     ON ai_agents (category, price);
CREATE INDEX idx_agents_rating  ON ai_agents (rating_avg);

-- ----------------------------------------------------------------------------
-- 3. orders — заказы, подписки, оплаты.
-- ----------------------------------------------------------------------------
CREATE TABLE orders (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    buyer_id          INT           NOT NULL,
    agent_id          INT           NOT NULL,
    order_type        ENUM('ONE_TIME','SUBSCRIPTION') NOT NULL DEFAULT 'ONE_TIME',
    amount            DECIMAL(12,2) NOT NULL,
    status            ENUM('CREATED','AWAITING_PAYMENT','PAID','ACTIVE','COMPLETED','CANCELLED','REFUNDED')
                      NOT NULL DEFAULT 'CREATED',
    payment_id        VARCHAR(100)  NULL,
    paid_at           DATETIME      NULL,
    access_granted_at DATETIME      NULL,
    expires_at        DATETIME      NULL,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME      NULL,
    CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users (id),
    CONSTRAINT fk_orders_agent FOREIGN KEY (agent_id) REFERENCES ai_agents (id),
    CONSTRAINT uq_orders_payment UNIQUE (payment_id),
    CONSTRAINT chk_orders_amount CHECK (amount >= 0),
    -- оплаченный заказ обязан иметь платёжные реквизиты
    CONSTRAINT chk_orders_paid
        CHECK (status IN ('CREATED','AWAITING_PAYMENT','CANCELLED')
               OR (payment_id IS NOT NULL AND paid_at IS NOT NULL))
) ENGINE = InnoDB;

CREATE INDEX idx_orders_buyer ON orders (buyer_id, status);
CREATE INDEX idx_orders_agent ON orders (agent_id, status);

-- ----------------------------------------------------------------------------
-- 4. reviews — отзывы и рейтинги.
--    UNIQUE(order_id) — один отзыв на один заказ (защита от накрутки).
-- ----------------------------------------------------------------------------
CREATE TABLE reviews (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    order_id     INT          NOT NULL,
    buyer_id     INT          NOT NULL,
    agent_id     INT          NOT NULL,
    rating       TINYINT      NOT NULL,
    comment      TEXT         NULL,
    status       ENUM('PENDING','PUBLISHED','REJECTED') NOT NULL DEFAULT 'PENDING',
    moderated_by INT          NULL,
    moderated_at DATETIME     NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reviews_order    FOREIGN KEY (order_id)     REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_buyer    FOREIGN KEY (buyer_id)     REFERENCES users (id),
    CONSTRAINT fk_reviews_agent    FOREIGN KEY (agent_id)     REFERENCES ai_agents (id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_moderator FOREIGN KEY (moderated_by) REFERENCES users (id),
    CONSTRAINT uq_reviews_order UNIQUE (order_id),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB;

CREATE INDEX idx_reviews_agent ON reviews (agent_id, status);
CREATE INDEX idx_reviews_buyer ON reviews (buyer_id);

-- ----------------------------------------------------------------------------
-- 5. sandbox_sessions — тестовые сессии агентов.
--    Два независимых лимита: время (expires_at) и число запросов.
-- ----------------------------------------------------------------------------
CREATE TABLE sandbox_sessions (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    user_id        INT          NOT NULL,
    agent_id       INT          NOT NULL,
    started_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at     DATETIME     NOT NULL,
    status         ENUM('ACTIVE','EXPIRED','CLOSED') NOT NULL DEFAULT 'ACTIVE',
    requests_count INT          NOT NULL DEFAULT 0,
    max_requests   INT          NOT NULL DEFAULT 6,
    last_request_at DATETIME    NULL,
    closed_reason  VARCHAR(50)  NULL,
    CONSTRAINT fk_sandbox_user  FOREIGN KEY (user_id)  REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_sandbox_agent FOREIGN KEY (agent_id) REFERENCES ai_agents (id) ON DELETE CASCADE,
    CONSTRAINT chk_sandbox_period CHECK (expires_at > started_at),
    CONSTRAINT chk_sandbox_requests CHECK (requests_count >= 0 AND max_requests > 0)
) ENGINE = InnoDB;

CREATE INDEX idx_sandbox_user   ON sandbox_sessions (user_id, agent_id, status);
CREATE INDEX idx_sandbox_expiry ON sandbox_sessions (expires_at, status);

-- ----------------------------------------------------------------------------
-- 6. audit_log — журнал действий. Обеспечивает прослеживаемость
--    автоматизированных процессов: кто и когда изменил статус.
-- ----------------------------------------------------------------------------
CREATE TABLE audit_log (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    actor_id    INT          NULL,
    action      VARCHAR(50)  NOT NULL,
    entity_type VARCHAR(30)  NOT NULL,
    entity_id   INT          NULL,
    details     VARCHAR(500) NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB;

CREATE INDEX idx_audit_entity ON audit_log (entity_type, entity_id);
CREATE INDEX idx_audit_action ON audit_log (action, created_at);

-- ----------------------------------------------------------------------------
-- Представление каталога: опубликованные агенты с числом отзывов.
-- Используется в БП-4 «Поиск и фильтрация».
-- ----------------------------------------------------------------------------
CREATE VIEW v_catalog AS
SELECT a.id, a.seller_id, a.title, a.description, a.category, a.price_model,
       a.price, a.rating_avg, a.created_at,
       u.full_name AS seller_name,
       (SELECT COUNT(*) FROM reviews r
         WHERE r.agent_id = a.id AND r.status = 'PUBLISHED') AS reviews_count
  FROM ai_agents a
  JOIN users u ON u.id = a.seller_id
 WHERE a.moderation_status = 'APPROVED'
   AND a.is_published = 1
   AND u.is_blocked = 0;
