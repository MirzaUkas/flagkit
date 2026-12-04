# Segment targeting

## Purpose

Target feature values to identities whose traits match a segment's conditions.

## User scenarios and testing

### User story 1 - Create a segment (Priority: P1)

An authorised user stores a named segment with at least one condition.

**Acceptance scenarios**:

1. **Given** project permission and one valid condition, **When** the user creates a segment, **Then** the segment is stored on the project.

### User story 2 - Attach an ordered override (Priority: P1)

A segment override sets enabled and value for a feature in an environment.

**Acceptance scenarios**:

1. **Given** a segment and a feature, **When** the user adds an override with a priority, **Then** the override is stored in that order relative to other overrides.

### User story 3 - Match during evaluation (Priority: P1)

Evaluation treats an identity as a segment member when every condition matches.

**Acceptance scenarios**:

1. **Given** traits that satisfy the segment, **When** flags are evaluated for that identity, **Then** the segment override is eligible.
2. **Given** a trait that fails a condition, **When** flags are evaluated, **Then** that segment override is not applied.

## Requirements

### Functional requirements

- **FR-040**: The system MUST create a project segment with a name and at least one condition on a trait.
- **FR-041**: A condition MUST support equality and inequality comparison against a trait value.
- **FR-042**: The system MUST store a segment override with enabled, value, and priority for a feature in an environment.
- **FR-043**: The system MUST treat an identity as a member only when all conditions match, and MUST apply the lowest priority number among matches before the environment default.

## Key entities

- **Segment**: named rule set on a project.
- **Condition**: trait key, operator (`EQUAL` or `NOT_EQUAL`), and expected value.
- **Segment override**: feature state scoped to a segment, with priority.

## Success criteria

- **SC-040**: A segment without conditions is rejected.
- **SC-041**: An identity whose trait equals the condition receives the segment override when no identity override exists.
- **SC-042**: When two segments match, the override with the lower priority number wins.
