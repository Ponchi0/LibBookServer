# LibBookServer (Java + Maven)

REST API для пользователей и книг (SQLite), HTTP-сервер **NanoHTTPD** на **Java 17**.

## Android Studio — первый запуск

1. **File → Open** → папка `LibBookServer` (с `pom.xml` в корне).
2. Дождитесь индексации. Панель **Maven** → **Reload All Maven Projects**.
3. Один раз скопируйте JAR для IDE (если папки `lib/` ещё нет):

   PowerShell (терминал Android Studio):
   ```powershell
   .\mvnw.cmd -Pide-libs validate
   ```
   CMD:
   ```bat
   mvnw.cmd -Pide-libs validate
   ```

   Без `lib/` конфигурация **Main** не соберётся (bcrypt и др.).

4. **Build → Rebuild Project**.
5. Запуск:
   - **Main** ▶ — рекомендуется (сервер сразу стартует, в логе будут URL).
   - **Server (Maven)** ▶ — `compile` + `exec:java` (должно появиться `LibBookServer listening...`, не только `copy-dependencies`).
   - **Server (mvnw)** — то же через `mvnw.cmd`.

   Строка `Picked up JAVA_TOOL_OPTIONS: IBM866` — старая кодировка Windows; в проекте принудительно **UTF-8**.

**Settings → Build Tools → Maven**: Maven home = **Wrapper**, JDK = **17+** (JBR из Android Studio подходит).

Рабочая папка при запуске — корень проекта (там создаётся `data/app.sqlite`).

## Командная строка

PowerShell (из папки проекта):

```powershell
.\mvnw.cmd -Pide-libs validate
.\mvnw.cmd compile exec:java
```

Сборка fat-jar:

```powershell
.\mvnw.cmd package
java -jar target\libbook-server-1.0.0.jar
```

| Переменная | Описание |
|------------|----------|
| `PORT` | Порт (по умолчанию 3000) |
| `NODE_ENV=production` | Скрыть `devCode` |

## API

| Метод | Путь |
|-------|------|
| GET | `/health` |
| POST/GET | `/users`, `/users/by-email`, `/users/{id}` |
| PUT | `/users/{id}` |
| POST | `/users/{id}/verify-password` |
| POST | `/auth/verification/request`, `/auth/verification/verify` |
| POST/GET | `/books`, `/books/{id}` |
| PUT | `/books/{id}` |
| POST | `/books/{id}/verify-password` |

## Клиент LibBook

Сервер на ПК: `http://127.0.0.1:3000`, в эмуляторе: `http://10.0.2.2:3000`.

### `Address already in use: bind` (порт 3000 занят)

Сервер уже запущен (например, конфигурация **Main** всё ещё работает). **Не запускайте два экземпляра.**

1. В Android Studio нажмите красный **Stop** у запущенного **Main** / **Server (Maven)**.
2. Или в PowerShell найдите и завершите процесс:
   ```powershell
   netstat -ano | findstr :3000
   taskkill /PID <номер_из_последнего_столбца> /F
   ```
3. Запустите сервер снова **один раз**.

Другой порт: `$env:PORT=3001; .\mvnw.cmd compile exec:java` (и смените URL в LibBook).

### «Ошибка сети» в приложении — что проверить

1. **Сервер должен быть запущен и не закрыт**  
   В Android Studio отдельно запустите **Main** (или **Server (mvnw)**) и оставьте процесс работать. В консоли должно быть `LibBookServer listening...`. Проверка в браузере на ПК: [http://127.0.0.1:3000/health](http://127.0.0.1:3000/health) → `{"ok":true}`.

2. **Эмулятор Android**  
   В LibBook URL уже `http://10.0.2.2:3000` — это «localhost вашего ПК» только для эмулятора. Сервер должен работать на том же компьютере, где запущен эмулятор.

3. **Реальный телефон (не эмулятор)**  
   `10.0.2.2` **не работает**. В `LibBook/app/src/main/res/values/strings.xml` замените:
   ```xml
   <string name="api_base_url">http://192.168.x.x:3000</string>
   ```
   на IP вашего ПК в Wi‑Fi (см. вывод сервера при старте: `Physical device: http://...`). Телефон и ПК — в одной сети.

4. **Брандмауэр Windows**  
   Разрешите входящие для `java.exe` (JDK/JBR) на порт **3000** или временно отключите firewall для проверки.

5. **Сборка LibBook**  
   После смены `api_base_url` пересоберите и переустановите клиентское приложение.
