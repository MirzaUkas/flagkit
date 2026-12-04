# Webhook delivery

## Purpose

Notify external HTTPS endpoints after configuration changes without making the Admin request wait on the remote call.

## User scenarios and testing

### User story 1 - Register a webhook (Priority: P1)

An authorised user stores an HTTPS URL on an environment.

**Acceptance scenarios**:

1. **Given** environment permission and an HTTPS URL, **When** the user registers it, **Then** the endpoint is stored.
2. **Given** a non-HTTPS URL, **When** the user registers it, **Then** the system rejects it.

### User story 2 - Enqueue on change (Priority: P1)

A feature state change queues delivery and returns before the remote call finishes.

**Acceptance scenarios**:

1. **Given** a registered webhook, **When** an authorised user updates a feature state, **Then** the Admin response completes without the remote HTTP result and a delivery job exists.

### User story 3 - Record attempts (Priority: P1)

Each delivery attempt stores success or failure.

**Acceptance scenarios**:

1. **Given** a remote non-success status, **When** delivery runs, **Then** the attempt is stored as failed.
2. **Given** a remote success status, **When** delivery runs, **Then** the attempt is stored as succeeded.

## Requirements

### Functional requirements

- **FR-070**: The system MUST let an authorised user register an HTTPS webhook URL on an environment.
- **FR-071**: The system MUST reject webhook URLs that are not HTTPS.
- **FR-072**: A feature-state change MUST write an outbox job in the same transaction and MUST NOT wait for the remote webhook HTTP call before responding.
- **FR-073**: The worker MUST record each delivery attempt as succeeded or failed, including the remote status when one exists.
- **FR-074**: A failed attempt MUST be retried once.

## Key entities

- **Webhook endpoint**: HTTPS URL on an environment.
- **Outbox job**: pending notification of a configuration change.
- **Delivery attempt**: status, HTTP code, and time.

## Success criteria

- **SC-070**: An HTTPS URL is stored; an HTTP URL is rejected.
- **SC-071**: After a feature-state update, an outbox row exists before any remote call, and the Admin HTTP response has already completed.
- **SC-072**: A failed remote call is stored as failed and retried once; a success is stored as succeeded.
