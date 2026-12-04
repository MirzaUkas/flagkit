package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TenancyService {
    private final Domain.Tenancy tenancy;
    private final Domain.Users users;
    private final Domain.Catalog catalog;
    private final Access access;

    public TenancyService(Domain.Tenancy tenancy, Domain.Users users, Domain.Catalog catalog, Access access) {
        this.tenancy = tenancy;
        this.users = users;
        this.catalog = catalog;
        this.access = access;
    }

    @Transactional
    public Domain.Organisation createOrg(String userId, String name) {
        requireName(name);
        Domain.Organisation org = tenancy.saveOrg(new Domain.Organisation(UUID.randomUUID().toString(), name));
        tenancy.addMembership(userId, org.id(), "ADMIN");
        return org;
    }

    public List<Domain.Organisation> listOrgs(String userId) {
        return tenancy.listOrgs(userId);
    }

    @Transactional
    public void addMember(String actorId, String orgId, String email) {
        access.member(actorId, orgId);
        if (!"ADMIN".equals(tenancy.membershipRole(actorId, orgId).orElse(""))) {
            throw ApiException.denied("admin required");
        }
        Domain.UserAccount user = users.findUserByEmail(email).orElseThrow(() -> ApiException.missing("user"));
        if (tenancy.isMember(user.id(), orgId)) {
            return;
        }
        tenancy.addMembership(user.id(), orgId, "MEMBER");
    }

    @Transactional
    public Domain.Project createProject(String userId, String orgId, String name) {
        if (orgId == null || orgId.isBlank()) {
            throw ApiException.bad("organisation is required");
        }
        access.member(userId, orgId);
        requireName(name);
        Domain.Project project = tenancy.saveProject(new Domain.Project(UUID.randomUUID().toString(), orgId, name));
        tenancy.grant(userId, project.id());
        return project;
    }

    public List<Domain.Project> listProjects(String userId, String orgId) {
        access.member(userId, orgId);
        return tenancy.listProjects(orgId);
    }

    @Transactional
    public Domain.Environment createEnvironment(String userId, String projectId, String name) {
        access.project(userId, projectId);
        requireName(name);
        Domain.Environment environment = tenancy.saveEnvironment(new Domain.Environment(
                UUID.randomUUID().toString(), projectId, name, UUID.randomUUID().toString().replace("-", "")));
        for (Domain.Feature feature : catalog.allFeatures(projectId)) {
            catalog.saveState(defaultState(feature, environment.id()));
        }
        return environment;
    }

    public List<Domain.Environment> listEnvironments(String userId, String projectId) {
        access.project(userId, projectId);
        return tenancy.listEnvironments(projectId);
    }

    @Transactional
    public Domain.Environment rotateKey(String userId, String environmentId) {
        access.environment(userId, environmentId);
        return tenancy.rotateKey(environmentId, UUID.randomUUID().toString().replace("-", ""));
    }

    static Domain.FeatureState defaultState(Domain.Feature feature, String environmentId) {
        return new Domain.FeatureState(
                UUID.randomUUID().toString(),
                feature.id(),
                environmentId,
                "ENVIRONMENT",
                null,
                null,
                false,
                blank(feature.valueType()),
                0
        );
    }

    public static String blank(String valueType) {
        return switch (valueType) {
            case "BOOLEAN" -> "false";
            case "NUMBER" -> "0";
            case "JSON" -> "{}";
            case "STRING" -> "";
            default -> throw ApiException.bad("value type must be BOOLEAN, STRING, NUMBER, or JSON");
        };
    }

    private static void requireName(String name) {
        if (name == null || name.isBlank()) {
            throw ApiException.bad("name is required");
        }
    }
}
