# BookMyShow App

A movie ticket booking app built with React and Spring Boot microservices. Browse shows, hold seats in real time, pay immediately or later, and track bookings from a personal dashboard. Redis coordinates competing seat requests, MySQL stores confirmed bookings, and Kafka carries registration and booking events to the notification service.

**Try it locally** with Docker Desktop. The default setup uses mock payments and logs notifications. You can complete a booking without Gmail, Razorpay, or AI credentials.

**Testing the deployed demo?** Use the [Razorpay test card](#razorpay-test-card) below. Checkout simulates payment, so no money moves. Never enter real card details.

[Quick start](#quick-start) · [Booking walkthrough](#booking-walkthrough) · [Architecture](#architecture) · [Configuration](#configuration) · [API reference](#api-reference) · [Development and testing](#development-and-testing) · [Troubleshooting](#troubleshooting)

## Quick start

### Windows and PowerShell

Install Git and Docker Desktop. Start Docker Desktop in Linux container mode with the Compose plugin available. Allow Docker about 8 GB of memory. The first build downloads images and dependencies and may take several minutes. The containers provide Java, Maven, Node.js, MySQL, Redis, and Kafka.

From a new checkout, run these commands. If the repository is already open, start with `.\local.cmd up` in the directory containing `docker-compose.yml`.

```powershell
git clone https://github.com/kunal950/Book_My_Show.git
cd Book_My_Show
.\local.cmd up
.\local.cmd check
```

Open **[http://localhost:5173](http://localhost:5173)**. The launcher creates a private root `.env` on first use, generates a random JWT secret, builds the application, waits for healthy containers, and checks that movies are available. It preserves an existing `.env`.

The separate `check` command reads movies, shows, and seats through the same proxy and gateway used by the browser. A fresh installation should produce output similar to this.

```text
OK - 3 movies, 3 shows for the first movie, 80 seats for its first show.
```

### Everyday commands

| PowerShell command | Purpose |
| --- | --- |
| `.\local.cmd ps` | Inspect the 11 containers and their health |
| `.\local.cmd logs booking-service` | Follow booking logs. Press Ctrl+C to stop following |
| `.\local.cmd logs notification-service` | Check notification mode and delivery errors |
| `.\local.cmd mail-check` | Test Gmail authentication without sending mail or consuming events |
| `.\local.cmd up` | Rebuild and apply changes to source files or the root `.env` |
| `.\local.cmd down` | Remove the local containers while keeping the MySQL data volume |

### Docker Compose without the Windows launcher

For a Bash shell with Docker Compose and OpenSSL, run this from the repository root. The first block creates `.env` only when it is missing.

```bash
if [ ! -f .env ]; then
  umask 077
  printf 'JWT_SECRET=%s\n' "$(openssl rand -hex 32)" > .env
  grep -v '^JWT_SECRET=' .env.example >> .env
fi

docker compose -f docker-compose.yml -f compose.local.yaml up -d --build --wait --wait-timeout 360
docker compose -f docker-compose.yml -f compose.local.yaml ps
curl -fsS http://localhost:5173/api/v1/movies
```

To stop the full stack, run `docker compose -f docker-compose.yml -f compose.local.yaml down`. The base `docker-compose.yml` alone starts only MySQL, Redis, and Kafka. See [LOCAL_SETUP.md](LOCAL_SETUP.md) for more Windows setup details.

## Booking walkthrough

1. Open **Login → New here? Create an account**. Enter a name, a valid email address, and a password of at least six characters. Registration signs you in.
2. Choose a movie under **Now Showing**, pick a theatre and showtime, then click an available seat. You can select up to ten seats for a show.
3. Look for the countdown beside **Book & Pay**. Click a pink seat again to release it.
4. Choose **Book & Pay** to create a pending booking. In mock checkout, choose **Confirm mock payment** or **Pay later**. If the Razorpay window opens, follow the [test card instructions](#razorpay-test-card).
5. Open **My Bookings**. Each pending booking has its own **Pay within** timer, **Pay now** button, and **Cancel** action. Confirmed bookings display the theatre, showtime, seats, and total.

### Test two people choosing the same seat

Open two tabs, sign in with different accounts, and choose the **same showtime**. Select A1 in the first tab. The second tab should show A1 as held and disable it. Release A1 in the first tab and watch it become available again. If both users click at once, the server accepts one selection and rejects the other with HTTP `409`.

| Seat color | Meaning | What you can do |
| --- | --- | --- |
| Green | Available | Select the seat |
| Pink | Held for you | Release it or proceed to checkout |
| Yellow | Held by another selection or a pending booking | Wait for release or expiry. Manage your own pending booking in **My Bookings** |
| Gray | Booked | Choose another seat |

### Why there are two countdowns

| Stage | When the clock starts | What happens at zero |
| --- | --- | --- |
| Seat selection | Each successful selection creates a five-minute Redis hold. The checkout bar shows the first seat due to expire. | That seat becomes available. The timer moves to the next selected seat. |
| Pending payment | **Book & Pay** creates a fresh five-minute payment window for the booking. | Payment controls disappear. The next cleanup marks the unpaid booking `FAILED`. |

Both timers turn red in the final minute. Refreshing the page recalculates the time left from the server. Adding another seat leaves earlier selection deadlines unchanged. The booking cleanup job runs once per minute, so **Payment window expired** can appear before the final status changes.

## Architecture

```mermaid
flowchart LR
    Browser["Browser"] --> UI["React + Nginx"]
    UI -->|HTTP /api| Gateway["API Gateway"]
    UI <-->|WebSocket| Seats["Seat service"]
    Gateway --> Users["User service"]
    Gateway --> Movies["Movie service"]
    Gateway --> Seats
    Gateway --> Bookings["Booking service"]
    Bookings --> Movies
    Bookings --> Seats
    Bookings --> Payments["Payment service"]
    Payments -.-> Razorpay["Razorpay test checkout"]
    Seats --> Redis["Redis"]
    Users --> Kafka["Kafka"]
    Bookings --> Kafka
    Kafka --> Notifications["Notification service"]
    Notifications -.-> Gmail["Gmail SMTP"]
```

The diagram shows the main request and event paths. The five database-backed services use separate schemas in a single MySQL container.

| Module | Port | Responsibility | Data |
| --- | --- | --- | --- |
| [frontend](frontend/) | 5173 → 80 | React UI, Nginx reverse proxy, WebSocket connection | Per-tab browser session |
| [api-gateway](api-gateway/) | 8080 | Route requests, validate JWTs, forward user identity | Stateless |
| [user-service](user-service/) | 8081 | Registration, BCrypt password checks, token issuance | `user_db` |
| [movie-service](movie-service/) | 8082 | Movies, theatres, showtimes, city and genre filters | `movie_db` |
| [seat-service](seat-service/) | 8083 | Atomic selections, hold expiry, seat changes, permanent seat assignment | `seat_db` and Redis |
| [booking-service](booking-service/) | 8084 | Calculate totals, coordinate checkout, track history and timeouts | `booking_db` |
| [payment-service](payment-service/) | 8085 | Create orders, verify payments, request refunds | `payment_db` |
| [notification-service](notification-service/) | 8086 | Consume Kafka events and log or email notifications | Kafka consumer group |
| [ai-service1](ai-service1/) | 8087 | Optional Spring AI chat and booking tools | Outside local Compose |

Only the UI, gateway, MySQL (`3306`), Redis (`6379`), and Kafka (`9092`) are published on host loopback. Containers use Docker service names and the internal Kafka listener `kafka:29092`. The application services on `8081–8086` are reached through the gateway or internal clients.

### How a booking is processed

1. The user service issues a JWT with a 24-hour lifetime. The UI stores login state in `sessionStorage`. The gateway removes client-provided identity headers and supplies `X-User-Id` and `X-User-Email` from the verified token.
2. The seat service checks availability and uses Redis Lua scripts to claim seats atomically. The key format is `seat:lock:{showId}:{seatNumber}`. The browser listens for WebSocket updates and polls every three seconds to catch expired holds or a disconnected socket.
3. The booking service obtains the show price from the movie service, requests all seats together, and saves a `PENDING` booking. The hold gets a booking-specific identifier so an old release cannot remove a newer hold.
4. The payment service creates an order. After payment verification, the seat service confirms ownership and records booked seats in MySQL. The booking becomes `CONFIRMED`.
5. If seat confirmation fails after successful payment verification, the booking service requests a refund. Cancelling a pending booking or letting it expire releases its holds and records a failure reason. The current UI supports cancellation of pending bookings only.

### Events and notifications

| Kafka topic | Published by | Notification |
| --- | --- | --- |
| `user.registered` | User service | Welcome message |
| `booking.confirmed` | Booking service | Booking ID, movie, theatre, showtime, seats, and amount |
| `booking.failed` | Booking service | Failure reason, including cancellation or timeout |

The notification service consumes these events asynchronously. A successful registration or booking does not guarantee delivery to an inbox. Events already consumed in log-only mode or after exhausted retries are not automatically resent when credentials change.

## Configuration

Use the **root** `.env` next to `local.cmd`. [Environment template](.env.example) lists the supported variables. Keep real credentials out of Git, documentation, and frontend variables.

| Variable | Local default | Purpose |
| --- | --- | --- |
| `JWT_SECRET` | Generated by the launcher | Shared by the gateway and user service. Use at least 32 random bytes |
| `DB_PASSWORD` | `root` | MySQL root password for the local database |
| `PAYMENT_MODE` | `MOCK` | Use `MOCK` with the local Spring profile or `RAZORPAY` with test keys |
| `PAYMENT_KEY_ID` | Empty | Public Razorpay test key ID |
| `PAYMENT_KEY_SECRET` | Empty | Razorpay secret used only by the payment service |
| `MAIL_USERNAME` | Empty | Full Gmail address of the sender |
| `MAIL_PASSWORD` | Empty | Google app password for that same sender |

The Docker frontend build excludes `frontend/.env` and uses the same origin for REST requests. The Compose build passes only the public payment key ID to Vite. Never put a password, JWT signing secret, or Razorpay secret in a `VITE_` variable.

### Gmail delivery

Leave both mail fields empty to log notifications locally. To send real email, enable two-step verification on the sender account, generate a [Google app password](https://myaccount.google.com/apppasswords), and put the sender address and app password without spaces into the two mail fields. Setting only one field prevents the notification service from starting.

After the initial build, verify the credentials and recreate only the notification service.

```powershell
.\local.cmd mail-check
docker compose -f docker-compose.yml -f compose.local.yaml up -d --no-deps --wait notification-service
.\local.cmd logs notification-service
```

The service uses `smtp.gmail.com` on port `587` with STARTTLS. **Mock payments can still trigger real emails.** Use an inbox you control when testing.

### Razorpay test checkout

**Use Razorpay Test Mode only, including in production.** This project is a booking demo. A successful test payment can confirm a booking and trigger a real email, but it does not debit a bank account or settle funds.

1. Open the [Razorpay Dashboard](https://dashboard.razorpay.com/), select **Test Mode**, and follow the [API key guide](https://razorpay.com/docs/payments/dashboard/account-settings/api-keys/) to generate a test key pair.
2. Set `PAYMENT_MODE=RAZORPAY`, `PAYMENT_KEY_ID` to the ID beginning with `rzp_test_`, and `PAYMENT_KEY_SECRET` to its matching secret. Use the root `.env` locally and the hosting platform's environment and secret settings in production. Keep the secret on the backend. Do not configure live keys.
3. Run `.\local.cmd up` locally or redeploy the payment service and frontend on the host. Create a **new booking** after changing modes. Existing mock orders cannot be verified as Razorpay orders.

To use the built-in mock dialog locally, set `PAYMENT_MODE=MOCK`, clear both payment keys, and rebuild.

### Razorpay test card

Select **Book & Pay → Card** in Razorpay Test Mode. Use this [official Razorpay test Visa card](https://razorpay.com/docs/payments/payments/test-card-details/) with the example values below.

| Field | Test value |
| --- | --- |
| Visa debit card number | `4100 2800 0000 1007` |
| Cardholder name | `Test User` |
| Expiry (MM/YY) | `12/30` or any future date |
| CVV | `123` |
| OTP on the simulated bank page | `123456` |

Click **Pay**. On the simulated bank page, submit the test OTP or choose **Success** if prompted. Open **My Bookings** and check that the booking shows **CONFIRMED**. Use the example OTP only on the simulated bank page.

### Optional AI module

[ai-service1](ai-service1/) contains a Spring AI client and tools for finding movies, checking seats, and creating bookings. The gateway has a route for `POST /api/v1/ai/chat`, but the local stack does not start the AI service. To integrate it, configure its provider credentials and model, give it reachable movie, seat, and booking service URLs, and set `AI_SERVICE_URL` in the gateway environment. The standard booking flow works independently of this module.

## API reference

Use `http://localhost:8080/api/v1` directly or `http://localhost:5173/api/v1` through Nginx. Paths below are relative to either base URL. Send JSON bodies with `Content-Type: application/json`.

### Public routes

| Method | Path | Input or result |
| --- | --- | --- |
| POST | `/users/register` | `name`, `email`, `password`. Returns user details and `accessToken` |
| POST | `/users/login` | `email` and `password`. Returns user details and `accessToken` |
| GET | `/movies` | List movies |
| GET | `/movies/{id}` | Read a movie |
| GET | `/movies/{id}/shows` | List shows in time order |
| GET | `/movies/show/{showId}` | Read one show, including theatre and price |
| GET | `/movies/search/shows?city=New%20York&genre=Action` | Search shows with optional city and genre filters |
| GET | `/seats/show/{showId}` | View availability without identifying who holds a seat |

### Authenticated routes

Send `Authorization: Bearer <accessToken>`. A movie ID identifies the film. A show ID identifies a specific screening and determines the seat map and price.

| Method | Path | Input or result |
| --- | --- | --- |
| GET | `/seats/selection/{showId}` | Includes `selectedByMe` and `holdRemainingMs` for your selection |
| PUT | `/seats/selection/{showId}/{seatNumber}` | Hold one seat, for example `A1` |
| DELETE | `/seats/selection/{showId}/{seatNumber}` | Release your selection |
| POST | `/bookings` | Create a pending booking from `showId` and `seatNumbers` |
| GET | `/bookings/mybookings` | List your bookings, newest first. Pending entries include `paymentRemainingMs` |
| GET | `/bookings/{id}` | Read one of your bookings |
| POST | `/bookings/{id}/confirm` | Submit `paymentId` and `signature` from checkout |
| POST | `/bookings/{id}/cancel` | Cancel a pending booking and release its seats |

The frontend also connects to `ws://localhost:5173/ws/seats/{showId}`. Nginx forwards that connection to the seat service. Payment operations and `/seats/internal/*` are internal service calls. Browser clients use the booking routes.

### Explore the API in PowerShell

This read-only example selects the first movie and show returned by your own database.

```powershell
$base = 'http://localhost:5173/api/v1'
$movies = Invoke-RestMethod "$base/movies"
$shows = Invoke-RestMethod "$base/movies/$($movies[0].id)/shows"
$showId = $shows[0].showId
$seats = Invoke-RestMethod "$base/seats/show/$showId"
$seats | Group-Object status | Select-Object Name, Count
```

For an authenticated request, sign in with an existing **application account**. This example prompts for credentials and lists your bookings without printing the token.

```powershell
$account = Get-Credential -Message 'Enter your BookMyShow email and password'
$body = @{
    email = $account.UserName
    password = $account.GetNetworkCredential().Password
} | ConvertTo-Json
$session = Invoke-RestMethod -Method Post -Uri "$base/users/login" -ContentType 'application/json' -Body $body
$headers = @{ Authorization = "Bearer $($session.accessToken)" }
$bookings = Invoke-RestMethod -Uri "$base/bookings/mybookings" -Headers $headers
$bookings | Select-Object bookingId, movieTitle, seats, status, paymentRemainingMs
```

Example request body for `POST /bookings`. Use an actual show ID and available seats. Submitting this request creates a pending order.

```json
{
  "showId": 1,
  "seatNumbers": ["A1", "A2"]
}
```

## Development and testing

The repository contains independent Maven projects. The core services target Java 17 and use Spring Boot 4.2.0. The API gateway uses Spring Cloud Gateway. The booking service calls other services through OpenFeign. The shared [Dockerfile](Dockerfile) builds with Maven and Java 21. The [frontend build](frontend/Dockerfile) uses Node 22, React 18, Vite 5, React Router, and Axios.

### Where to change behavior

| Task | Start here |
| --- | --- |
| Adjust seat ownership or hold duration | [SeatLockService.java](seat-service/src/main/java/com/bookmyshow/seatservice/service/SeatLockService.java) and [seat settings](seat-service/src/main/resources/application.yaml) |
| Adjust payment deadlines and cleanup | [BookingService.java](booking-service/src/main/java/com/bookmyshow/booking_service/service/BookingService.java) and [booking settings](booking-service/src/main/resources/application.yaml) |
| Edit countdowns or booking controls | [HoldClock.jsx](frontend/src/HoldClock.jsx), [SeatMap.jsx](frontend/src/pages/SeatMap.jsx), [MyBookings.jsx](frontend/src/pages/MyBookings.jsx) |
| Change checkout behavior | [useCheckout.jsx](frontend/src/useCheckout.jsx), [payment.js](frontend/src/payment.js), [PaymentService.java](payment-service/src/main/java/com/bookmyshow/paymentservice/service/PaymentService.java) |
| Change email text and delivery | [NotificationService.java](notification-service/src/main/java/com/bookmyshow/notificationservice/service/NotificationService.java) and [EmailService.java](notification-service/src/main/java/com/bookmyshow/notificationservice/service/EmailService.java) |
| Change routes or authentication | [Gateway routes](api-gateway/src/main/resources/application.yaml), [JwtAuthFilter.java](api-gateway/src/main/java/com/bookmyshow/apigateway/filter/JwtAuthFilter.java), [nginx.conf](frontend/nginx.conf) |

If you change the payment window, keep `seat.hold-seconds` and `booking.pending-timeout-minutes` aligned. They currently represent 300 seconds and five minutes. Update the UI text and documentation too.

### Build and test individual modules

The Docker build skips Maven tests. With a local JDK and Node.js installed, run the following commands from the repository root to execute the notification tests and check the frontend production build.

```powershell
Push-Location notification-service
.\mvnw.cmd test
Pop-Location

Push-Location frontend
npm.cmd ci
npm.cmd run build
Pop-Location
```

The notification tests exercise recipient validation, event mapping, notification content, log-only operation, and mail failures using a mock sender. Other services include Spring context tests that may need database, Kafka, Redis, or JWT configuration. Run a service's Maven wrapper inside its own directory.

For IntelliJ development, stop the full stack with `.\local.cmd down` and run `docker compose up -d` for infrastructure. Provide each service's environment variables in its run configuration. Host processes use `localhost` for MySQL, Redis, and Kafka, with Kafka on `9092`. Set the same `JWT_SECRET` for the gateway and user service. For mock payments, set `SPRING_PROFILES_ACTIVE=local` and `PAYMENT_MODE=MOCK` on the payment service. Run `npm.cmd run dev` in `frontend` with `VITE_API_URL=http://localhost:8080`. The bundled Nginx proxy handles WebSockets in Docker. Standalone Vite currently relies on polling unless you add a WebSocket proxy.

### Data and persistence

On an empty database, the [movie initializer](movie-service/src/main/java/com/bookmyshow/movieservice/config/DataInitializer.java) seeds three movies, two theatres, and six shows for the following day. The [seat initializer](seat-service/src/main/java/com/bookmyshow/seatservice/config/DataInitializer.java) creates 80 seats per show for IDs 1 through 6, with rows A–H and seats 1–10. If you add shows with other IDs, provision their seats too.

MySQL uses the named `mysql_data` volume. Existing shows keep their original dates after restarts. Redis holds and Kafka history can disappear when their containers are removed. **Avoid `down -v` unless you intend to delete the database volume and its accounts, bookings, and payments.**

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Only three containers are running | Use `.\local.cmd up` or pass both Compose files. The base file starts infrastructure only. |
| Startup reports a port conflict | Check host ports `5173`, `8080`, `3306`, `6379`, and `9092` for other Docker containers or local processes. |
| A service stays unhealthy | Run `.\local.cmd ps`, then `.\local.cmd logs <service-name>`. Check Docker memory and registry access. |
| MySQL rejects the configured password | Use the password that initialized the existing volume. Changing `DB_PASSWORD` does not update the MySQL account. |
| Login returns `401` | Register first, check your app credentials, or sign in again after a JWT secret change. |
| Seat selection returns `409` | Another request secured the seat. Choose an available seat or wait for expiry. |
| The gateway reports a refused connection after a rebuild | Verify the destination service is healthy. If the gateway still uses an old container address, restart it with `docker compose -f docker-compose.yml -f compose.local.yaml restart api-gateway`. |
| Gmail returns `535` | Verify the sender address and app password belong to the same Google account. Run `.\local.cmd mail-check` before applying changes. |
| Checkout displays the mock dialog | Check `PAYMENT_MODE`, rebuild the stack, and create a new booking after changing modes. |

## Local deployment limits

This configuration is intended for local development. It uses shared MySQL infrastructure, a single Kafka broker, local credentials, and automatic schema updates. Before exposing the app publicly, review database permissions, TLS, secret management, durable event delivery, payment reconciliation, and monitoring.
