# Organisation tenancy

## Purpose

Isolate Flagkit configuration by organisation, project, and environment so each deployment stage has its own flags and API key.

## User scenarios and testing

### User story 1 - Create an organisation (Priority: P1)

An authenticated operator creates an organisation and becomes its first member.

**Acceptance scenarios**:

1. **Given** an authenticated user, **When** they submit a valid organisation name, **Then** the organisation is stored and the user is a member.

### User story 2 - Add a project (Priority: P1)

A member adds a project under an organisation they belong to.

**Acceptance scenarios**:

1. **Given** an organisation member, **When** they create a project with a valid name, **Then** the project is stored under that organisation.
2. **Given** a request with no organisation, **When** a project is submitted, **Then** the system rejects it.

### User story 3 - Add an environment (Priority: P1)

A project member creates an environment and receives a client API key.

**Acceptance scenarios**:

1. **Given** a project member, **When** they create an environment, **Then** it is stored under that project and a client API key is returned.

### User story 4 - List the hierarchy (Priority: P2)

Members can list only the projects and environments they are allowed to see.

**Acceptance scenarios**:

1. **Given** a project with two environments, **When** an authorised member lists environments, **Then** only environments of that project are returned.

## Requirements

### Functional requirements

- **FR-001**: The system MUST let an authenticated user create an organisation and become its initial member.
- **FR-002**: The system MUST require every project to belong to exactly one organisation and MUST reject a project that has no organisation.
- **FR-003**: The system MUST require every environment to belong to exactly one project and MUST issue a client environment API key.
- **FR-004**: The system MUST list projects for an organisation and environments for a project only to authorised members, and only within that parent.

## Key entities

- **Organisation**: named tenant.
- **Membership**: user linked to an organisation.
- **Project**: configuration container inside one organisation.
- **Environment**: deployment stage inside one project, with a client API key.

## Success criteria

- **SC-001**: Creating an organisation returns the new organisation and a membership for the caller.
- **SC-002**: A project cannot be stored without an organisation id that exists.
- **SC-003**: Creating an environment returns a non-empty client API key.
- **SC-004**: An environment list for a project contains no environments from another project.
