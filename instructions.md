# Rafiq agent instructions

## Scope and delivery

- Read the relevant module, milestone, and design sections in [Rafiq Project Spec V4](Rafiq_Project_Spec_V4.md) before changing behavior. Section 5 describes build order and modules, Sections 6–8 define milestone scope, and Section 17.3 records open decisions. Keep suggested features and frozen packs out of the assigned slice unless the team has included them.
- Rafiq is an Arabic-first exam planner for Egyptian university students. A class leader publishes to the Class Vault once, then members receive the items in their workspace and plan. Preserve personal mode for students who have yet to join a class, and keep individual study progress private.
- Plan for all of V1, the starred V2 requirements, and selected V3 work. Build a thin, demoable slice first with a screen, API, data change where needed, and a test. For each phase, review its ERD, Flyway migrations, OpenAPI contract, and component and sequence diagrams before coding. Record significant design decisions and changes since the proposal.

## Frontend layout and conventions

Use `feat/landing-foundation` at `23e372e` as the layout reference across feature branches.

| Path under `frontend/src` | Put here |
| --- | --- |
| `features/<feature>/` | Feature page, its CSS module, and an `index.ts` that exposes the feature entry point |
| `features/<feature>/sections/<Section>/` | Page sections and section-local behavior |
| `components/layout/<Component>/` | Shared frames and layout primitives |
| `components/ui/<Component>/` | Reusable controls and visual components |
| `controllers/` | Page-level controller hooks and app-wide controller context |
| `models/interfaces/` | API request and response DTOs grouped by feature |
| `models/` | Domain models and mapping from transport data |
| `services/` | API services and the shared HTTP client, with service tests in `services/__tests__/` |
| `config/`, `styles/` | Environment configuration and utilities, plus shared design tokens and base styles |

Use `<Name>.view.tsx`, `<Name>.module.css`, and `index.ts` for each page, section, or shared component. Add `<Name>.controller.ts` for section-local behavior when it needs its own controller. Keep views focused on rendering and interaction, and put page-level state and orchestration in a hook such as `useLandingController.ts`. Reuse shared primitives, tokens, and workspace tools across features.

Build for Arabic and RTL first, with English support and readable mixed-direction text. Use logical CSS properties, support light and dark themes and reduced motion, and follow the spec’s WCAG 2.2 AA target. Provide keyboard access and pair risk colors with text or an icon. Use calm, Egyptian-friendly Arabic and plain English.

## DTO and API conventions

- Define the wire contract in `frontend/src/models/interfaces/<feature>.dto.ts`. Name top-level contracts by operation and direction, following `LandingPageResponseDto`. Use named DTOs for reusable nested items such as `FaqItemDto` and inline object types for one-off section groups. Use `readonly` properties, `ReadonlyArray<T>` for collections, and literal unions for constrained values such as `'ar' | 'en'`.
- Match the API contract for field names, optionality, and allowed values. Update the OpenAPI contract, backend payload, frontend DTO, mapping, and affected tests together when the API changes.
- Use the shared `HttpClient` through `IHttpClient` in API services. Follow the landing service pattern of reading a typed DTO and mapping it at the service boundary with `LandingDomainModel.fromApiDto(...)`. Controllers consume the mapped result and supply the view with its data and actions. Use the injectable client to test the request and mapping without a live API.
- The reference commit contains the landing DTO and service call, plus empty domain model, controller, and page entry files. Complete and verify the wiring when the assigned feature requires it. The reference commit establishes no Java DTO convention.
- Render frontend pages inside the shared landing frame, canvas, and navbar from `App.tsx`. Reuse the landing tokens, typography, and app configuration for theme and locale. Declare page routes in `App.tsx` with React Router. Use `Link` for known internal routes, `AppLink` for links that may point to a file or external site, and URL search parameters for Resource tabs. Keep the shared navigation visible at mobile widths.

## Resource tab

- Start `feat/resource-tab` from the latest `dev` and merge it back through a tested PR. If the Resource tab depends on shared components, design tokens, or routing from `feat/landing-foundation`, merge and verify the landing PR in `dev` first. If Resource tab work has already started, bring in the updated `origin/dev` after landing merges.
- Put the resource page and sections in `frontend/src/features/resources/`, its API DTOs in `frontend/src/models/interfaces/resources.dto.ts`, and its API service in `frontend/src/services/`. Reuse shared components and tokens from `dev`, keep resource-specific styles in CSS modules, and limit shared app changes to the wiring the tab needs.
- Coordinate changes to routing, navigation, `base.css`, `tokens.css`, and frontend dependency files. If several features need the same shared change, merge it once in a small PR to `dev` so each branch can pick it up.
- Before merging, fetch and merge the latest `origin/dev` into the feature branch. Resolve overlaps there and preserve both features’ wiring. Run the relevant frontend tests and build, then verify the landing page loads and the Resource tab opens through normal navigation.
- Keep Resource tabs, cards, and search results visible whenever there are no items to display, including when an API returns no data or a request fails. Show a short, contextual message in place, such as “You’re all caught up” for an empty deadline list or “No sheets or labs to show right now” when the list cannot be loaded. Use a quiet loading state while the request is pending. Avoid “Unavailable” notices and “Try again” buttons for these empty states.
- Use the shared Filters menu on the Resource page so click-away and Escape dismissal apply across current and future tabs. Keep the menu overlaid so opening it leaves the surrounding layout in place.
- When an inner list needs scrolling, apply the shared `themed-scrollbar` class from `frontend/src/styles/controls.css` to the scroll container. Give the container a maximum height and keyboard access, as in Sheets & Labs. Use `overflow-y: auto` and reserve no scrollbar gutter so the track appears only when content overflows. The shared style uses the project’s teal thumb and papyrus track.
- Use the shared `themed-select` class from `frontend/src/styles/controls.css` for dropdowns on every Resource tab, including search filters and Saved folder selectors. Keep native select semantics for keyboard and assistive technology. Browsers that support styling the option picker use the same project tokens for its background, hover, and selected states.

## Backend and data boundaries

- Use Java 21 with Spring Boot and JPA/Hibernate. Organize the backend as a modular monolith with a package per module. Access another module’s data through its interface. Use Flyway for schema changes, local PostgreSQL for development, and Aurora PostgreSQL-compatible in AWS. Use the `FileStore` boundary for local disk and S3 when implementing file storage.
- Enforce ownership, scoped roles, and class membership on the server for each relevant query, mutation, and download. Audit privileged actions, keep secrets in environment variables or AWS Secrets Manager, and keep credentials and sensitive data out of logs. Follow Section 12 for auth, uploads, and privacy.
- Keep published class items distinct from each member’s personal status, notes, and plan. Where publishing or sync can retry, make the operation idempotent and preserve personal work when class items change. Treat uploads, pasted text, and AI responses as untrusted. Validate generated output against a fixed schema, enforce source access, and require leader review before publishing intake suggestions.

## Verification and collaboration

- Write test cases before implementation. Run `./mvnw -B verify` from `backend/` for backend changes. The spec targets at least 60% backend coverage and a passing regression suite at each milestone.
- Run `npm ci`, `npm test -- --watchAll=false`, and `npm run build` from `frontend/` as applicable. Check the current CI workflow for lint and formatting commands. Verify user-facing changes through their normal entry points, including RTL and keyboard behavior where relevant.
- Link each story’s PR to Jira. Start feature branches from `dev` and open tested PRs back into `dev`. Use the Resource tab workflow above for shared changes and integration checks on future features as well. The spec describes a separate milestone branch scheme. Confirm with the team before changing release branch or CI policy.
- Milestone delivery includes a working AWS deployment and a runnable package with a JAR, built web app, README, and run script for local PostgreSQL and local file storage. Follow the spec’s delivery path without Docker Compose.
