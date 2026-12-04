# Flag evaluation

## Purpose

Serve evaluated flags, identity flags, an environment document, and analytics intake to SDKs that present an environment API key.

## User scenarios and testing

### User story 1 - Authenticate with an environment key (Priority: P1)

Flags routes accept only a valid environment API key.

**Acceptance scenarios**:

1. **Given** a valid environment API key, **When** a client calls a Flags route, **Then** the call is limited to that environment.
2. **Given** a missing or unknown key, **When** a client calls a Flags route, **Then** the call is rejected.

### User story 2 - Environment flags (Priority: P1)

Clients fetch defaults with no identity.

**Acceptance scenarios**:

1. **Given** a valid key, **When** the client requests environment flags, **Then** each feature includes enabled and value.

### User story 3 - Identity evaluation order (Priority: P1)

Resolution follows the constitution order.

**Acceptance scenarios**:

1. **Given** identity, segment, and environment states, **When** identity flags are requested, **Then** the identity state is returned.
2. **Given** no identity state and a matching segment, **When** identity flags are requested, **Then** the segment state is returned.

### User story 4 - Environment document (Priority: P2)

Clients download a snapshot that can be evaluated offline.

**Acceptance scenarios**:

1. **Given** a valid key, **When** the client requests the environment document, **Then** the body includes features, segments, and states for that environment.

### User story 5 - Analytics (Priority: P2)

SDKs post batched evaluation counts.

**Acceptance scenarios**:

1. **Given** a valid key and a count map, **When** the client posts analytics, **Then** the system accepts the payload.
2. **Given** an invalid key, **When** the client posts analytics, **Then** the system rejects it.

### User story 6 - Realtime hint (Priority: P2)

A stream tells clients to refetch. It does not carry flag payloads.

**Acceptance scenarios**:

1. **Given** a valid key, **When** the client opens the event stream, **Then** an `environment_updated` event includes an `updated_at` timestamp and no flag values.

## Requirements

### Functional requirements

- **FR-060**: Flags routes MUST authenticate with the environment API key header `X-Environment-Key` and MUST reject missing or unknown keys.
- **FR-061**: The system MUST expose environment flags for the authenticated environment without identity context.
- **FR-062**: Identity evaluation MUST apply identity override, then the best matching segment override, then the environment default.
- **FR-063**: The system MUST expose an environment document containing features, segment definitions, and feature states.
- **FR-064**: The system MUST accept a batched analytics payload for a valid environment key.
- **FR-065**: The system MUST expose a server-sent event named `environment_updated` whose data is an `updated_at` timestamp and MUST NOT include flag values in that event.

## Key entities

- **Flag result**: feature key, enabled, value, reason, and optional variation.
- **Environment document**: snapshot of features, segments, and states.
- **Analytics batch**: map of feature key to evaluation count.

## Success criteria

- **SC-060**: Requests without `X-Environment-Key` or with an unknown key receive an authentication error.
- **SC-061**: `GET` environment flags returns enabled and value for each feature in that environment.
- **SC-062**: Identity-over-segment and segment-over-environment cases match the constitution order.
- **SC-063**: The environment document contains the feature, segment, and state collections.
- **SC-064**: A valid analytics post is accepted; an invalid key is rejected.
- **SC-065**: The first SSE event is `environment_updated` and its payload has `updated_at` only.
