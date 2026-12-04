package com.flagkit.persistence;

import com.flagkit.domain.Domain;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional
public class JpaStore implements Domain.Users, Domain.Tenancy, Domain.Catalog, Domain.Delivery {
    @PersistenceContext
    private EntityManager em;

    @Override
    public boolean emailExists(String email) {
        return findUserByEmail(email).isPresent();
    }

    @Override
    public Domain.UserAccount saveUser(Domain.UserAccount user) {
        Tables.UserRow row = new Tables.UserRow();
        row.id = user.id();
        row.email = user.email();
        row.passwordHash = user.passwordHash();
        em.persist(row);
        return user;
    }

    @Override
    public Optional<Domain.UserAccount> findUserByEmail(String email) {
        return em.createQuery("select u from UserRow u where u.email = :email", Tables.UserRow.class)
                .setParameter("email", email)
                .getResultStream()
                .findFirst()
                .map(row -> new Domain.UserAccount(row.id, row.email, row.passwordHash));
    }

    @Override
    public Optional<Domain.UserAccount> findUserById(String id) {
        Tables.UserRow row = em.find(Tables.UserRow.class, id);
        if (row == null) {
            return Optional.empty();
        }
        return Optional.of(new Domain.UserAccount(row.id, row.email, row.passwordHash));
    }

    @Override
    public Domain.Organisation saveOrg(Domain.Organisation org) {
        Tables.OrganisationRow row = new Tables.OrganisationRow();
        row.id = org.id();
        row.name = org.name();
        em.persist(row);
        return org;
    }

    @Override
    public void addMembership(String userId, String orgId, String role) {
        Tables.MembershipRow row = new Tables.MembershipRow();
        row.id = userId + ":" + orgId;
        row.userId = userId;
        row.organisationId = orgId;
        row.role = role;
        em.persist(row);
    }

    @Override
    public boolean isMember(String userId, String orgId) {
        return membershipRole(userId, orgId).isPresent();
    }

    @Override
    public Optional<String> membershipRole(String userId, String orgId) {
        return em.createQuery(
                        "select m from MembershipRow m where m.userId = :userId and m.organisationId = :orgId",
                        Tables.MembershipRow.class)
                .setParameter("userId", userId)
                .setParameter("orgId", orgId)
                .getResultStream()
                .findFirst()
                .map(row -> row.role);
    }

    @Override
    public List<Domain.Organisation> listOrgs(String userId) {
        return em.createQuery(
                        "select o from OrganisationRow o, MembershipRow m where m.organisationId = o.id and m.userId = :userId",
                        Tables.OrganisationRow.class)
                .setParameter("userId", userId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Organisation(row.id, row.name))
                .toList();
    }

    @Override
    public Domain.Project saveProject(Domain.Project project) {
        Tables.ProjectRow row = new Tables.ProjectRow();
        row.id = project.id();
        row.organisationId = project.organisationId();
        row.name = project.name();
        em.persist(row);
        return project;
    }

    @Override
    public Optional<Domain.Project> findProject(String id) {
        Tables.ProjectRow row = em.find(Tables.ProjectRow.class, id);
        if (row == null) {
            return Optional.empty();
        }
        return Optional.of(new Domain.Project(row.id, row.organisationId, row.name));
    }

    @Override
    public List<Domain.Project> listProjects(String orgId) {
        return em.createQuery("select p from ProjectRow p where p.organisationId = :orgId order by p.name", Tables.ProjectRow.class)
                .setParameter("orgId", orgId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Project(row.id, row.organisationId, row.name))
                .toList();
    }

    @Override
    public void grant(String userId, String projectId) {
        if (hasGrant(userId, projectId)) {
            return;
        }
        Tables.GrantRow row = new Tables.GrantRow();
        row.id = userId + ":" + projectId;
        row.userId = userId;
        row.projectId = projectId;
        em.persist(row);
    }

    @Override
    public boolean hasGrant(String userId, String projectId) {
        Long count = em.createQuery(
                        "select count(g) from GrantRow g where g.userId = :userId and g.projectId = :projectId", Long.class)
                .setParameter("userId", userId)
                .setParameter("projectId", projectId)
                .getSingleResult();
        return count > 0;
    }

    @Override
    public Domain.Environment saveEnvironment(Domain.Environment env) {
        Tables.EnvironmentRow row = new Tables.EnvironmentRow();
        row.id = env.id();
        row.projectId = env.projectId();
        row.name = env.name();
        row.apiKey = env.apiKey();
        em.persist(row);
        return env;
    }

    @Override
    public Optional<Domain.Environment> findEnvironment(String id) {
        Tables.EnvironmentRow row = em.find(Tables.EnvironmentRow.class, id);
        return row == null ? Optional.empty() : Optional.of(toEnv(row));
    }

    @Override
    public Optional<Domain.Environment> findByApiKey(String apiKey) {
        return em.createQuery("select e from EnvironmentRow e where e.apiKey = :apiKey", Tables.EnvironmentRow.class)
                .setParameter("apiKey", apiKey)
                .getResultStream()
                .findFirst()
                .map(this::toEnv);
    }

    @Override
    public List<Domain.Environment> listEnvironments(String projectId) {
        return em.createQuery("select e from EnvironmentRow e where e.projectId = :projectId order by e.name", Tables.EnvironmentRow.class)
                .setParameter("projectId", projectId)
                .getResultList()
                .stream()
                .map(this::toEnv)
                .toList();
    }

    @Override
    public Domain.Environment rotateKey(String environmentId, String newKey) {
        Tables.EnvironmentRow row = em.find(Tables.EnvironmentRow.class, environmentId);
        row.apiKey = newKey;
        return toEnv(row);
    }

    @Override
    public Domain.Feature saveFeature(Domain.Feature feature) {
        Tables.FeatureRow row = new Tables.FeatureRow();
        row.id = feature.id();
        row.projectId = feature.projectId();
        row.name = feature.name();
        row.valueType = feature.valueType();
        em.persist(row);
        return feature;
    }

    @Override
    public Optional<Domain.Feature> findFeature(String id) {
        Tables.FeatureRow row = em.find(Tables.FeatureRow.class, id);
        return row == null ? Optional.empty() : Optional.of(toFeature(row));
    }

    @Override
    public Optional<Domain.Feature> findFeatureByName(String projectId, String name) {
        return em.createQuery(
                        "select f from FeatureRow f where f.projectId = :projectId and f.name = :name",
                        Tables.FeatureRow.class)
                .setParameter("projectId", projectId)
                .setParameter("name", name)
                .getResultStream()
                .findFirst()
                .map(this::toFeature);
    }

    @Override
    public List<Domain.Feature> listFeatures(String projectId, int page, int size) {
        return em.createQuery("select f from FeatureRow f where f.projectId = :projectId order by f.name", Tables.FeatureRow.class)
                .setParameter("projectId", projectId)
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList()
                .stream()
                .map(this::toFeature)
                .toList();
    }

    @Override
    public List<Domain.Feature> allFeatures(String projectId) {
        return em.createQuery("select f from FeatureRow f where f.projectId = :projectId order by f.name", Tables.FeatureRow.class)
                .setParameter("projectId", projectId)
                .getResultList()
                .stream()
                .map(this::toFeature)
                .toList();
    }

    @Override
    public long countFeatures(String projectId) {
        return em.createQuery("select count(f) from FeatureRow f where f.projectId = :projectId", Long.class)
                .setParameter("projectId", projectId)
                .getSingleResult();
    }

    @Override
    public void saveState(Domain.FeatureState state) {
        Tables.StateRow row = em.find(Tables.StateRow.class, state.id());
        boolean isNew = row == null;
        if (isNew) {
            row = new Tables.StateRow();
            row.id = state.id();
        }
        row.featureId = state.featureId();
        row.environmentId = state.environmentId();
        row.scope = state.scope();
        row.segmentId = state.segmentId();
        row.identityId = state.identityId();
        row.enabled = state.enabled();
        row.stateValue = state.value();
        row.priority = state.priority();
        if (isNew) {
            em.persist(row);
        }
    }

    @Override
    public List<Domain.FeatureState> listStates(String environmentId) {
        return em.createQuery("select s from StateRow s where s.environmentId = :environmentId", Tables.StateRow.class)
                .setParameter("environmentId", environmentId)
                .getResultList()
                .stream()
                .map(row -> new Domain.FeatureState(
                        row.id, row.featureId, row.environmentId, row.scope, row.segmentId, row.identityId,
                        row.enabled, row.stateValue, row.priority))
                .toList();
    }

    @Override
    public void replaceOptions(String featureId, List<Domain.Option> options) {
        em.createQuery("delete from OptionRow o where o.featureId = :featureId")
                .setParameter("featureId", featureId)
                .executeUpdate();
        for (Domain.Option option : options) {
            Tables.OptionRow row = new Tables.OptionRow();
            row.id = option.id();
            row.featureId = option.featureId();
            row.optionValue = option.value();
            row.percentage = option.percentage();
            em.persist(row);
        }
    }

    @Override
    public List<Domain.Option> listOptions(String featureId) {
        return em.createQuery("select o from OptionRow o where o.featureId = :featureId", Tables.OptionRow.class)
                .setParameter("featureId", featureId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Option(row.id, row.featureId, row.optionValue, row.percentage))
                .toList();
    }

    @Override
    public Domain.Segment saveSegment(Domain.Segment segment) {
        Tables.SegmentRow row = new Tables.SegmentRow();
        row.id = segment.id();
        row.projectId = segment.projectId();
        row.name = segment.name();
        em.persist(row);
        return segment;
    }

    @Override
    public void replaceConditions(String segmentId, List<Domain.Condition> conditions) {
        em.createQuery("delete from ConditionRow c where c.segmentId = :segmentId")
                .setParameter("segmentId", segmentId)
                .executeUpdate();
        for (Domain.Condition condition : conditions) {
            Tables.ConditionRow row = new Tables.ConditionRow();
            row.id = condition.id();
            row.segmentId = condition.segmentId();
            row.traitKey = condition.traitKey();
            row.operator = condition.operator();
            row.traitValue = condition.traitValue();
            em.persist(row);
        }
    }

    @Override
    public List<Domain.Segment> listSegments(String projectId) {
        return em.createQuery("select s from SegmentRow s where s.projectId = :projectId order by s.name", Tables.SegmentRow.class)
                .setParameter("projectId", projectId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Segment(row.id, row.projectId, row.name))
                .toList();
    }

    @Override
    public List<Domain.Condition> listConditions(String segmentId) {
        return em.createQuery("select c from ConditionRow c where c.segmentId = :segmentId", Tables.ConditionRow.class)
                .setParameter("segmentId", segmentId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Condition(row.id, row.segmentId, row.traitKey, row.operator, row.traitValue))
                .toList();
    }

    @Override
    public Optional<Domain.Segment> findSegment(String id) {
        Tables.SegmentRow row = em.find(Tables.SegmentRow.class, id);
        return row == null ? Optional.empty() : Optional.of(new Domain.Segment(row.id, row.projectId, row.name));
    }

    @Override
    public Domain.Identity saveIdentity(Domain.Identity identity) {
        Tables.IdentityRow row = new Tables.IdentityRow();
        row.id = identity.id();
        row.environmentId = identity.environmentId();
        row.identifier = identity.identifier();
        em.persist(row);
        return identity;
    }

    @Override
    public Optional<Domain.Identity> findIdentity(String environmentId, String identifier) {
        return em.createQuery(
                        "select i from IdentityRow i where i.environmentId = :environmentId and i.identifier = :identifier",
                        Tables.IdentityRow.class)
                .setParameter("environmentId", environmentId)
                .setParameter("identifier", identifier)
                .getResultStream()
                .findFirst()
                .map(row -> new Domain.Identity(row.id, row.environmentId, row.identifier));
    }

    @Override
    public Optional<Domain.Identity> findIdentityById(String id) {
        Tables.IdentityRow row = em.find(Tables.IdentityRow.class, id);
        return row == null ? Optional.empty() : Optional.of(new Domain.Identity(row.id, row.environmentId, row.identifier));
    }

    @Override
    public void upsertTrait(String identityId, String key, String value) {
        Optional<Tables.TraitRow> existing = em.createQuery(
                        "select t from TraitRow t where t.identityId = :identityId and t.traitKey = :traitKey",
                        Tables.TraitRow.class)
                .setParameter("identityId", identityId)
                .setParameter("traitKey", key)
                .getResultStream()
                .findFirst();
        Tables.TraitRow row = existing.orElseGet(Tables.TraitRow::new);
        boolean isNew = row.id == null;
        if (isNew) {
            row.id = identityId + ":" + key;
            row.identityId = identityId;
            row.traitKey = key;
        }
        row.traitValue = value;
        if (isNew) {
            em.persist(row);
        }
    }

    @Override
    public Map<String, String> traits(String identityId) {
        Map<String, String> traits = new LinkedHashMap<>();
        for (Tables.TraitRow row : em.createQuery("select t from TraitRow t where t.identityId = :identityId", Tables.TraitRow.class)
                .setParameter("identityId", identityId)
                .getResultList()) {
            traits.put(row.traitKey, row.traitValue);
        }
        return traits;
    }

    @Override
    public Domain.Webhook saveWebhook(Domain.Webhook webhook) {
        Tables.WebhookRow row = new Tables.WebhookRow();
        row.id = webhook.id();
        row.environmentId = webhook.environmentId();
        row.url = webhook.url();
        em.persist(row);
        return webhook;
    }

    @Override
    public List<Domain.Webhook> listWebhooks(String environmentId) {
        return em.createQuery("select w from WebhookRow w where w.environmentId = :environmentId", Tables.WebhookRow.class)
                .setParameter("environmentId", environmentId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Webhook(row.id, row.environmentId, row.url))
                .toList();
    }

    @Override
    public Domain.OutboxJob saveOutbox(Domain.OutboxJob job) {
        Tables.OutboxRow row = new Tables.OutboxRow();
        row.id = job.id();
        row.environmentId = job.environmentId();
        row.payload = job.payload();
        row.status = job.status();
        row.attempts = job.attempts();
        em.persist(row);
        return job;
    }

    @Override
    public List<Domain.OutboxJob> pendingOutbox() {
        return em.createQuery("select o from OutboxRow o where o.status = 'PENDING'", Tables.OutboxRow.class)
                .getResultList()
                .stream()
                .map(row -> new Domain.OutboxJob(row.id, row.environmentId, row.payload, row.status, row.attempts))
                .toList();
    }

    @Override
    public void markOutbox(String id, String status, int attempts) {
        Tables.OutboxRow row = em.find(Tables.OutboxRow.class, id);
        row.status = status;
        row.attempts = attempts;
    }

    @Override
    public void saveAttempt(Domain.Attempt attempt) {
        Tables.AttemptRow row = new Tables.AttemptRow();
        row.id = attempt.id();
        row.webhookId = attempt.webhookId();
        row.outboxId = attempt.outboxId();
        row.status = attempt.status();
        row.httpStatus = attempt.httpStatus();
        em.persist(row);
    }

    @Override
    public List<Domain.Attempt> listAttempts(String webhookId) {
        return em.createQuery("select a from AttemptRow a where a.webhookId = :webhookId", Tables.AttemptRow.class)
                .setParameter("webhookId", webhookId)
                .getResultList()
                .stream()
                .map(row -> new Domain.Attempt(row.id, row.webhookId, row.outboxId, row.status, row.httpStatus))
                .toList();
    }

    @Override
    public void saveAnalytics(String environmentId, String payload) {
        Tables.AnalyticsRow row = new Tables.AnalyticsRow();
        row.id = java.util.UUID.randomUUID().toString();
        row.environmentId = environmentId;
        row.payload = payload;
        em.persist(row);
    }

    private Domain.Environment toEnv(Tables.EnvironmentRow row) {
        return new Domain.Environment(row.id, row.projectId, row.name, row.apiKey);
    }

    private Domain.Feature toFeature(Tables.FeatureRow row) {
        return new Domain.Feature(row.id, row.projectId, row.name, row.valueType);
    }
}
