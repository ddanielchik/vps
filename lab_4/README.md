# Лабораторная работа №4

- Обеспечить межсервисное взаимодействие где это возможно через Kafka/RabbitMQ.
- Добавить уведомления с помощью Kafka/RabbitMQ (минимум 3 брокера, сделать несколько топиков, настроить репликацию).
- Добавить микросервис для загрузки и получения файлов.
- Все микросервисы должны соответствовать принципам Clean Architecture.

## Что реализовано в лабораторной №4

| Требование | Как работает |
| --- | --- |
| Межсервисный обмен через Kafka | Сервис визитов и заказов записывает события в PostgreSQL вместе с бизнес-операцией. Задача `OrderCreatedRelay` отправляет их в Kafka и удаляет из очереди после подтверждения. Синхронные проверки прав, цены и владельца фото выполняются по HTTP, поскольку результат нужен до сохранения. |
| Уведомления | `notification-service` читает три топика и сохраняет уведомления. Повтор события не создаёт дубликат. `GET /api/v1/notifications` выбирает уведомления для текущего пользователя. |
| Файлы | `file-service` сохраняет содержимое JPEG и PNG до 10 МБ в S3. В своей PostgreSQL базе хранит имя, ключ объекта S3, владельца и статус публикации. После создания отзыва Kafka сообщает сервису, что его фото можно показать посетителям. |
| Clean Architecture | Предметные модели и правила находятся в `domain`, сценарии в `application`, а их интерфейсы для внешних операций в `application.port`. В `adapter` находятся HTTP-контроллеры, работа с хранилищем, внешние клиенты и Kafka. Пакеты `config` содержат настройки Spring и связывание компонентов. |

В `user-service` смотри `UserAccounts` и `R2dbcAccountStore`. В `menu-service` — `MenuCatalog` и `JpaMenuCatalog`. В `visit-order-service` — `OrderWorkflow`, `VisitWorkflow` и `ReviewService`. Gateway, Config Server и Eureka выполняют инфраструктурные задачи.

### Топики Kafka

| Топик | В какой момент публикуется | Кто обрабатывает |
| --- | --- | --- |
| `orders.created` | Заказ сохранён | Уведомление клиенту его визита, официантам и барменам |
| `orders.preparing` | Бармен взял заказ в работу | Уведомление клиенту его визита и официантам |
| `visits.closed` | Официант закрыл визит | Уведомление клиенту его визита и официантам |
| `reviews.published` | Клиент сохранил отзыв с фото | Файловый сервис открывает фото для гостей |

Compose запускает три брокера `kafka-1`, `kafka-2` и `kafka-3` в режиме KRaft. У каждого свой том, у каждого топика три реплики. Для записи требуется минимум две синхронные реплики, а отправитель ждёт подтверждения Kafka с `acks=all`.

## Общие условия задания

Использовать стабильные версии фреймворков, библиотек, языков. При написании придерживаться языковым конвенциям [Java](https://www.oracle.com/java/technologies/javase/codeconventions-contents.html), [Kotlin](https://kotlinlang.org/docs/coding-conventions.html).

Следовать принципам разработки ПО, таким к SOLID, DRY, KISS и др.

При разработке использовать git feature branching strategy. При выборе имен для коммитов необходимо придерживаться [conventional commits](https://www.conventionalcommits.org/en/v1.0.0/).

Код должен быть покрыт модульными и интеграционными тестами с помощью testcontainers и junit-jupiter-api, берём лучше [отсюда](https://se.ifmo.ru/courses/testing), ещё можно зайти [сюда](https://docs.google.com/presentation/d/1tcPapWwmrAb0Ju88OILOAiOShcTVbHrvw9ZFii2bLpI/edit?usp=sharing). Минимальный общий процент покрытия кода тестами 70%.

Всё должно запускаться через docker compose.

## Функциональность из лабораторной работы №3

| Что | Где |
| --- | --- |
| `POST /api/v1/auth/login` проверяет email и пароль. Успешный вход выдаёт JWT на 30 минут. | [`AuthController`](user-service/src/main/kotlin/ru/severnoyesiyanieback/user/adapter/http/AuthController.kt), [`AuthService`](user-service/src/main/kotlin/ru/severnoyesiyanieback/user/adapter/service/AuthService.kt). |
| Пароли хранятся как хэши PBKDF2. API возвращает только данные профиля и токен при входе. | [`UserService`](user-service/src/main/kotlin/ru/severnoyesiyanieback/user/adapter/service/UserService.kt), [`UserResponse`](user-service/src/main/kotlin/ru/severnoyesiyanieback/user/adapter/http/dto/UserResponse.kt), [миграция Flyway](user-service/src/main/resources/db/migration/V3__add_password_hash.sql). |
| Только активный `LORD` создаёт пользователей, меняет их данные и статус и управляет меню. Каждый вошедший пользователь может читать свой профиль. | `SecurityConfig` в [`user-service`](user-service/src/main/kotlin/ru/severnoyesiyanieback/user/config/SecurityConfig.kt) и [`menu-service`](menu-service/src/main/kotlin/ru/severnoyesiyanieback/menu/config/SecurityConfig.kt). |
| Заказ привязан к визиту клиента. `CLIENT` оформляет заказ в свой визит, `WAITER` — в выбранный открытый визит, `WORKER` берёт заказ в работу. | [`OrderController`](visit-order-service/src/main/kotlin/ru/severnoyesiyanieBack/adapter/http/OrderController.kt), [`OrderService`](visit-order-service/src/main/kotlin/ru/severnoyesiyanieBack/adapter/service/OrderService.kt). |
| Клиент видит свои визиты, сотрудники видят все. Официант может поменять номер стола и закрыть визит. | [`VisitController`](visit-order-service/src/main/kotlin/ru/severnoyesiyanieBack/adapter/http/VisitController.kt), [`VisitService`](visit-order-service/src/main/kotlin/ru/severnoyesiyanieBack/adapter/service/VisitService.kt). |
| Подпись и срок действия JWT проверяет Spring Security. Бизнес-сервисы читают текущую роль и статус аккаунта при защищённых запросах. | [`JwtKeys`](security-support/src/main/kotlin/ru/severnoyesiyanieback/security/JwtKeys.kt), [`SecurityConfig` сервиса визитов и заказов](visit-order-service/src/main/kotlin/ru/severnoyesiyanieBack/config/SecurityConfig.kt). |

Архитектура наследуется из [лабораторной №2](../lab_2/README.md). Публичный API имеет префикс `/api/v1` и доступен через Gateway. Внутренние Feign-запросы используют `/internal/v1` в сети Compose. Эти маршруты не опубликованы через Gateway.

## Роли и доступ

| Роль | Доступ |
| --- | --- |
| Гость | Посмотреть меню и войти. |
| `CLIENT` | Посмотреть свой профиль, открыть свой визит, задать предпочтения и заказать в свой открытый визит. Читать свои визиты и заказы. |
| `WAITER` | Смотреть визиты и заказы, оформлять заказы для открытых визитов клиентов, менять номер столика и закрывать визит. |
| `WORKER` | Смотреть визиты и заказы, взять заказ в работу через `POST /api/v1/orders/{orderId}/start`. |
| `LORD` | Создавать, просматривать и блокировать пользователей, управлять меню, просматривать визиты и заказы. |

При создании заказа JWT определяет, кто отправил запрос. `visitId` указывает, к какому визиту привязать заказ. Если заказ оформляет официант, сервер сохраняет его ID в `waiterId`. Когда бармен берёт заказ, сервер записывает его ID в `workerId`. Второй бармен получает `409`, если заказ уже взят.

## Запуск

Понадобится Docker Desktop. В каталоге `lab_4` создай локальный `.env`. Сгенерируй ключ командой `openssl rand -hex 32` и подставь результат. Для пароля супервайзера используй от 15 до 128 символов.

```dotenv
LAB3_JWT_SECRET='вставь результат openssl'
LAB3_LORD_EMAIL=lord@example.com
LAB3_LORD_PASSWORD='вставь свою парольную фразу'
```

```bash
cd lab_4
docker compose -p lab4 up -d --build
docker compose -p lab4 ps
```

При первом запуске `LordBootstrap` создаёт учётку `LORD` с указанным email. При повторном запуске с тем же email сохраняется текущий пароль. Проверь, что порты `8080` и `8761` свободны, если до этого запускала вторую лабораторную.

Открой [Swagger](http://localhost:8080/swagger-ui/index.html). После запуска дождись регистрации в [Eureka](http://localhost:8761) и обновления списка сервисов у клиентов. Это может занять около минуты. Остановить стенд с сохранением базы можно командой `docker compose -p lab4 down`.

## Проверка в Swagger

При входе выбери **Пользователи → POST /api/v1/auth/login**, передай email и пароль и скопируй `accessToken`. Для вызова защищённой ручки вставь токен в **Authorize** в нужной спецификации. При смене роли замени токен.

1. **Зайди гостем.** В спецификации «Меню» выполни `GET /api/v1/menu`. Ответ `200`. Попробуй `POST /api/v1/users` без токена. Ответ `401`.
2. **Создай три учётки.** Войди под `LORD` и вызови `POST /api/v1/users` с телом ниже. Затем повтори с другими email и ролями `WAITER` и `WORKER`. Ожидается `201`. Ответ содержит `idUser` и роль.
3. **Открой визит и сделай заказ.** Войди как `CLIENT`. В «Посещения и заказы» отправь `POST /api/v1/visits` с `clientId` этой учётки и `tableNumber`. Затем в `POST /api/v1/orders` передай `idVisit` из ответа и позиции из меню. Ожидается `201`.
4. **Дозакажи как официант.** Войди как `WAITER`. `GET /api/v1/visits` покажет визиты. Отправь `POST /api/v1/orders` с тем же `visitId`. Ответ `201` содержит ID вошедшего официанта в `waiterId`. Оба заказа видны в `GET /api/v1/orders`.
5. **Возьми заказ как бармен.** Войди как `WORKER`. Выбери `idOrder` из `GET /api/v1/orders` и вызови `POST /api/v1/orders/{orderId}/start`. Ответ `200` содержит ID бармена в `workerId`.
6. **Проверь запреты.** С токеном `CLIENT` создание пользователя возвращает `403`. Попытка другого клиента заказать в чужой визит тоже возвращает `403`. С токеном `WORKER` создание заказа возвращает `403`, а меню доступно гостю.

Пример создания клиента:

```json
{
  "name": "Анна",
  "email": "anna@example.com",
  "password": "test customer password phrase",
  "role": "CLIENT"
}
```

Пример открытия визита:

```json
{
  "clientId": 2,
  "tableNumber": 5
}
```

Пример создания заказа:

```json
{
  "visitId": 1,
  "items": [
    { "menuItemId": 1, "quantity": 2 }
  ]
}
```

### Уведомления и отзывы

1. Создай заказ под `CLIENT`. В разделе **Уведомления** выполни `GET /api/v1/notifications`. После обработки события появится «Заказ принят».
2. В разделе **Посещения и заказы** под `WORKER` выполни `POST /api/v1/orders/{orderId}/start`. Затем верни токен клиента в разделе **Уведомления** и дождись «Заказ начали готовить».
3. В разделе **Файлы** под `CLIENT` выполни `POST /api/v1/files`. Выбери JPEG или PNG в поле `file` и скопируй `id` из ответа. До публикации отзыва этот файл доступен только владельцу.
4. Вернись в **Посещения и заказы** и под `WAITER` закрой визит через `POST /api/v1/visits/{id}/close`. Чтобы оставить отзыв, замени токен на токен клиента и отправь в `POST /api/v1/reviews` ID закрытого визита, оценку от 1 до 5, комментарий и при желании `photoId`.

   ```json
   {
     "visitId": 1,
     "rating": 5,
     "comment": "Обслуживание понравилось",
     "photoId": "c3758bd1-cde5-4179-9fef-5a67aa4b144e"
   }
   ```

5. Выйди из авторизации Swagger. `GET /api/v1/reviews` покажет отзыв гостю. После обработки события `GET /api/v1/files/{fileId}` отдаст фото без токена. Повторная попытка оставить отзыв на тот же визит вернёт `409`.

### Проверка хранения фотографий

Локальный Compose поднимает SeaweedFS с S3 API. Бакет называется `review-photos`. Фотографии доступны через `file-service`, который проверяет права доступа. При обновлении стенда сервис импортирует старые фото из тома `files-data`, сохраняя их UUID и отметки публикации. Том монтируется для чтения.

После загрузки через Swagger посмотри имя и ключ объекта в PostgreSQL.

```bash
docker compose -p lab4 exec files-db psql -U files -d files \
  -c 'SELECT id, file_name, object_key, published FROM photos;'
```

### Проверка репликации

```bash
docker compose -p lab4 exec kafka-1 /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka-1:9092 --describe
docker compose -p lab4 stop kafka-1
```

У топиков должно быть `ReplicationFactor: 3`. После остановки брокера создай новый заказ и дождись его уведомления в Swagger. Затем верни брокер командой `docker compose -p lab4 start kafka-1`.

## Автоматические тесты

Из `lab_4` с JDK 21 и запущенным Docker:

```bash
./mvnw clean verify
```

Через Docker Compose:

```bash
docker compose -p lab4-tests -f compose.test.yml run --rm tests
```

Модульные тесты используют JUnit Jupiter, интеграционные поднимают PostgreSQL через Testcontainers. JaCoCo проверяет порог 70% строк и инструкций в каждом бизнес-модуле и в `security-support`.
