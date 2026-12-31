# Run BookMyShow locally on Windows

Use Docker Desktop in Linux container mode with the Compose plugin. The build uses Java 21, Maven and Node 22 inside containers. You can leave IntelliJ and npm stopped. The first build needs internet access and may take several minutes. Allow Docker about 8 GB of memory for the full stack.

## Start

1. Start Docker Desktop and wait for the engine to be ready.
2. Stop any previous IntelliJ services and Vite dev servers. The stack binds ports 5173, 8080, 3306, 6379 and 9092 to your machine's loopback interface. Close other apps using those ports.
3. Open PowerShell in the directory containing `docker-compose.yml` and run

   ```powershell
   .\local.cmd up
   .\local.cmd check
   ```

4. Open [BookMyShow](http://localhost:5173). Choose **Login → New here? Create an account**, enter a test name, email and password of at least six characters, then register. Select a movie, show and available seat. Click **Book & Pay**, choose **Confirm mock payment** and look for **CONFIRMED** in **My Bookings**. Mock payments do not charge you.

## Check seat holds with two accounts

Open two tabs, sign in separately and choose the same show. A seat turns pink for the person who selects it and yellow for everyone else. The server decides which request succeeds if both people click at once. Click your pink seat again to release it. Each selection expires after five minutes.

The checkout bar shows the time until the first selected seat expires. It turns red during the final minute. Selecting another seat or refreshing the page does not extend a hold. When a seat expires or you release it, the timer moves to the next seat.

**Book & Pay** transfers the selected seats to a pending booking with a fresh five-minute payment window. Choose **Pay later** to keep the booking pending or **Cancel** in **My Bookings** to release it. Each pending booking shows its own **Pay within** countdown. The timer turns red for the final minute. Payment controls disappear at zero, and the booking is marked failed on the next server cleanup. Closing a tab ends its login session. Existing holds still expire on the server.

The launcher creates a root `.env` with a random JWT secret on first use and leaves it alone on later runs. If you already have a root `.env`, add missing values from `.env.example` and set a random JWT secret of at least 32 bytes. The React project's separate `frontend/.env` is excluded from the Docker build.

## Everyday commands

| PowerShell command | Effect |
| --- | --- |
| `.\local.cmd up` | Builds changed code, starts the stack and waits for readiness |
| `.\local.cmd ps` | Shows container status |
| `.\local.cmd check` | Reads movies, shows and seats through Nginx and the API gateway |
| `.\local.cmd logs booking-service` | Follows one service's logs. Press Ctrl+C to exit |
| `.\local.cmd logs notification-service` | Shows registration and booking notifications |
| `.\local.cmd mail-check` | Tests Gmail sign-in with the current configuration without sending mail or consuming Kafka events |
| `.\local.cmd down` | Stops and removes containers while preserving the MySQL volume |

The wrapper runs `docker compose -f docker-compose.yml -f compose.local.yaml up -d --build --wait --wait-timeout 360` for startup. The base file alone starts only MySQL, Redis and Kafka. To switch to IntelliJ, run `.\local.cmd down` first, then `docker compose up -d`. IntelliJ run configurations need their own environment variables.

## Services and data

Nginx serves the React build and proxies `/api/` to the gateway. The gateway is also available at [localhost:8080](http://localhost:8080/api/v1/movies). User, movie, seat, booking, payment and notification services are reachable inside Docker. The AI service is omitted. Backend containers use Docker service names and Kafka's internal listener on port 29092.

The project uses its existing local MySQL credentials (root/root by default). If your MySQL volume was initialized with another password, put that value in the root `.env` as `DB_PASSWORD`. Changing this variable does not change an existing database password. The services create their databases and tables and seed movies, shows and seats on first use. MySQL persists accounts and bookings. Avoid `down -v` unless you intend to erase the data. Temporary seat holds and Kafka logs may be lost when containers are removed.

## Optional Gmail notifications

In the root `.env` beside `local.cmd`, set `MAIL_USERNAME` to the sender's full Gmail address and `MAIL_PASSWORD` to a [Google app password](https://myaccount.google.com/apppasswords) without spaces. Enable 2-Step Verification first. Keep both values out of source control. For IntelliJ runs, set those same variables in the notification service run configuration.

Run `.\local.cmd up` after editing the file. Check `.\local.cmd logs notification-service`. With both fields blank, the service only logs notification types. With both filled in, it sends real email, even with mock payments. Use an inbox you control to test a new registration, a confirmed booking and a cancelled pending booking. Events already consumed in log-only mode are not resent.

After the first build, use `.\local.cmd mail-check` to verify updated credentials. If Gmail returns 535, verify the sender address and generate a new app password while signed into that same account. After a successful check, apply the change with `docker compose -f docker-compose.yml -f compose.local.yaml up -d --no-deps --wait notification-service`. Events that exhausted their retries need a separate resend.

## Optional Razorpay test checkout

For a real checkout popup, use a Razorpay **test** key pair in the root `.env`. Leave the JWT and database settings unchanged.

```dotenv
PAYMENT_MODE=RAZORPAY
PAYMENT_KEY_ID=rzp_test_replace_me
PAYMENT_KEY_SECRET=replace_me
```

Run `.\local.cmd up` again and start a new booking. Only the public key ID is passed to the frontend build. Never put the secret in the frontend. To switch back, set `PAYMENT_MODE=MOCK`, clear the test keys and run the same command. Mock checkout requires the payment service's local Spring profile. Keep this local configuration off public servers.

## Troubleshooting

- If a registry or Maven download fails, check connectivity and rerun `.\local.cmd up`. Docker caches completed layers and Maven dependencies.
- If startup times out, use `.\local.cmd ps` followed by `.\local.cmd logs <service-name>` for the failing service.
- If you replaced the JWT secret or used a different local database, log out of the frontend and sign in again.
