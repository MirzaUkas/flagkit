package com.flagkit.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

public final class Tables {
    private Tables() {
    }

    @Entity(name = "UserRow")
    @Table(name = "users")
    public static class UserRow {
        @Id
        public String id;
        public String email;
        @Column(name = "password_hash")
        public String passwordHash;

        public UserRow() {
        }
    }

    @Entity(name = "OrganisationRow")
    @Table(name = "organisations")
    public static class OrganisationRow {
        @Id
        public String id;
        public String name;

        public OrganisationRow() {
        }
    }

    @Entity(name = "MembershipRow")
    @Table(name = "memberships")
    public static class MembershipRow {
        @Id
        public String id;
        public String userId;
        public String organisationId;
        public String role;

        public MembershipRow() {
        }
    }

    @Entity(name = "ProjectRow")
    @Table(name = "projects")
    public static class ProjectRow {
        @Id
        public String id;
        public String organisationId;
        public String name;

        public ProjectRow() {
        }
    }

    @Entity(name = "GrantRow")
    @Table(name = "project_permissions")
    public static class GrantRow {
        @Id
        public String id;
        public String userId;
        public String projectId;

        public GrantRow() {
        }
    }

    @Entity(name = "EnvironmentRow")
    @Table(name = "environments")
    public static class EnvironmentRow {
        @Id
        public String id;
        public String projectId;
        public String name;
        public String apiKey;

        public EnvironmentRow() {
        }
    }

    @Entity(name = "FeatureRow")
    @Table(name = "features")
    public static class FeatureRow {
        @Id
        public String id;
        public String projectId;
        public String name;
        public String valueType;

        public FeatureRow() {
        }
    }

    @Entity(name = "OptionRow")
    @Table(name = "feature_options")
    public static class OptionRow {
        @Id
        public String id;
        public String featureId;
        public String optionValue;
        public int percentage;

        public OptionRow() {
        }
    }

    @Entity(name = "StateRow")
    @Table(name = "feature_states")
    public static class StateRow {
        @Id
        public String id;
        public String featureId;
        public String environmentId;
        public String scope;
        public String segmentId;
        public String identityId;
        public boolean enabled;
        public String stateValue;
        public int priority;

        public StateRow() {
        }
    }

    @Entity(name = "SegmentRow")
    @Table(name = "segments")
    public static class SegmentRow {
        @Id
        public String id;
        public String projectId;
        public String name;

        public SegmentRow() {
        }
    }

    @Entity(name = "ConditionRow")
    @Table(name = "segment_conditions")
    public static class ConditionRow {
        @Id
        public String id;
        public String segmentId;
        public String traitKey;
        public String operator;
        public String traitValue;

        public ConditionRow() {
        }
    }

    @Entity(name = "IdentityRow")
    @Table(name = "identities")
    public static class IdentityRow {
        @Id
        public String id;
        public String environmentId;
        public String identifier;

        public IdentityRow() {
        }
    }

    @Entity(name = "TraitRow")
    @Table(name = "traits")
    public static class TraitRow {
        @Id
        public String id;
        public String identityId;
        public String traitKey;
        public String traitValue;

        public TraitRow() {
        }
    }

    @Entity(name = "WebhookRow")
    @Table(name = "webhooks")
    public static class WebhookRow {
        @Id
        public String id;
        public String environmentId;
        public String url;

        public WebhookRow() {
        }
    }

    @Entity(name = "OutboxRow")
    @Table(name = "outbox")
    public static class OutboxRow {
        @Id
        public String id;
        public String environmentId;
        public String payload;
        public String status;
        public int attempts;

        public OutboxRow() {
        }
    }

    @Entity(name = "AttemptRow")
    @Table(name = "webhook_attempts")
    public static class AttemptRow {
        @Id
        public String id;
        public String webhookId;
        public String outboxId;
        public String status;
        public Integer httpStatus;

        public AttemptRow() {
        }
    }

    @Entity(name = "AnalyticsRow")
    @Table(name = "analytics_events")
    public static class AnalyticsRow {
        @Id
        public String id;
        public String environmentId;
        public String payload;

        public AnalyticsRow() {
        }
    }
}
