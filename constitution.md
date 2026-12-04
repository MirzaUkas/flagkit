# Flagkit constitution

Rules every plan and implementation must satisfy. These are product constraints, not a vendor workflow.

1. The product name is Flagkit. New docs, packages, and user-facing strings use Flagkit.
2. Two API planes stay separate. The Admin API serves operators. The Flags API serves SDKs and authenticates with an environment API key.
3. Flag resolution order is identity override, then the first matching segment override by priority, then the environment default.
4. PostgreSQL is the system of record for deployed environments. Cache and queues are optional accelerators.
5. Configuration-change side effects are written to an outbox in the same transaction as the change. A worker delivers them.
6. `contracts/` OpenAPI and JSON Schema files are the client contract. Dashboard and SDKs bind to those files.
7. Specs describe observable behavior. They do not name frameworks. Plans and tasks may name frameworks.
8. A requirement is done when a test covers its success criteria. Updating behavior starts by editing the spec.
9. This repository does not use OpenSpec or any spec CLI as a source of truth. Specs, plans, and tasks are plain Markdown.
10. Deferred until a later spec change: Edge or Dynamo identity storage, SAML, SCIM, billing, release pipelines, experiments, and a full integrations catalog.
