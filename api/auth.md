# Authentication and MFA API

Authentication, browser-session, and multi-factor authentication endpoints. Paths below are relative to the application origin. Requests and responses use JSON unless the response is `204 No Content`.

## Browser and security requirements

- Use the same origin for the React app and `/api` where possible. The browser keeps the server-managed session cookie; JavaScript must not read or store session credentials.
- Spring Security CSRF protection is enabled for all state-changing requests, including signup, login, MFA actions, and logout. First call `GET /api/auth/csrf`, keep its session cookie, then send the returned token in the header named by `headerName` on each `POST` request. Fetch a fresh token if the session changes or the server rejects the token.
- Do not cache authentication, MFA setup, or recovery-code responses. The session and CSRF endpoints and MFA secret/recovery responses use `Cache-Control: no-store`.
- Protected endpoints require the authenticated session cookie. `401` means the session or login challenge is missing, expired, or invalid. CSRF failures return `403`.
- The API does not include Google or Microsoft sign-in endpoints yet.

## Signup and password login

### POST `/api/auth/signup`

Public signup. The server assigns the regular `STUDENT` role; the client cannot submit a role.

Request:

```json
{
  "email": "student@cu.edu.eg",
  "password": "Abcdef1!",
  "username": "student_01"
}
```

Validation: email is required and at most 254 characters. Signup accepts Gmail/Googlemail, Outlook/Hotmail/Live/MSN, Yahoo, iCloud/Me, Proton Mail `.com`, and university addresses ending in `.edu.eg`. Passwords are 8–128 characters and must contain at least one lowercase letter, uppercase letter, number, and special character. Username is 3–30 ASCII letters, digits, or underscores and must start with a letter. Username matching is case-sensitive. These provider restrictions apply to signup; existing account login continues to use its email address.

Success: `200 OK` with a generic acknowledgement, including when the canonical email is already registered, to avoid exposing email registration state.

```json
{ "message": "If an account can be created with this email, we’ll send you instructions." }
```

A username that is already used returns `409 Conflict` with code `USERNAME_UNAVAILABLE`. Signup does not sign the new account in.

### POST `/api/auth/login`

Request:

```json
{ "email": "student@example.edu", "password": "your-password" }
```

Email is the only login identifier; the in-app username is not accepted here. On successful password-only login, returns `204 No Content` and establishes the authenticated session. If MFA is enabled, returns `202 Accepted` with `{ "status": "MFA_REQUIRED" }`; finish the challenge at `/api/auth/login/mfa/verify`. If an admin must enroll before gaining an authenticated session, returns `202 Accepted` with `{ "status": "MFA_ENROLLMENT_REQUIRED" }`; finish the restricted enrollment flow under `/api/auth/login/mfa/enrollment`.

Unknown email and incorrect password return the same `401 Unauthorized` response:

```json
{
  "code": "INVALID_CREDENTIALS",
  "message": "Email or password is incorrect",
  "fieldErrors": {}
}
```

### POST `/api/auth/login/mfa/verify`

Requires the restricted, server-side MFA challenge created by password login. It is not a normal signed-in session. Challenge lifetime is five minutes.

Request accepts either the current six-digit authenticator code or an unused recovery code:

```json
{ "code": "123456" }
```

Success: `204 No Content`, consumes the challenge, and establishes the normal authenticated session. Missing or expired challenge returns `401`. Invalid codes return `400` with code `INVALID_MFA_CODE`.

### GET `/api/auth/session`

Requires an authenticated session. Returns `200 OK`:

```json
{
  "userId": "account-uuid",
  "username": "student_01",
  "roleCodes": ["STUDENT"]
}
```

Without an authenticated session, returns `401 Unauthorized`.

### POST `/api/auth/logout`

Requires a valid CSRF token. Invalidates the server-side session and clears the session cookie. Returns `204 No Content`.

## Authenticator enrollment and management

### GET `/api/auth/totp/status`

Requires an authenticated session. Returns `200 OK` with `{ "enabled": true }` or `{ "enabled": false }`.

### POST `/api/auth/totp/enrollment/start`

Starts optional enrollment for an authenticated regular user. The current password is required.

```json
{ "currentPassword": "your-password" }
```

Returns `200 OK` with a provisioning URI and setup expiry:

```json
{
  "provisioningUri": "otpauth://totp/...",
  "expirationTime": "2026-11-27T12:00:00Z"
}
```

Treat the URI as a secret: display it only during setup, do not log it, and do not persist it in browser storage.

### POST `/api/auth/totp/enrollment/confirm`

Requires an authenticated session and the six-digit code from the authenticator app:

```json
{ "code": "123456" }
```

Returns `200 OK` with the one-time recovery codes. Show them to the user once and ask the user to save them securely; the API stores only protected representations and does not provide a later read endpoint.

```json
{ "recoveryCodes": ["...", "..."] }
```

### POST `/api/auth/totp/enrollment/replacement/start`

Starts replacing an existing authenticator. Requires the current password and proof from the existing factor (a six-digit TOTP or unused recovery code):

```json
{ "currentPassword": "your-password", "code": "123456" }
```

Returns the same `EnrollmentSetup` shape as enrollment start. The replacement is not active until confirmed.

### POST `/api/auth/totp/enrollment/replacement/confirm`

Confirms the new authenticator with its six-digit code. Returns a new one-time `{ "recoveryCodes": [...] }` list. Save the new list; old recovery codes are replaced.

### POST `/api/auth/totp/disable`

Requires an authenticated regular user, current password, and current factor proof (TOTP or unused recovery code):

```json
{ "currentPassword": "your-password", "code": "123456" }
```

Returns `204 No Content` when disabled. Admin accounts cannot disable MFA; that request is rejected with `403 Forbidden`.

### POST `/api/auth/totp/recovery-codes/regenerate`

Requires an authenticated session, current password, and current factor proof:

```json
{ "currentPassword": "your-password", "code": "123456" }
```

Returns `200 OK` with a replacement `{ "recoveryCodes": [...] }` list. The previous recovery-code set stops working; display the new codes only once.

## Admin first-login enrollment

Admins must enroll in MFA before receiving an authenticated session. After a valid password, login returns `MFA_ENROLLMENT_REQUIRED` and creates a restricted, time-limited enrollment challenge. The following two endpoints use that challenge instead of an authenticated principal.

### POST `/api/auth/login/mfa/enrollment/start`

Request: `{ "currentPassword": "your-password" }`. Returns the same `EnrollmentSetup` shape as the regular enrollment start endpoint.

### POST `/api/auth/login/mfa/enrollment/confirm`

Request: `{ "code": "123456" }`. On success, activates MFA, establishes the admin's authenticated session, and returns the one-time `{ "recoveryCodes": [...] }` list. Missing or expired restricted challenge returns `401 Unauthorized`.

## Common API errors

Validation errors return `400 Bad Request`:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "fieldErrors": { "email": "must be a well-formed email address" }
}
```

Known MFA service errors:

| HTTP | Code | Meaning |
| --- | --- | --- |
| `400` | `INVALID_MFA_CODE` | TOTP or recovery code was invalid. |
| `404` | `TOTP_ENROLLMENT_NOT_FOUND` | No pending enrollment was found. |
| `404` | `TOTP_REPLACEMENT_NOT_PENDING` | No pending authenticator replacement was found. |
| `409` | `TOTP_ALREADY_ENABLED` | MFA is already enabled. |
| `409` | `TOTP_ENROLLMENT_ALREADY_PENDING` | Enrollment is already in progress. |
| `410` | `TOTP_ENROLLMENT_EXPIRED` | Setup expired; start again. |

Other protected endpoints can return `401` or `403` from Spring Security. Do not rely on framework-generated error bodies for those responses.
