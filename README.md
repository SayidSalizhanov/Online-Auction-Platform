# Online Auction Platform

## Идея

Backend платформы онлайн-аукционов. Продавцы выставляют лоты с начальной ценой и временем окончания,
покупатели делают ставки. Система определяет победителя, обрабатывает конкурентные ставки через
distributed lock, автоматически закрывает аукционы по таймеру и ведёт историю торгов.

---

## Стек

| Слой             | Технология                              |
|------------------|-----------------------------------------|
| Runtime          | Java 21, Spring Boot 3.x                |
| Web              | Spring MVC (REST)                       |
| Security         | Spring Security + JWT                   |
| Persistence      | Spring Data JPA + PostgreSQL            |
| Cache            | Redis                                   |
| Messaging        | Apache Kafka                            |
| Scheduling       | Spring Scheduler                        |
| Миграции         | Liquibase                               |
| Контейнеризация  | Docker + Docker Compose                 |
| Документация     | SpringDoc OpenAPI                       |
| Тесты            | JUnit 5, Mockito, Testcontainers        |

---

## Архитектура

Layered Architecture с event-driven прослойкой. Ключевая особенность — distributed lock через Redis
при приёме ставки, чтобы исключить race condition при одновременных bid'ах на один лот.

```
Controller → Service → Repository
                ↓
          KafkaProducer → [topic] → KafkaConsumer
                ↓
           RedisCache (current bid, lock, countdown)
```

**Пакетная структура (by feature):**

```
com.example.auction
├── lot/
│   ├── LotController
│   ├── LotService
│   ├── LotRepository
│   └── domain/ (Lot, LotStatus, Category)
├── bid/
│   ├── BidController
│   ├── BidService
│   ├── BidRepository
│   └── domain/ (Bid)
├── auction/
│   ├── AuctionResultService
│   └── AuctionScheduler
├── user/
│   └── domain/ (User, Role)
├── notification/
│   └── NotificationConsumer
├── audit/
│   └── AuditConsumer
└── security/
    └── JwtService
```

---

## Domain Model

```
Lot {
  id, sellerId, title, description, categoryId,
  status (DRAFT → ACTIVE → COMPLETED | CANCELLED),
  startPrice, currentPrice, minBidStep,
  startAt, endAt,
  winnerId (nullable), winnerPrice (nullable),
  createdAt
}

Bid {
  id, lotId, bidderId, amount, placedAt, isWinning
}

Category {
  id, name, parentId (nullable — дерево категорий)
}

AuctionResult {
  id, lotId, winnerId, finalPrice, totalBids, createdAt
}
```

---

## Kafka Topics

| Topic                   | Producer           | Consumer                | Назначение                              |
|-------------------------|--------------------|-------------------------|-----------------------------------------|
| `lot.published`         | LotService         | NotificationConsumer    | лот выставлен — уведомить подписчиков   |
| `bid.placed`            | BidService         | AuditConsumer           | история всех ставок                     |
| `auction.ending.soon`   | AuctionScheduler   | NotificationConsumer    | за 5 минут до конца — предупреждение    |
| `auction.completed`     | AuctionScheduler   | AuctionResultService    | аукцион завершён — записать результат   |
| `auction.cancelled`     | LotService         | NotificationConsumer    | продавец отменил лот                    |

Retention: 30 дней. Партиции: 3. Consumer group per consumer.

---

## Redis

```
lot:current_bid:{lotId}     → Hash { amount, bidderId, updatedAt }
lot:bid_lock:{lotId}        → String "1", TTL 5s   — distributed lock на приём ставки
lot:watchers:{lotId}        → Set { userId, ... }  — кто "следит" за лотом
lot:ending_notified:{lotId} → String "1", TTL 10min — чтобы не слать уведомление дважды
rate:bid:{userId}           → Counter, TTL 60s      — макс. 30 ставок в минуту
```

---

## Ключевая логика — BidService

1. Проверить `rate:bid:{userId}` — rate limit
2. `SET lot:bid_lock:{lotId} 1 NX EX 5` — distributed lock
3. Загрузить лот из БД, проверить статус `ACTIVE` и `endAt > now()`
4. Сравнить `bid.amount` с `currentPrice + minBidStep` — ставка должна перекрывать минимальный шаг
5. Сохранить `Bid` в БД, обновить `Lot.currentPrice` и `Lot.winnerId`
6. Обновить `lot:current_bid:{lotId}` в Redis
7. Снять lock, опубликовать `bid.placed` в Kafka

При параллельных ставках — только один поток берёт lock, остальные получают `409 Conflict`
с предложением повторить попытку.

---

## AuctionScheduler

```java
@Scheduled(fixedDelay = 30_000)    // каждые 30 секунд
void closeExpiredAuctions()
    // лоты со статусом ACTIVE и endAt < now() → COMPLETED
    // публикует auction.completed → AuctionResultService записывает победителя
    // если ставок не было → статус CANCELLED (нет победителя)

@Scheduled(fixedDelay = 60_000)    // каждую минуту
void notifyEndingSoon()
    // лоты с endAt между now() и now()+5min, ещё не уведомлённые
    // SET lot:ending_notified:{lotId} 1 EX 600
    // публикует auction.ending.soon → NotificationConsumer

@Scheduled(fixedDelay = 3_600_000) // каждый час
void activateScheduledLots()
    // лоты с status=DRAFT и startAt < now() → ACTIVE
    // публикует lot.published
```

---

## Интересная бизнес-логика

**Автопролонгация (anti-sniping rule):** если ставка сделана в последние 2 минуты до конца аукциона,
`endAt` автоматически продлевается ещё на 2 минуты. Реализуется в `BidService` после успешной ставки.

**Дерево категорий:** `Category` с `parentId` — рекурсивный запрос через CTE в PostgreSQL для
получения всей ветки (`WITH RECURSIVE`). Сервис умеет вернуть полный путь категории и все дочерние
категории для фильтрации лотов.

**История ставок:** полный аудит всех `Bid` с пагинацией. Победная ставка помечается `isWinning=true`
при закрытии аукциона через `AuctionResultService`.

---

## REST API

```
AUTH
  POST   /api/v1/auth/register
  POST   /api/v1/auth/login
  POST   /api/v1/auth/refresh

LOTS (ROLE_SELLER)
  POST   /api/v1/lots                    — создать лот (статус DRAFT)
  PUT    /api/v1/lots/{id}               — редактировать (только DRAFT)
  POST   /api/v1/lots/{id}/publish       — перевести в ACTIVE (сразу или по startAt)
  DELETE /api/v1/lots/{id}               — отменить (только если нет ставок)
  GET    /api/v1/lots/my                 — мои лоты с фильтрацией по статусу

LOTS (PUBLIC)
  GET    /api/v1/lots                    — активные лоты (фильтр: категория, цена, сортировка)
  GET    /api/v1/lots/{id}              — детали лота + текущая цена из Redis
  GET    /api/v1/lots/{id}/bids         — история ставок (пагинация)
  POST   /api/v1/lots/{id}/watch        — подписаться на уведомления по лоту

BIDS (ROLE_BUYER)
  POST   /api/v1/lots/{id}/bids         — сделать ставку
  GET    /api/v1/bids/my                — мои ставки

RESULTS (PUBLIC)
  GET    /api/v1/lots/{id}/result       — результат завершённого аукциона

ADMIN
  GET    /api/v1/admin/lots             — все лоты, фильтрация, пагинация
  PUT    /api/v1/admin/lots/{id}/cancel — принудительная отмена
  GET    /api/v1/admin/stats            — статистика: лоты по статусам, объём торгов
  POST   /api/v1/admin/categories       — управление деревом категорий
```

---

## Технические задачи

- **Distributed lock** через Redis NX при конкурентных ставках (race condition prevention)
- **Anti-sniping rule** — автопролонгация `endAt` в рамках одной транзакции с ставкой
- **Recursive CTE** для дерева категорий (`WITH RECURSIVE`)
- **Optimistic locking** (`@Version`) на `Lot` при обновлении `currentPrice`
- **Idempotent consumer** в `AuctionResultService` — дедупликация по `lotId` в `auction_results`
- **Specification API** для фильтрации лотов (категория, диапазон цен, статус)
- **Rate limiting** через Redis counter + AOP аннотация `@RateLimit`

---

## Docker Compose

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: auction_db
      POSTGRES_USER: auction
      POSTGRES_PASSWORD: secret
    ports: ["5432:5432"]

  redis:
    image: redis:7-alpine
    ports: ["6379:6379"]

  zookeeper:
    image: confluentinc/cp-zookeeper:7.5.0
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181

  kafka:
    image: confluentinc/cp-kafka:7.5.0
    depends_on: [zookeeper]
    ports: ["9092:9092"]
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092

  app:
    build: .
    depends_on: [postgres, redis, kafka]
    ports: ["8080:8080"]
```