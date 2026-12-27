# ADR 0002: Multi-tenancy with a shared schema and a Hibernate tenant filter

- Status: accepted
- Date: 2026-11-29

## Decision
- All schools share the same tables; school-owned tables carry `school_id`.
- The current school comes from the JWT (`school_id` claim). `TenantResolutionFilter` puts it in `TenantContext`.
  Only a Super Administrator may switch school, with the `X-School-Id` header.
- Entities extending `TenantOwnedEntity` get the Hibernate filter `tenantFilter`, which is **auto-enabled on every
  session** and also applies to load-by-id. Its parameter is resolved from `TenantContext` at query time.
  Without a school the filter uses the nil UUID, so queries return nothing: it fails closed.
- `school_id` is stamped on insert from `TenantContext`; an insert without a school fails.
- Child tables without `school_id` are reached only through their parent aggregate.
- Scheduled jobs iterate schools and run each school's work inside `TenantContext.runAsSchool(...)`.
- Native SQL / JdbcTemplate is not filtered by Hibernate: such queries must include `school_id` explicitly.

`TenantIsolationIntegrationTest` proves one school cannot read another's rows.
