# Roadmap

The MVP is built in five steps. A step is finished when its unit, integration and end-to-end tests pass.

| Day | Scope | Status |
|---|---|---|
| 1 | Config, discovery and gateway. task-service: engagements with Flyway and DTOs | Done |
| 2 | capture-service: Gemini suggestions, duplicate check through OpenFeign, confirmation of a suggestion | Done |
| 3 | reminder-service: `EngagementConfirme` event on RabbitMQ, scheduled reminder emails | |
| 4 | Keycloak: sign up, sign in, JWT checked by the gateway and the services, data separated per user | |
| 5 | Web page, usage figures, report | |

## After the MVP

Mobile app, WhatsApp and Gmail connection, photo and voice capture, calendar sync.
