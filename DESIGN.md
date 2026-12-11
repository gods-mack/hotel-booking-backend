# Hotel Booking Service — Design Notes

## 1. Scope

This application implements the core hotel booking journey described in the machine-coding brief:

1. Owners create an account and add one or more properties.
2. Guests search for properties that match location, stay dates, guest count, and optional filters.
3. A guest holds a room by creating a booking.
4. Payment moves the booking to confirmed or records a failed attempt.
5. Cancellation releases inventory and calculates the applicable refund.

The implementation uses REST endpoints and an in-memory H2 database. Authentication, guest profiles, durable production storage, external payment integrations, and a user interface are outside the current scope.

## 2. Package responsibilities

```text
com.rupeek.hotelbooking
├── api          HTTP routes, request validation, and error responses
├── domain       Hotel, room, owner, booking, payment, and domain errors
├── repository   Storage contracts and H2/JPA adapters
├── entity       JPA table mappings
└── service      Booking rules, payment contract, and cancellation policy
```

- `api` translates HTTP payloads to service calls. It does not decide whether a booking is valid or inventory is available.
- `domain` contains the core data shapes and booking status values.
- `repository` defines interfaces the service depends on. The current adapters translate to/from JPA entities stored in H2.
- `entity` maps owners, properties, amenities, room types, and bookings to relational tables.
- `service` applies business rules and coordinates repositories and replaceable policy/processor interfaces.

## 3. Domain model

| Concept | Purpose |
| --- | --- |
| `OwnerGroup` | Represents an owner account and its property IDs. An individual owner is simply a group with one property. |
| `Property` | Belongs to an owner and carries location, star rating, amenities, and room types. |
| `RoomType` | Describes capacity, available inventory count, and nightly price for a room category. |
| `Booking` | Reserves one unit of a room type across a date interval for a guest count and amount. |
| `Payment` | Captures a payment attempt result from the configured processor. |

### Booking states

```text
                 payment succeeds
PENDING_PAYMENT --------------------> CONFIRMED
       |                                  |
       | payment fails                   | cancellation
       v                                  v
PAYMENT_FAILED ---------------------> CANCELLED
       |       cancellation              ^
       +---------------------------------+
```

`PAYMENT_FAILED` can be retried. Pending, failed, and confirmed bookings can be cancelled. A cancelled booking cannot be paid or cancelled again. Payment success and cancellation policy are behind interfaces so alternative providers or policies can be substituted.

## 4. Inventory and availability

A room type's `inventory` is the number of rooms available in that category. Each booking consumes one unit. Two date intervals overlap when:

```text
existing.checkIn < requested.checkOut
and requested.checkIn < existing.checkOut
```

This gives the standard `[check-in, check-out)` behavior: a guest may arrive on the date another guest checks out.

The service checks overlapping, non-cancelled bookings against the room type's inventory count. Search uses the same availability rule as booking, which avoids returning a property with no bookable room for the requested period. During booking creation, the H2 adapter locks the room type row with `PESSIMISTIC_WRITE`, checks overlapping rows, and writes the booking in the same transaction. This serializes booking attempts across application instances sharing that database. The in-memory unit-test path uses the service's per-room lock.

For booking creation, the check and write are synchronized on a key made from property ID and room type ID. This protects simultaneous requests within one running JVM. If inventory is 2, at most two overlapping bookings are accepted. For multiple application instances, the critical section must move into a database transaction with locking/conditional updates or another shared coordination mechanism.

## 5. Main request flows

### Property onboarding

1. `POST /api/owners` creates an `OwnerGroup` with an empty property list.
2. `POST /api/properties` validates owner, location, stars, room capacities, inventory, and prices.
3. The property is saved, then its ID is added to the owner's property list.

### Search

`GET /api/properties` applies optional filters for city, locality, minimum stars, amenities, guest capacity, nightly price bounds, and availability. Filters are independent service inputs; additional filters can be added locally to the property/room matching stage.

### Booking and payment

1. `POST /api/bookings` validates dates and guest count, loads the selected room type, asks `PricingStrategy` for the total, then atomically checks and reserves inventory by storing a pending booking.
2. `POST /api/bookings/{id}/payments` requires an `Idempotency-Key` header and delegates to `PaymentProcessor`.
3. The returned payment result controls whether the booking becomes `CONFIRMED` or `PAYMENT_FAILED`.

The sample processor succeeds for any non-empty method except the special value `FAIL`, which is useful for exercising the declined-payment path without a gateway. A request key and its complete result are stored on the booking. Repeating the same key returns that stored result without charging again; a new key is required for a deliberate retry. Per-booking synchronization also prevents two simultaneous requests with different keys from charging concurrently in this single process.

### Cancellation

`POST /api/bookings/{id}/cancellation` validates that the booking is still cancellable, asks `CancellationPolicy` for a refund when it was confirmed, and stores `CANCELLED`. Availability ignores cancelled bookings, so the room becomes searchable and bookable again.

## 6. API summary

| Method and path | Description |
| --- | --- |
| `POST /api/owners` | Create an owner group. |
| `POST /api/properties` | Add property and room types to an owner. |
| `GET /api/properties` | Search properties with optional query parameters. |
| `POST /api/bookings` | Place a booking hold. |
| `GET /api/bookings` | List bookings. |
| `GET /api/bookings/{id}` | Read a booking. |
| `POST /api/bookings/{id}/payments` | Submit a payment attempt. |
| `POST /api/bookings/{id}/cancellation` | Cancel a booking and return refund amount. |

Invalid input returns HTTP 400, missing records return 404, and unavailable inventory or an invalid lifecycle operation returns 409.

## 7. Persistence and extension seams

`HotelRepository` and `BookingRepository` keep service rules independent from the H2/JPA implementation. Replacing the adapters should not require rewriting the REST layer. JPA entities are separate from the service's domain records and are mapped inside the repository adapters.

`PaymentProcessor` allows card, UPI, wallet, or another payment implementation to be introduced without changing the booking lifecycle. `CancellationPolicy` allows refund rules to change without coupling them to booking state changes. `PricingStrategy` calculates the total for a stay; the default multiplies the room's nightly rate by the number of nights, while a dynamic strategy could consider seasonality, demand, or promotions.

Search currently uses readable in-service predicates because the data set is in memory and small. As filters grow, these predicates can be extracted into composable `PropertyFilter` contracts or a search specification object.

## 8. Known limitations and next steps

- Pending bookings do not expire automatically; they hold inventory until payment retry or cancellation.
- The H2 in-memory database is volatile and suitable only for local demonstration.
- Payment idempotency is stored in memory with the booking and therefore does not survive restarts or coordinate across service instances.
- Payment idempotency's in-process lock and result persistence are not coordinated across app instances; a production implementation should store payment attempts under a unique database key and transact state changes.
- Search returns property records rather than room-specific price/availability offers.

With more time, I would add expiring holds, database-backed idempotency records, payment/refund records, migrations, and API integration tests.

## 9. Concurrency boundaries

Room availability is protected by a pessimistic database row lock acquired within the transaction that checks overlapping bookings and saves a booking. This works across concurrent requests that share the H2 database. Payment attempts use a separate lock per booking in the service, so a replay in the same process observes the first completed result. For production replicas, payment keys should also be constrained and claimed transactionally in the database.

## 10. API documentation

Springdoc generates an OpenAPI 3 description from the REST controllers. Swagger UI is served at `/swagger-ui.html`, and the raw schema at `/v3/api-docs`.
