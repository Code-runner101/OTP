# OTP Service

Backend-сервис для генерации, отправки и проверки временных OTP-кодов. Проект реализован на Java 17, Maven, PostgreSQL 17, JDBC и `com.sun.net.httpserver`.

## Возможности

- регистрация пользователей с ролями `ADMIN` и `USER`;
- запрет регистрации второго администратора;
- логин с выдачей JWT-токена с ограниченным сроком действия;
- настройка длины и времени жизни OTP-кодов администратором;
- генерация OTP для конкретной операции;
- отправка OTP через Email, SMS/SMPP, Telegram и файл;
- проверка OTP-кода;
- статусы OTP: `ACTIVE`, `EXPIRED`, `USED`;
- фоновое истечение просроченных кодов;
- логирование через SLF4J + Logback.

## Запуск инфраструктуры

В проекте есть `docker-compose.yml` с PostgreSQL 17 и SMPPsim.

```bash
docker compose up -d
```

Проверить контейнеры:

```bash
docker ps
```

Ожидаемые сервисы:

- `otp-postgres`: PostgreSQL, порт `5434` на хосте;
- `otp-smpp-sim`: SMPP-эмулятор, порт `2775`, web UI `http://localhost:8989`.

Проверить SMPP-порт:

```bash
nc -vz localhost 2775
```

## Конфигурация приложения

Основной файл:

```text
src/main/resources/application.properties
```

Текущая рабочая конфигурация:

```properties
server.port=8083

db.url=jdbc:postgresql://localhost:5434/otp_service
db.username=postgres
db.password=postgres

security.token.secret=secret-for-tokens
security.token.ttlSeconds=3600

otp.expiration.checkIntervalSeconds=60
otp.default.length=6
otp.default.ttlSeconds=300
```

После изменения любого `.properties` нужно пересобрать и перезапустить приложение, потому что ресурсы попадают внутрь jar.

## Сборка и запуск

```bash
mvn -Dmaven.repo.local=.m2/repository package
java -jar target/OTP-1.0-SNAPSHOT.jar
```

API будет доступно на:

```text
http://localhost:8083
```

## Auth API

### Регистрация администратора

```bash
curl -X POST http://localhost:8083/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"secret123","role":"ADMIN"}'
```

Второго администратора зарегистрировать нельзя.

### Регистрация пользователя

```bash
curl -X POST http://localhost:8083/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"login":"user1","password":"secret123","role":"USER"}'
```

### Логин

```bash
curl -X POST http://localhost:8083/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"user1","password":"secret123"}'
```

Ответ содержит JWT:

```json
{
  "token": "eyJ...",
  "expiresInSeconds": 3600
}
```

Для удобства можно сохранить токен:

```bash
USER_TOKEN="сюда_вставить_JWT"
ADMIN_TOKEN="сюда_вставить_JWT_админа"
```

Все защищенные запросы используют заголовок:

```http
Authorization: Bearer <token>
```

## Admin API

Admin API доступно только пользователю с ролью `ADMIN`.

### Изменить конфигурацию OTP

```bash
curl -X PUT http://localhost:8083/api/admin/otp-config \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"codeLength":8,"ttlSeconds":120}'
```

### Получить список обычных пользователей

```bash
curl -X GET http://localhost:8083/api/admin/users \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

### Удалить пользователя

```bash
curl -X DELETE http://localhost:8083/api/admin/users/2 \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

Удаление пользователя также удаляет его OTP-коды за счет `ON DELETE CASCADE`.

## User OTP API

User OTP API доступно только обычным пользователям. Администратор не может пользоваться пользовательским OTP API.

### Генерация OTP

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"payment-123",
    "channels":["EMAIL","SMS","TELEGRAM","FILE"],
    "destinations":{
      "EMAIL":"recipient@example.com",
      "SMS":"+79000000000",
      "TELEGRAM":"123456789"
    }
  }'
```

`operationId` связывает OTP-код с конкретной операцией. Если для той же операции уже был активный код, он помечается как `EXPIRED`, после чего создается новый.

### Валидация OTP

Для валидации нужно подставить полученный код из Email, Telegram, SMPPsim или `otp-codes.txt` и выполнить:

```bash
curl -X POST http://localhost:8083/api/otp/validate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"operationId":"payment-123","code":"123456"}'
```

После успешной проверки код получает статус `USED` и повторно не проходит.

## Каналы отправки

Поддерживаются четыре канала:

- `EMAIL`: реальная отправка через SMTP или файловый эмулятор;
- `SMS`: отправка в SMPPsim-эмулятор или файловый эмулятор;
- `TELEGRAM`: реальная отправка через Telegram Bot API или файловый эмулятор;
- `FILE`: сохранение кода в `otp-codes.txt`.

Если один канал падает, весь запрос генерации возвращает ошибку, поэтому при настройке лучше тестировать каналы по одному.

## Email через SMTP

Файл:

```text
src/main/resources/email.properties
```

Пример для Gmail через SSL-порт `465`:

```properties
email.mode=smtp
email.username=your_email@gmail.com
email.password=your_app_password_without_spaces
email.from=your_email@gmail.com

mail.smtp.host=smtp.gmail.com
mail.smtp.port=465
mail.smtp.auth=true
mail.smtp.ssl.enable=true
mail.smtp.starttls.enable=false
```

Для Gmail нужен [пароль приложения](https://myaccount.google.com/apppasswords), а не обычный пароль от аккаунта. 

Вместо Gmail можно использовать другой SMTP-провайдер, например Yandex или Mail.ru.

Тест только Email:

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"email-test-1",
    "channels":["EMAIL"],
    "destinations":{
      "EMAIL":"recipient@example.com"
    }
  }'
```

В логах при успехе:

```text
Email OTP sent to recipient@example.com
```

## SMS через SMPPsim

SMS в этом проекте тестируется через SMPP-эмулятор. Реальное SMS на телефон не отправляется, но Java-приложение отправляет сообщение по SMPP-протоколу в локальный SMPPsim.

Файлы:

```text
src/main/resources/sms.properties
smppsim.props
docker-compose.yml
```

Рабочий `sms.properties`:

```properties
sms.mode=smpp
smpp.host=localhost
smpp.port=2775
smpp.system_id=smppclient1
smpp.password=password
smpp.system_type=OTP
smpp.source_addr=OTPService
```

SMPPsim использует локальный `smppsim.props`, который монтируется в контейнер. В нем заданы такие же учетные данные:

```properties
SYSTEM_IDS=smppclient1
PASSWORDS=password
```

Если менялся `smppsim.props`, необходимо пересоздать контейнер:

```bash
docker compose up -d --force-recreate smpp-sim
```

Проверить конфиг внутри контейнера:

```bash
docker exec otp-smpp-sim sh -lc 'grep -E "SYSTEM_IDS|PASSWORDS" /smppsim/conf/smppsim.props'
```

Тест только SMS:

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"sms-test-1",
    "channels":["SMS"],
    "destinations":{
      "SMS":"+79000000000"
    }
  }'
```

Проверить логи:

```bash
tail -n 40 logs/otp-service.log
docker logs otp-smpp-sim --tail 100
```

В Java-логе при успехе:

```text
SMS OTP sent to +79000000000
```

В логах SMPPsim видно bind и обработку SMPP-сообщения. Web UI доступен по адресу:

```text
http://localhost:8989
```

## Telegram через Bot API

Файл:

```text
src/main/resources/telegram.properties
```

Настройка:

```properties
telegram.mode=telegram
telegram.bot.token=YOUR_BOT_TOKEN
telegram.api.url=https://api.telegram.org
```

Чтобы бот мог отправить сообщение пользователю, пользователь должен сначала написать боту в Telegram.

Получить `chat_id` можно так:

```text
https://api.telegram.org/botYOUR_BOT_TOKEN/getUpdates
```

В ответе нужен `message.chat.id`.

Тест только Telegram:

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"telegram-test-1",
    "channels":["TELEGRAM"],
    "destinations":{
      "TELEGRAM":"123456789"
    }
  }'
```

В логах при успехе:

```text
Telegram OTP sent to chat 123456789
```

## File-канал

Канал `FILE` не требует `destinations`. Код сохраняется в файл корня проекта:

```text
otp-codes.txt
```

Тест:

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"file-test-1",
    "channels":["FILE"]
  }'
```

Посмотреть код:

```bash
cat otp-codes.txt
```

## Файловые эмуляторы

Для быстрой локальной проверки можно включить файловые эмуляторы:

```properties
email.mode=emulator
sms.mode=emulator
telegram.mode=emulator
```

Тогда коды пишутся в файлы:

- `otp-email-emulator.log`;
- `otp-sms-emulator.log`;
- `otp-telegram-emulator.log`;
- `otp-codes.txt`.

## Проверка всех каналов одним запросом

После того как Email, SMS/SMPP и Telegram проверены по отдельности:

```bash
curl -X POST http://localhost:8083/api/otp/generate \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "operationId":"all-channels-test-1",
    "channels":["EMAIL","SMS","TELEGRAM","FILE"],
    "destinations":{
      "EMAIL":"recipient@example.com",
      "SMS":"+79000000000",
      "TELEGRAM":"123456789"
    }
  }'
```

Проверить:

```bash
tail -n 80 logs/otp-service.log
docker logs otp-smpp-sim --tail 100
cat otp-codes.txt
```

## База данных

При старте приложение через JDBC создает таблицы:

- `users`: логин, хеш пароля, роль;
- `otp_config`: длина и срок жизни OTP-кода;
- `otp_codes`: код в хешированном виде, операция, пользователь, статус и сроки.

`otp_config` ограничена одной записью через первичный ключ `singleton BOOLEAN CHECK (singleton)`.


## Частые проблемы

`Invalid or expired token`: нужно получить свежий JWT через `/api/auth/login`.

`Access denied`: используется пользовательский токен для admin API или admin-токен для user OTP API.

`Invalid JSON request body`: в JSON есть ошибка, часто лишняя запятая перед `}`.

`Failed to send OTP via EMAIL`: проверить SMTP-хост, порт, пароль приложения и доступность сети.

`Invalid System ID` в SMPP: проверьте, что `sms.properties` и `smppsim.props` используют одинаковые `system_id/password`, затем пересоздайте контейнер `smpp-sim`.
