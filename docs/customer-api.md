# Customer API

Base URL for a local dev instance: `http://localhost:8080`.

Every endpoint in this document requires a bearer token:

```http
Authorization: Bearer <accessToken>
```

Use [Swagger UI](http://localhost:8080/swagger-ui/index.html) for an interactive
version generated from [`/v3/api-docs`](http://localhost:8080/v3/api-docs); both
documentation paths are public, while every customer operation below still
requires a token.

The customer book is shared: every authenticated user sees the same records. The
`USER` role can list, read, create, and replace customers. Only `ADMIN` can delete.

## Customer model

| Field | Type | Rules |
| --- | --- | --- |
| `id` | UUID | Generated |
| `name` | string | Required, max 120 characters. Company name. |
| `email` | string or null | Optional, valid address, max 255, stored lowercase, unique case-insensitively. |
| `phone` | string or null | Optional, max 30. Digits, spaces, `+`, `-`, `(`, `)`, and `.` only. |
| `status` | enum or null | `LEAD`, `ACTIVE`, or `INACTIVE`. Defaults to `LEAD` on create; omitted on update keeps the current value. |
| `notes` | string or null | Optional, max 2000 characters. |
| `createdAt` | timestamp | Set on create. |
| `updatedAt` | timestamp | Refreshed on every update. |

Blank optional values (`email`, `phone`, `notes`) are stored and returned as
`null`.

## Create a customer

`POST /api/customers` returns `201 Created` with the customer and a `Location`
header pointing at the new item.

```bash
curl -i -X POST http://localhost:8080/api/customers \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Acme Corp","email":"INFO@ACME.COM","phone":"+1 (555) 010-0100","status":"ACTIVE"}'
```

Request body:

```json
{
  "name": "Acme Corp",
  "email": "INFO@ACME.COM",
  "phone": "+1 (555) 010-0100",
  "status": "ACTIVE",
  "notes": "VIP account"
}
```

Response:

```json
{
  "id": "0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90",
  "name": "Acme Corp",
  "email": "info@acme.com",
  "phone": "+1 (555) 010-0100",
  "status": "ACTIVE",
  "notes": "VIP account",
  "createdAt": "2026-12-16T10:00:00Z",
  "updatedAt": "2026-12-16T10:00:00Z"
}
```

A client-supplied `id`, `createdAt`, or `updatedAt` is ignored.

## List and search customers

`GET /api/customers` returns a page of customers.

```bash
curl -s "http://localhost:8080/api/customers?q=acme&status=ACTIVE&page=0&size=15&sort=name,asc" \
  -H "Authorization: Bearer $TOKEN"
```

| Parameter | Default | Meaning |
| --- | --- | --- |
| `page` | `0` | Zero-based page index. |
| `size` | `15` | Page size, capped at `100`. |
| `sort` | `name,asc` | One or more `field,direction` pairs. Supported fields: `name`, `email`, `phone`, `status`, `createdAt`, `updatedAt`. |
| `q` | none | Case-insensitive substring of `name`, `email`, or `phone`. Trimmed; blank means no text filter. `notes` is not searched. |
| `status` | none | Exact status filter: `LEAD`, `ACTIVE`, or `INACTIVE`. |

Response:

```json
{
  "content": [
    {
      "id": "0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90",
      "name": "Acme Corp",
      "email": "info@acme.com",
      "phone": "+1 (555) 010-0100",
      "status": "ACTIVE",
      "notes": "VIP account",
      "createdAt": "2026-12-16T10:00:00Z",
      "updatedAt": "2026-12-16T10:00:00Z"
    }
  ],
  "page": 0,
  "size": 15,
  "totalElements": 1,
  "totalPages": 1
}
```

An unsupported `sort` field or an unknown `status` value returns `400`.

## Get one customer

`GET /api/customers/{id}` returns `200 OK` with the customer, or `404 Not Found`.

```bash
curl -s http://localhost:8080/api/customers/0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90 \
  -H "Authorization: Bearer $TOKEN"
```

## Replace a customer

`PUT /api/customers/{id}` replaces all editable fields and returns `200 OK`.
Validation and the case-insensitive email uniqueness check are the same as
create, excluding the customer being updated.

```bash
curl -i -X PUT http://localhost:8080/api/customers/0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90 \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Acme Corp","status":"ACTIVE"}'
```

This clears `email`, `phone`, and `notes` because they were omitted; `status` is
kept as `ACTIVE` because it was present. Omit `status` to keep the existing value.
An unknown id returns `404`.

## Delete a customer

`DELETE /api/customers/{id}` requires `ADMIN` and returns `204 No Content`.

```bash
curl -i -X DELETE http://localhost:8080/api/customers/0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90 \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

- `USER` always receives `403 Forbidden`, even for an unknown id, so the endpoint
  does not reveal whether an id exists.
- `ADMIN` deleting an unknown id receives `404 Not Found`.
- Deleting frees the email for reuse. Use `status=INACTIVE` to archive a customer
  without deleting it.

## Errors

Errors use [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`application/problem+json`).

### Validation failure - `400 Bad Request`

```json
{
  "type": "about:blank",
  "title": "Validation Failed",
  "status": 400,
  "detail": "Validation failed",
  "errors": {
    "name": "name is required",
    "email": "email must be a valid address"
  }
}
```

### Invalid status or sort - `400 Bad Request`

An unknown `status` query value:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Invalid value for 'status'"
}
```

An unsupported sort field:

```json
{
  "type": "about:blank",
  "title": "Invalid Query",
  "status": 400,
  "detail": "Unsupported sort field: passwordHash"
}
```

### Missing or invalid token - `401 Unauthorized`

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Authentication required"
}
```

### Forbidden - `403 Forbidden`

```json
{
  "type": "about:blank",
  "title": "Forbidden",
  "status": 403,
  "detail": "Access denied"
}
```

### Unknown customer - `404 Not Found`

```json
{
  "type": "about:blank",
  "title": "Customer Not Found",
  "status": 404,
  "detail": "Customer not found: 0b8f0c7a-3a5e-4f5e-9a7a-2f1d4c6b8e90"
}
```

### Duplicate email - `409 Conflict`

```json
{
  "type": "about:blank",
  "title": "Customer Email Already Exists",
  "status": 409,
  "detail": "A customer with this email already exists"
}
```

## Promote a dev user to `ADMIN`

There is no admin-bootstrap endpoint. With the `dev` profile, open
`http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:clientpulse`, user `sa`,
blank password), run:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'jane@example.com';
```

Then log in again. The old token still carries the `USER` role; the new token
carries `ADMIN`. `GET /api/auth/me` reports the role of the token you send it,
so it confirms which of the two you are holding.

## Retired ping endpoint

`GET /api/customers/ping` was a temporary bearer-token probe. It no longer returns
an identity payload; authenticated requests receive `404 Not Found`. Use
`GET /api/customers` to verify that a token works.
