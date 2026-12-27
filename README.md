# Capto

Capto turns the messages we receive every day (announcements, emails, chats) into deadlines and reminders.
You paste a message, an AI model suggests what you have to do and by when, and you confirm each suggestion before it is saved.

Built with Spring Boot 4.2, Spring Cloud 2026.0, Java 21 and PostgreSQL.

## Services

| Service | Port | Role |
|---|---|---|
| config-service | 8888 | Settings shared by all services |
| discovery-service | 8761 | Eureka registry |
| gateway-service | 8080 | Single entry point, routes built from the registry |
| task-service | 8081 | Engagements: what has to be done, and before when |

The next services are listed in the [roadmap](docs/roadmap.md).

A service is reachable at `/api/<service-name>/**` once it registers in Eureka with the metadata `exposed: "true"`. No route is declared by hand.

## Run

Requires Java 21 and Docker.

```sh
./mvnw package -DskipTests
docker compose up --build
```

The API is on http://localhost:8080 and the Eureka dashboard on http://localhost:8761.

```sh
curl -X POST http://localhost:8080/api/task-service/engagements \
  -H 'Content-Type: application/json' \
  -d '{"title": "Submit the report", "dueAt": "2026-12-31T23:59:00+01:00", "priority": "HIGH"}'
```

## Engagement API

| Method | Path | |
|---|---|---|
| POST | `/engagements` | Create |
| GET | `/engagements?status=OPEN&page=0&size=20` | List, nearest deadline first |
| GET | `/engagements/{id}` | Read |
| PUT | `/engagements/{id}` | Edit, refused once completed |
| POST | `/engagements/{id}/complete` | Mark as done |
| POST | `/engagements/{id}/reopen` | Reopen |
| DELETE | `/engagements/{id}` | Delete |

## Tests

```sh
./mvnw test           # unit
./mvnw verify         # unit + integration, on a real PostgreSQL
./mvnw verify -Pe2e   # everything, plus a journey through the full stack
```

Integration and end-to-end tests need Docker. Stop the running stack before the end-to-end test, both use port 8080.
