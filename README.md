# Hotel Booking Service

A small Java 17 and Spring Boot backend for discovering hotels, onboarding properties, making bookings, taking mock payments, and cancelling bookings.

The project is intentionally focused on the main booking journey. The current adapter uses an in-memory H2 database, so data resets whenever the application restarts. Repository interfaces isolate persistence so an alternate database adapter can be introduced later.

## Run the service

```bash
mvn spring-boot:run
```

Run the business tests with:

```bash
mvn test
```

The service listens on `http://localhost:8080` by default.

## Try the API

Create an owner account:

```bash
curl -X POST http://localhost:8080/api/owners \
  -H 'Content-Type: application/json' \
  -d '{"name":"Acme Stays"}'
```

Create a property using the returned owner `id`:

```bash
curl -X POST http://localhost:8080/api/properties \
  -H 'Content-Type: application/json' \
  -d '{"ownerId":"OWNER_ID","name":"City Hotel","location":{"city":"Pune","locality":"Koregaon Park"},"stars":4,"amenities":["wifi","pool"],"roomTypes":[{"id":"deluxe","name":"Deluxe","capacity":2,"inventory":3,"nightlyRate":4500}]}'
```

Search properties. Dates use ISO format (`YYYY-MM-DD`); amenities can be repeated:

```bash
curl 'http://localhost:8080/api/properties?city=Pune&checkIn=2027-01-10&checkOut=2027-01-12&guests=2&minStars=3&amenities=wifi'
```

The main endpoints are:

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/api/owners` | Create an owner account |
| `POST` | `/api/properties` | Add a property and room types to an owner |
| `GET` | `/api/properties` | Search by location, dates, guests, price, stars, and amenities |
| `POST` | `/api/bookings` | Hold a room for a date range |
| `POST` | `/api/bookings/{id}/payments` | Attempt payment |
| `POST` | `/api/bookings/{id}/cancellation` | Cancel and calculate the refund |
| `GET` | `/api/bookings` | List bookings |
| `GET` | `/api/bookings/{id}` | Read one booking |

Payment requests require an `Idempotency-Key` header. Repeating a request with the same key returns the original payment result; use a new key for a deliberate retry after a decline. Payment accepts any non-empty method name. Sending `FAIL` simulates a declined payment; a declined booking stays held and can be retried or cancelled.

## Swagger / OpenAPI

Start the application with `mvn spring-boot:run`, then open **[Swagger UI](http://localhost:8080/swagger-ui.html)** in your browser. Expand an endpoint to inspect its parameters and request schema, choose **Try it out**, enter the values, and select **Execute** to send the request to the running service.

The generated OpenAPI 3 JSON document is available at `http://localhost:8080/v3/api-docs`.

For the payment endpoint (`POST /api/bookings/{id}/payments`), include an `Idempotency-Key` header. Reuse the same key to safely replay a request and receive its original result; use a new key for a new payment attempt.

The H2 console is available at `http://localhost:8080/h2-console` with JDBC URL `jdbc:h2:mem:hotelbooking`, username `sa`, and a blank password.

## Key assumptions

- One owner group can own one property or many properties; a standalone owner is represented by the same model.
- Room inventory is a count for each room type. Bookings request one room and a guest count that must fit that room's capacity.
- Date ranges are half-open: check-in is included and check-out is excluded. Two stays are allowed to meet on the same check-out/check-in date.
- A booking first enters `PENDING_PAYMENT`. A successful payment confirms it; a failure leaves it retryable. Cancellation releases its inventory.
- The sample cancellation policy gives a full refund for confirmed bookings. Pending or failed payments have no refund amount.
- Prices are per room, per night. The booking total is nightly rate multiplied by the number of nights.
- Booking totals are calculated through a `PricingStrategy`; the default strategy uses the configured nightly rate.
- Inventory is serialized per room type by a database row lock during booking creation. Payment attempts are serialized per booking in this process.
- Hibernate creates/updates the local H2 schema from the JPA entities at startup; this is for the exercise and not a production migration strategy.
- `mvn` needs access to Maven Central on the first build to download dependencies.

See [DESIGN.md](DESIGN.md) for the domain model, request flows, and implementation trade-offs.
# hotel-booking-backend
