# Browser session API

Use the same origin for the frontend and `/api`. In development, the React dev server proxies API calls to Spring Boot at `http://localhost:8080`. In production, forward `/api/*` to Spring Boot on the frontend origin. For static frontend hosting, serve `index.html` for application routes such as `/login` and `/resources`.

The browser sends the HttpOnly session cookie. Keep CSRF protection enabled and obtain a token before each write. Session and CSRF responses include `Cache-Control: no-store, private`.

## GET /api/auth/csrf

Returns `200` with `{ headerName, token }`, including before the student is signed in. Send the token as the named header on the subsequent write and keep the session cookie from the token request.

## POST /api/auth/login

Send `{ email, password }` with the CSRF header. Returns `204` and saves the authenticated account in the session. Invalid credentials return `401`, validation failures return `400`, and missing or invalid CSRF tokens return `403`. The frontend returns to the requested Resource tab after login.

## GET /api/auth/session

Returns `200` with `{ userId, username, roleCodes }` for the signed-in account and `401` without a valid session. The UUID comes from the session, never from browser-supplied Resource filters.

## POST /api/auth/logout

Send a valid CSRF header. Returns `204`, invalidates the session, and clears the session cookie.

## Using seeded Neon data

Start Spring Boot with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` for the Neon database containing the seed rows. Use the JDBC URL for that database. Restart the React dev server after pulling the proxy configuration.

Sign in with the email and password of the account targeted by the student seed script. The bootstrap INSERT for `resource_demo` creates an account row only. If that account has no password credential, use an account created through the existing signup API and apply the student seed script to its UUID. The resource API uses the signed-in account even if the database has only one student.
