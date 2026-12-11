# Gatherwell Event Platform

Gatherwell is a small full-stack event management and free-registration app. Organizations can create and publish events, shape a public landing page, configure registration fields and ticket limits, and manage/export their guest list.

## Technology choices

- **Backend:** Java 8, Spring Boot 2.7.18, Spring MVC, Spring Data JPA and Spring Security. These are compatible with Java 8 and provide conventional REST, persistence and session-based authentication patterns.
- **Database:** H2 file database for local development and PostgreSQL for deployment. Flyway manages schema migrations; Hibernate validates the schema at startup instead of changing it automatically.
- **Frontend:** React 18.2 with Vite 6. The frontend calls the backend through a development proxy, so local browser requests use one origin.
- **Runtime note:** The backend source and bytecode target Java 8. The container build uses Java 8; use JDK 8 locally to match CI exactly.

## Prerequisites

- JDK 8
- Maven 3.6+
- Node.js 20+ and npm

## Run locally

Start the backend in one terminal:

```powershell
cd backend
mvn spring-boot:run
```

Leave this terminal running while you use the app. The Vite development server forwards `/api` requests to `http://localhost:8080`; starting only the frontend is not enough for login or registration to work.

Start the frontend in another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Create an organization account to use the dashboard. The development database is stored under `backend/data/` and is excluded from Git.

No secrets are required for local development. `.env.example` documents supported backend environment variables; Spring reads environment variables directly, so export them in your terminal or deployment settings. The H2 console is disabled by default.

## Main features

- Organization sign-up, login, logout and isolated event management. Passwords are BCrypt-hashed; authenticated browser sessions use CSRF protection.
- Event create, edit, publish/unpublish and delete (deletion is prevented once registrations exist).
- Editable/reorderable page sections, a live page preview, event banner URL, and configurable color/font styling.
- Configurable registration fields and ticket categories.
- Public event pages with server-side required/email/phone/option validation and ticket availability.
- Per-event participant search and CSV export.
- Organization dashboard with event and registration counts.
- Responsive layouts, basic loading, empty and error states.

## Assignment coverage

| Requirement area | Implementation | Verification |
| --- | --- | --- |
| Organization accounts and protected workspace | Sign-up, login/logout, session and CSRF protection, per-organization event ownership | `EventPlatformApiIntegrationTest` |
| Event creation and management | CRUD, publish state, event details, page sections, registration fields, ticket categories and theme settings | `EventServiceTest`, `EventPlatformApiIntegrationTest` |
| Public event and guest registration | Published event page, required field validation, ticket selection, registration window and capacity checks | `EventServiceTest`, `EventPlatformApiIntegrationTest` |
| Dashboard and participant management | Event/registration counts, guest search/filter, and spreadsheet-safe CSV export | `EventPlatformApiIntegrationTest` |
| Deployment and maintainability | Java 8-targeted backend, React/Vite frontend, Render blueprint, Docker Compose, CI, API docs and function-level comments | Maven verification, frontend tests/build, CI workflow |

This covers the implemented core event-platform scope. The additional features listed under [Assumptions and limitations](#assumptions-and-limitations), such as an admin role, email delivery, uploads, QR tickets, and charts, are not part of this MVP.

## API outline

Authenticated routes use the organization session cookie and require the `X-XSRF-TOKEN` header on state-changing requests. `GET /api/auth/csrf` initializes a CSRF token for browser clients.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Create an organization account |
| POST | `/api/auth/login` | Start an authenticated session |
| POST | `/api/auth/logout` | End the session |
| GET | `/api/auth/me` | Current organization profile |
| GET | `/api/dashboard` | Organization summary and event list |
| GET, POST | `/api/events` | List or create the current organization's events |
| GET, PUT, DELETE | `/api/events/{id}` | Read, update or delete an owned event |
| GET | `/api/events/{id}/registrations` | Search/filter registrations for an owned event |
| GET | `/api/events/{id}/registrations.csv` | Download the participant list |
| GET | `/api/public/events/{slug}` | Read a published public event |
| POST | `/api/public/events/{slug}/registrations` | Register a participant for a free ticket |
| GET | `/actuator/health` | Deployment health check |

An event payload contains its event details and the `sections`, `fields`, and `ticketCategories` arrays. A registration submits `{ "ticketCategoryId": 1, "answers": { "fullName": "Ada", "email": "ada@example.com" } }`. The response contains a generated `registrationCode`, participant details, ticket category, timestamp, and saved answers. Public slugs are unique across the platform.

## Data model

```text
Organization 1 ─── * Event 1 ─── * TicketCategory
                         │
                         └──────── * Registration * ─── 1 TicketCategory
```

Organization-owned events store the landing-page sections and dynamic registration-field definitions as JSON text to preserve their order and configurable shape. Ticket categories and registrations use relational tables so capacity, ownership, and guest data can be queried. The registration table stores submitted answers as JSON text and also keeps normalized name, email and phone fields for search/export.

## Tests and build

Backend verification (database URL parsing, authentication, ownership, event validation, registration capacity, required answers, and CSV safety):

```powershell
cd backend
mvn -B verify
```

Frontend tests (registration-field rendering and value changes) and production build:

```powershell
cd frontend
npm ci
npm test
npm run build
```

## Project structure and change impact

| Area | Main files | Why changes here matter |
| --- | --- | --- |
| Account and session security | `backend/src/main/java/com/addon/eventplatform/organization/AuthController.java`, `backend/src/main/java/com/addon/eventplatform/config/SecurityConfig.java` | Registration, login, logout, CSRF, and protected routes. Keep the frontend request helper and integration tests in sync with authentication changes. |
| Event rules and ownership | `backend/src/main/java/com/addon/eventplatform/event/EventService.java`, `backend/src/main/java/com/addon/eventplatform/event/EventController.java`, `backend/src/main/java/com/addon/eventplatform/event/EventRepository.java` | Event CRUD, owner checks, registration validation, and ticket capacity. Service changes affect dashboard, event editing, public registration, and guest lists. |
| API data contract | `backend/src/main/java/com/addon/eventplatform/event/ApiModels.java`, `frontend/src/App.jsx`, `frontend/src/api.js` | Request and response fields are shared between Java and React. Update both sides and their tests when a contract field changes. |
| Database schema | `backend/src/main/resources/db/migration/`, entity classes in `backend/src/main/java/com/addon/eventplatform/` | Add a Flyway migration when a persisted field or relationship changes; keep entity mappings and test database schemas aligned. |
| Frontend presentation | `frontend/src/App.jsx`, `frontend/src/styles.css` | Components and form behavior live in `App.jsx`; shared visual and responsive rules live in `styles.css`. Keep labels, keyboard focus, and mobile layouts usable. |
| Build and deployment | `Dockerfile`, `render.yaml`, `compose.yaml`, `.github/workflows/ci.yml` | The root Dockerfile packages both frontend and backend. Keep the local Compose database, Render environment, and CI build settings consistent. |

Backend controller and service methods include Javadocs describing their behavior and important effects. The frontend documents its main components and state-changing handlers. Simple entity accessors and presentational values are left uncommented to keep the code readable.

## Container deployment

The root `Dockerfile` builds the React assets and packages them with the Java 8 Spring Boot application. Use this same full-stack image for local containers and Render; there is no separate backend Dockerfile.

Run the full stack locally with Docker Compose:

```powershell
docker compose up --build
```

Open `http://localhost:8080`. Compose starts PostgreSQL and applies Flyway migrations automatically. Its fallback database password is for local development only; set `POSTGRES_PASSWORD` to a private value before using Compose on a shared machine.

## Render deployment

The root `render.yaml` defines one Render Docker web service. Its root `Dockerfile` builds the React frontend and packages it with the Java 8 Spring Boot API, so the browser and API share one HTTPS origin. Render can create the service from the Blueprint:

1. Push the repository to GitHub and connect it in Render.
2. Select **New + > Blueprint** and choose this repository.
3. In the service's **Environment** settings, set `DATABASE_URL` to a fresh Neon direct PostgreSQL connection string. Keep it private; do not commit it or share it in chat.
4. Deploy and wait for `/actuator/health/readiness` to pass.

The blueprint sets secure session cookies, disables the H2 console, and validates the database schema. The application converts Neon `postgresql://` URLs to JDBC and maps `channel_binding=require` to pgJDBC's `channelBinding=require`. Use Neon’s direct (non-pooled) connection string for this long-running service. Rotate the database password if it has been exposed and enter the replacement only in Render's environment settings.

Open the Render service URL to use the app. Registration, login, and API calls use same-origin `/api` routes, so no frontend proxy URL or separate CORS origin is required. If `/api/auth/csrf` displays the React page instead of returning a plain-text token, confirm the Render service deployed the root Dockerfile and passed its readiness health check.

## Continuous integration

`.github/workflows/ci.yml` runs backend verification with Java 8, frontend unit tests, the optimized frontend build, and the full-stack Docker image build for pushes and pull requests.

## Assumptions and limitations

- This MVP uses one standard event page layout and URL-based banner images; upload/storage integration is not configured.
- The app enforces event ownership on the server and public registration availability/capacity in a database transaction. Administrators, multiple templates, drag-and-drop section ordering, charts, QR tickets, and participant registration emails are not implemented.
- H2 is for local development and tests. Production uses PostgreSQL with Flyway-managed schema changes and Hibernate schema validation.
- Email confirmation delivery requires a provider and credentials; the app currently presents the registration confirmation page and ID only.
- Event-page sections are editable text blocks with an up/down ordering control. Rich media and specialized section editors are follow-up work.
- Authentication is organization-only; there is no platform-admin role.
- Test credentials are created locally through sign-up; no shared default credentials are included.
- Email confirmations, persistent/shared HTTP sessions, rate limiting, and database backup policy are not provisioned by this repository. Configure and verify these before a higher-availability production launch.
