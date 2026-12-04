package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import org.springframework.stereotype.Component;

@Component
public class Access {
    private final Domain.Tenancy tenancy;

    public Access(Domain.Tenancy tenancy) {
        this.tenancy = tenancy;
    }

    public void member(String userId, String orgId) {
        if (!tenancy.isMember(userId, orgId)) {
            throw ApiException.denied("not a member");
        }
    }

    public Domain.Project project(String userId, String projectId) {
        Domain.Project project = tenancy.findProject(projectId).orElseThrow(() -> ApiException.missing("project"));
        if (!canProject(userId, project)) {
            throw ApiException.denied("no project permission");
        }
        return project;
    }

    public Domain.Environment environment(String userId, String environmentId) {
        Domain.Environment environment = tenancy.findEnvironment(environmentId).orElseThrow(() -> ApiException.missing("environment"));
        project(userId, environment.projectId());
        return environment;
    }

    public boolean canProject(String userId, Domain.Project project) {
        if (tenancy.hasGrant(userId, project.id())) {
            return true;
        }
        return "ADMIN".equals(tenancy.membershipRole(userId, project.organisationId()).orElse(""));
    }
}
