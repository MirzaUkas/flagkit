# Plan: flagkit-web

## Summary

Operator console copied from the Flagsmith frontend and rebranded as Flagkit. It keeps that application's screens and calls a Flagsmith-shaped Admin API on flagkit-be with `Authorization: Token`.

## Technical context

- Rspack, React, React Router 5, Flux stores, and RTK Query, carried over with the console
- Dev server on port 3000. API base `http://localhost:8080/api/v1/`
- Hosted analytics, Chargebee, Sentry, and the hosted Flagsmith client are off
- BSD copyright notice stays in `LICENSE.md`. The product name is Flagkit

## Constitution check

- Calls the Admin API. Mobile clients keep the Flags API and `X-Environment-Key`
- Evaluation stays on the server
- Cross-organisation requests are denied

## Decisions

- The console is the Flagsmith UI, not a reduced rewrite
- Screens that depend on a third-party SaaS product persist local Flagkit records instead
- Organisation plans are enterprise so self-hosted screens stay available

## Project structure

```text
flagkit-web/
  web/                screens
  common/services/    Admin API hooks
  env/project_dev.js  local API and disabled SaaS clients
```

## Phases

1. Boot the rebranded console against the local API.
2. Auth, organisations, projects, environments, and permissions.
3. Features, segments, identities, and webhooks.
4. Change requests, pipelines, audit, experiments, and organisation admin.

## Risks

- The console expects trailing-slash Admin paths and numeric ids, with the environment API key in the URL.
