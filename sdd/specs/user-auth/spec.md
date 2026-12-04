# User auth

## Purpose

Let operators register and sign in with email and password, then call the Admin API with a verifiable credential.

## User scenarios and testing

### User story 1 - Register (Priority: P1)

A new operator creates an account.

**Acceptance scenarios**:

1. **Given** an email that is not registered, **When** the user submits that email and a valid password, **Then** an account is stored and an Admin credential is returned.

### User story 2 - Sign in (Priority: P1)

A registered operator exchanges email and password for a credential.

**Acceptance scenarios**:

1. **Given** a registered user, **When** they submit the correct email and password, **Then** an Admin credential is returned.
2. **Given** a registered user, **When** they submit a wrong password, **Then** no Admin credential is issued.

### User story 3 - Protected Admin routes (Priority: P1)

Admin routes reject callers who do not present a credential.

**Acceptance scenarios**:

1. **Given** no credential, **When** a client calls a protected Admin route, **Then** the response is an authentication error.

## Requirements

### Functional requirements

- **FR-010**: The system MUST register a user with a unique email and a password and MUST store the password in a form that is not reversible.
- **FR-011**: The system MUST return an Admin credential after successful registration and after successful login.
- **FR-012**: The system MUST reject login when the password does not match and MUST NOT issue a credential.
- **FR-013**: The system MUST reject protected Admin routes that lack a valid Admin credential.

## Key entities

- **User**: email and password verifier.
- **Admin credential**: bearer token that identifies the user.

## Success criteria

- **SC-010**: Two registrations with the same email do not both succeed.
- **SC-011**: A token from login is accepted on a protected Admin route.
- **SC-012**: A wrong password yields an authentication error and no token.
- **SC-013**: A protected Admin route without a token yields an authentication error.
