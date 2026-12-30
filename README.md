# Capto

**Paste any message. Capto finds what you have to do, and by when.**

Class announcements, emails and chats are full of deadlines that are easy to miss. Capto reads the message with an AI model and suggests tasks with their dates. You correct, accept or reject each one, and Capto follows it until it is done.

> **Status: MVP complete.** The next steps are in the [roadmap](#roadmap).

![The tasks suggested from a pasted message, next to the tasks to do and the figures](docs/web-page.png)

- [How it works](#how-it-works)
- [Architecture](#architecture)
- [Architecture choices](#architecture-choices)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [API](#api)
- [Tests](#tests)
- [Contributing](#contributing)
- [Roadmap](#roadmap)

## How it works

1. **Capture.** You paste a message. It is saved, then analyzed by Gemini.
2. **Suggest.** Each task found becomes a suggestion with a title, a deadline and a priority. A suggestion that looks like something you already have to do is marked as a possible duplicate.
3. **Decide.** You accept a suggestion, corrected if needed, or reject it. Nothing is added without your decision.
4. **Follow.** An accepted suggestion becomes an *engagement*, listed by nearest deadline until you complete it.
5. **Remind.** Capto emails you one day and two hours before the deadline, unless it is already done.
6. **Measure.** Three figures tell whether Capto helps: messages pasted per week, suggestions right the first time, deadlines met.

## Architecture

```mermaid
flowchart LR
    client([Browser]) -->|web page and API| gateway[gateway-service]
    gateway --> capture[capture-service]
    gateway --> task[task-service]
    capture -->|OpenFeign| task
    capture -->|HTTPS| gemini[[Gemini API]]
    capture --> captureDb[(capture)]
    task --> taskDb[(task)]
    gateway --> reminder[reminder-service]
    task -->|events| rabbit{{RabbitMQ}}
    rabbit --> reminder
    reminder --> reminderDb[(reminder)]
    reminder -->|SMTP| mail[[Email]]

    client -->|sign in| keycloak[Keycloak]
```

The gateway and the three services behind it check the tokens signed by Keycloak. Every service also reads its settings from config-service at startup and finds the others through discovery-service.

| Service | Port | Responsibility |
|---|---|---|
| config-service | 8888 | Settings of all the services |
| discovery-service | 8761 | Eureka registry |
| gateway-service | 8080 | Single entry point: serves the web page, refuses API requests without a valid token |
| task-service | 8081 | `Engagement`: what has to be done, before when |
| capture-service | 8082 | `Capture` and `Suggestion`: messages and the tasks found in them |
| reminder-service | 8083 | `Rappel`: emails sent before the deadlines |

### From a message to an engagement

```mermaid
sequenceDiagram
    actor User
    participant Capture as capture-service
    participant Gemini
    participant Task as task-service

    User->>Capture: paste a message
    Capture->>Capture: save the message
    Capture->>Gemini: extract the tasks
    Gemini-->>Capture: tasks as JSON
    Capture->>Task: open engagements?
    Task-->>Capture: engagements
    Capture-->>User: suggestions, duplicates marked
    User->>Capture: accept a suggestion
    Capture->>Task: create the engagement
    Task-->>Capture: created
    Capture-->>User: suggestion accepted
```

### From an engagement to a reminder

```mermaid
sequenceDiagram
    participant Task as task-service
    participant Rabbit as RabbitMQ
    participant Reminder as reminder-service
    actor User

    Task->>Task: save the engagement and its event together
    Task->>Rabbit: publish the event
    Rabbit-->>Task: stored in a queue
    Task->>Task: delete the event
    Rabbit->>Reminder: deliver
    Reminder->>Reminder: plan or cancel the reminders
    Note over Reminder: when the time comes
    Reminder->>User: email
```

task-service publishes on the exchange `capto.engagements`:

| Event | Routing key | Sent when an engagement is | Effect |
|---|---|---|---|
| `EngagementConfirme` | `engagement.confirme` | created, edited or reopened | Plans the reminders, again if the deadline changed |
| `EngagementCloture` | `engagement.cloture` | completed or deleted | Cancels the reminders not sent yet |

### Accounts and private data

```mermaid
sequenceDiagram
    actor User as Web page
    participant Keycloak
    participant Gateway as gateway-service
    participant Capture as capture-service
    participant Task as task-service

    User->>Keycloak: sign up or sign in, with PKCE
    Keycloak-->>User: signed JWT, valid for 5 minutes
    User->>Gateway: request with the JWT
    Gateway->>Gateway: check the JWT
    Gateway->>Capture: same request, same JWT
    Capture->>Capture: check the JWT, read the user
    Capture->>Task: call with the JWT of the user
    Task->>Task: check the JWT, search only their data
```

The check covers the signature, the expiry date, the issuer and the audience `capto-api`. The public keys come from Keycloak, so no secret is shared.

Two claims are used: `sub` is the owner of the data, `email` receives the reminders. The owner is never read from the request.

### Inside a service

task-service, capture-service and reminder-service have the same four packages. Dependencies point towards the domain, so the business rules are tested without Spring, a database or the network.

| Package | Content |
|---|---|
| `domain` | Entities and business rules, in plain Java |
| `application` | Use cases, and the interfaces they need from outside |
| `infrastructure` | Implementations of these interfaces: JPA, OpenFeign, Gemini, RabbitMQ, email |
| `web` | REST controllers, DTOs and error handling |

The web page is in [`gateway-service`](gateway-service/src/main/resources/static), in plain JavaScript modules, with no build step. It only uses the public API.

## Architecture choices

| Choice | Reason |
|---|---|
| **One database per service** | A service can change its tables without breaking another. Data is only shared through the APIs. |
| **Routes built from Eureka** | A new service needs no change in the gateway. It is published only if it registers with `exposed: "true"`, so an internal service is never open by accident. |
| **Synchronous call to check duplicates** | The user is waiting for the suggestions, and the duplicates are part of the answer. If task-service is down, the suggestions are still returned, with `duplicatesChecked: false`. |
| **Asynchronous events for reminders** | Planning an email must not slow down or block the confirmation of a task, even when reminder-service or RabbitMQ is down. |
| **Events saved with the engagement** | An event is written in the same transaction, then sent to RabbitMQ and deleted once a queue has it. None is lost, and none announces a change that was not saved. |
| **Events numbered** | RabbitMQ can deliver an event twice or late. reminder-service ignores one that is not newer than the last. A message it cannot process goes to a dead letter queue. |
| **A reminder rather twice than never** | An email is recorded after the mail server accepts it. Only a crash between the two could repeat it. When the mail server is down, Capto tries again every 5 minutes until the deadline. |
| **The AI only suggests** | A model can misread a date. The user confirms every engagement, and Capto remembers which suggestions had to be corrected. |
| **Message saved before the analysis** | AI models can be overloaded. The message is never lost and the analysis can be started again. |
| **Several Gemini models, in order** | When one is overloaded or out of quota, the next one answers. |
| **The engagement takes the id of the suggestion** | If a network failure hides the answer, accepting again does not create a second engagement. |
| **Flyway owns the schema** | Every change of the database is versioned. Hibernate only validates. |
| **Keycloak for the accounts** | Passwords, sign up, email verification and tokens are left to a proven server. Capto never sees a password. |
| **JWT checked by the gateway and by each service** | A service stays protected when it is called without the gateway. |
| **Token of the user forwarded between services** | capture-service has no special rights: task-service only gives it what the user can see. |
| **404 for the data of someone else** | Every search includes the owner. The answer does not reveal that the data exists. |
| **Web page served by the gateway** | The page and the API have the same address, so no other site needs to be allowed to call the API. |
| **Tokens kept in memory by the page** | They are never written in the browser storage. After a reload, Keycloak recognizes the user with its own cookie. |
| **Figures computed by the service that owns the data** | No service reads the data of another one. The APIs return counts, so a figure without data is not shown as 0%. |
| **Verified email required** | Nobody can send reminders to an address that is not theirs. |

**Stack:** Java 21, Spring Boot 4.2, Spring Cloud 2026.0, PostgreSQL 17, Flyway, OpenFeign, RabbitMQ, Keycloak, Docker Compose, Testcontainers, Playwright.

## Getting started

You need Java 21, Docker and a [Gemini API key](https://aistudio.google.com). The free tier is enough.

```sh
git clone https://github.com/MouhebAH/Capto.git
cd Capto
cp .env.example .env            # then set GEMINI_API_KEY
./mvnw package -DskipTests
docker compose up --build
```

Wait until the services are registered on http://localhost:8761, then open **http://localhost:8080**:

1. **Create an account**, open the verification email in [Mailpit](http://localhost:8025) and choose your password.
2. **Paste a first message**, for example *"The report is due on Thursday before midnight."*
3. **Check the suggestions** and add the right ones to your tasks.

Local tools:

| | |
|---|---|
| Eureka, registered services | http://localhost:8761 |
| Mailpit, emails sent by Capto | http://localhost:8025 |
| Keycloak, users and settings (`admin` / `admin`) | http://localhost:8180 |
| RabbitMQ, exchanges and queues (`capto` / `capto`) | http://localhost:15672 |

`docker compose down` stops everything and keeps the data. Add `-v` to delete it.

> This setup is for local development. Before putting Capto online: start Keycloak in production mode with HTTPS, delete the client `capto-dev`, which exists to get a token from the command line, and change every default password.

## Configuration

Set these variables in `.env`. The settings of each service are in [`config-service`](config-service/src/main/resources/configurations).

| Variable | Default | |
|---|---|---|
| `GEMINI_API_KEY` | | Without it, messages are saved but not analyzed |
| `GEMINI_MODELS` | `gemini-3.8-flash,gemini-3.5-flash-lite` | Models, in the order they are tried |
| `TASK_DB_PASSWORD` | `capto` | Password of the task database |
| `CAPTURE_DB_PASSWORD` | `capto` | Password of the capture database |
| `REMINDER_DB_PASSWORD` | `capto` | Password of the reminder database |
| `RABBITMQ_PASSWORD` | `capto` | Password of RabbitMQ |
| `KEYCLOAK_ADMIN_PASSWORD` | `admin` | Password of the Keycloak administrator |
| `KEYCLOAK_DB_PASSWORD` | `keycloak` | Password of the Keycloak database |
| `REMINDERS_BEFORE` | `1d,2h` | How long before the deadline each reminder is sent |
| `MAIL_HOST`, `MAIL_PORT` | Mailpit | Mail server |
| `MAIL_SECURE` | `false` | `true` to sign in and encrypt with STARTTLS |
| `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | | Account that sends the emails |

The passwords and the realm are only read at the first start, when the data is created. The realm is in [`docker/keycloak`](docker/keycloak/capto-realm.json).

By default the emails stay in Mailpit. [`.env.example`](.env.example) shows how to send real ones with Gmail.

Messages are sent to Google with `store: false`. On the free tier, Google may still use them to improve its products, so avoid sensitive content.

## API

To call the API from the command line, get a token, valid for 5 minutes, with the account created on the page:

```sh
TOKEN=$(curl -s http://localhost:8180/realms/capto/protocol/openid-connect/token \
  -d grant_type=password -d client_id=capto-dev \
  -d username=you@example.com --data-urlencode 'password=your password' \
  | sed 's/.*"access_token":"\([^"]*\)".*/\1/')

curl -X POST http://localhost:8080/api/capture-service/captures \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"text": "The report is due on Thursday before midnight.", "source": "ANNOUNCEMENT"}'
```

All paths start with `http://localhost:8080/api/<service-name>`. Every request needs the header `Authorization: Bearer <token>`, and only reaches the data of its user. Errors follow [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457).

### capture-service

| Method | Path | |
|---|---|---|
| POST | `/captures` | Save a message and analyze it |
| GET | `/captures?page=0&size=20` | List, most recent first |
| GET | `/captures/{id}` | Read |
| POST | `/captures/{id}/analysis` | Analyze again after a failure |
| POST | `/captures/{id}/suggestions/{suggestionId}/accept` | Create the engagement with the confirmed values |
| POST | `/captures/{id}/suggestions/{suggestionId}/reject` | Ignore the suggestion |
| DELETE | `/captures/{id}` | Delete, the engagements already created are kept |
| GET | `/statistics?timeZone=Africa/Tunis` | Captures of the last 8 weeks, suggestions decided and accepted unchanged |

`source` is `ANNOUNCEMENT`, `EMAIL`, `CHAT` or `OTHER`. Dates are read in `Africa/Tunis` unless the request contains another `timeZone`.

### task-service

| Method | Path | |
|---|---|---|
| POST | `/engagements` | Create |
| GET | `/engagements?status=OPEN&page=0&size=20` | List, nearest deadline first |
| GET | `/engagements/{id}` | Read |
| PUT | `/engagements/{id}` | Edit, refused once completed |
| POST | `/engagements/{id}/complete` | Mark as done |
| POST | `/engagements/{id}/reopen` | Reopen |
| DELETE | `/engagements/{id}` | Delete |
| GET | `/statistics` | Engagements settled, meaning completed or overdue, and completed on time |

### reminder-service

| Method | Path | |
|---|---|---|
| GET | `/rappels?status=PLANNED&page=0&size=20` | List, earliest first |

`status` is `PLANNED`, `SENT`, `CANCELLED` or `MISSED`, when the deadline passed before the email could be sent.

## Tests

| Level | Checks | Command |
|---|---|---|
| Unit | Business rules, controllers, Gemini answers | `./mvnw test` |
| Integration | Each service with real PostgreSQL, RabbitMQ and mail servers, the other services simulated | `./mvnw verify` |
| End to end | Full journeys through the API and in a browser, on the stack of `compose.yaml` | `./mvnw verify -Pe2e` |

Each command also runs the levels above it. Integration and end-to-end tests need Docker, and the end-to-end tests need the ports of `compose.yaml` free. Their first run downloads the browser. Gemini is always simulated: no test needs a key.

## Contributing

1. **Issue.** Every change starts with a labelled issue that gives its context, tasks and acceptance criteria.
2. **Branch.** Named after its content: `feature/…`, `fix/…`, `docs/…`.
3. **Commits.** [Conventional Commits](https://www.conventionalcommits.org), for example `feat(task): …`. One commit, one purpose.
4. **Pull request.** Opened against `main`, labelled, and linked to its issues with `Closes #…`. `./mvnw verify -Pe2e` must pass.
5. **Merge.** With a merge commit. Nobody pushes to `main` directly.

A new service is a Maven module that follows the four packages above, with its settings in config-service, its own database and its entry in `compose.yaml`.

## Roadmap

**Done**

- Dynamic gateway, central configuration and discovery
- Engagements and their deadlines
- Suggestions from a pasted message, with duplicate check
- Reminders by email
- Accounts and private data
- Web page and usage figures

**Later**

- Mobile app, WhatsApp and Gmail connection, photo and voice capture, calendar sync
