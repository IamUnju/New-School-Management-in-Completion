# ADR 0001: Modular monolith with one PostgreSQL schema per module

- Status: accepted
- Date: 2026-11-29

## Context
One team builds a system with 14 business areas (students, finance, examinations, ...) for many schools.
Microservices would add network failures, distributed transactions and operational cost with no benefit yet.

## Decision
- One Spring Boot application and one PostgreSQL database; each module owns one schema (`core`, `finance`, ...).
- Modules are packages directly under `com.schoolmanagement`. Another module may use only the module's public
  `XxxApi` interface and its `events` package. Spring Modulith verifies this in `ModularityTests` on every build.
- Cross-module references are plain UUID columns; no JPA relationships across modules.
- Modules communicate asynchronously through domain events delivered after commit. The Spring Modulith JDBC
  event publication registry (`public.event_publication`) persists every event so failed listeners are retried.
- `reporting` is read-only and the only module allowed to read across schemas, through SQL views.

## Consequences
- Simple deployment (one container), real ACID transactions inside a module.
- A module can later be extracted into a service because its data and API boundaries are already enforced.
