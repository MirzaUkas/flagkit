package com.flagkit.admin;

import com.flagkit.application.AuthService;
import com.flagkit.application.CatalogService;
import com.flagkit.application.TenancyService;
import com.flagkit.application.WebhookService;
import com.flagkit.domain.Domain;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class AdminController {
    private final AuthService auth;
    private final TenancyService tenancy;
    private final CatalogService catalog;
    private final WebhookService webhooks;

    public AdminController(AuthService auth, TenancyService tenancy, CatalogService catalog, WebhookService webhooks) {
        this.auth = auth;
        this.tenancy = tenancy;
        this.catalog = catalog;
        this.webhooks = webhooks;
    }

    @PostMapping("/api/v1/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthService.Session register(@RequestBody Credentials body) {
        return auth.register(body.email(), body.password());
    }

    @PostMapping("/api/v1/auth/login")
    public AuthService.Session login(@RequestBody Credentials body) {
        return auth.login(body.email(), body.password());
    }

    @GetMapping("/api/v1/organisations")
    public List<Domain.Organisation> organisations(Authentication authentication) {
        return tenancy.listOrgs(user(authentication));
    }

    @PostMapping("/api/v1/organisations")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Organisation createOrganisation(Authentication authentication, @RequestBody NameBody body) {
        return tenancy.createOrg(user(authentication), body.name());
    }

    @PostMapping("/api/v1/organisations/{organisationId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> addMember(Authentication authentication, @PathVariable String organisationId, @RequestBody EmailBody body) {
        tenancy.addMember(user(authentication), organisationId, body.email());
        return Map.of("status", "added");
    }

    @GetMapping("/api/v1/organisations/{organisationId}/projects")
    public List<Domain.Project> projects(Authentication authentication, @PathVariable String organisationId) {
        return tenancy.listProjects(user(authentication), organisationId);
    }

    @PostMapping("/api/v1/organisations/{organisationId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Project createProject(Authentication authentication, @PathVariable String organisationId, @RequestBody NameBody body) {
        return tenancy.createProject(user(authentication), organisationId, body.name());
    }

    @GetMapping("/api/v1/projects/{projectId}/environments")
    public List<Domain.Environment> environments(Authentication authentication, @PathVariable String projectId) {
        return tenancy.listEnvironments(user(authentication), projectId);
    }

    @PostMapping("/api/v1/projects/{projectId}/environments")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Environment createEnvironment(Authentication authentication, @PathVariable String projectId, @RequestBody NameBody body) {
        return tenancy.createEnvironment(user(authentication), projectId, body.name());
    }

    @PostMapping("/api/v1/environments/{environmentId}/rotate-key")
    public Domain.Environment rotate(Authentication authentication, @PathVariable String environmentId) {
        return tenancy.rotateKey(user(authentication), environmentId);
    }

    @GetMapping("/api/v1/projects/{projectId}/features")
    public CatalogService.Page features(
            Authentication authentication,
            @PathVariable String projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return catalog.listFeatures(user(authentication), projectId, page, size);
    }

    @PostMapping("/api/v1/projects/{projectId}/features")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Feature createFeature(Authentication authentication, @PathVariable String projectId, @RequestBody FeatureBody body) {
        return catalog.createFeature(user(authentication), projectId, body.name(), body.valueType());
    }

    @PutMapping("/api/v1/environments/{environmentId}/features/{featureId}/state")
    public Domain.FeatureState updateState(
            Authentication authentication,
            @PathVariable String environmentId,
            @PathVariable String featureId,
            @RequestBody EnabledValue body
    ) {
        return catalog.updateEnvironmentState(user(authentication), environmentId, featureId, body.enabled(), body.value());
    }

    @PutMapping("/api/v1/projects/{projectId}/features/{featureId}/multivariate")
    public List<Domain.Option> multivariate(
            Authentication authentication,
            @PathVariable String projectId,
            @PathVariable String featureId,
            @RequestBody OptionsBody body
    ) {
        return catalog.setMultivariate(user(authentication), projectId, featureId, body.options().stream()
                .map(option -> new Domain.Option(null, featureId, option.value(), option.percentage()))
                .toList());
    }

    @GetMapping("/api/v1/projects/{projectId}/segments")
    public List<CatalogService.SegmentView> segments(Authentication authentication, @PathVariable String projectId) {
        return catalog.listSegments(user(authentication), projectId);
    }

    @PostMapping("/api/v1/projects/{projectId}/segments")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Segment createSegment(Authentication authentication, @PathVariable String projectId, @RequestBody SegmentBody body) {
        List<Domain.Condition> conditions = body.conditions().stream()
                .map(condition -> new Domain.Condition(null, null, condition.traitKey(), condition.operator(), condition.traitValue()))
                .toList();
        return catalog.createSegment(user(authentication), projectId, body.name(), conditions);
    }

    @PostMapping("/api/v1/environments/{environmentId}/features/{featureId}/segment-overrides")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.FeatureState segmentOverride(
            Authentication authentication,
            @PathVariable String environmentId,
            @PathVariable String featureId,
            @RequestBody SegmentOverride body
    ) {
        return catalog.addSegmentOverride(
                user(authentication), environmentId, featureId, body.segmentId(), body.enabled(), body.value(), body.priority());
    }

    @PostMapping("/api/v1/environments/{environmentId}/identities")
    public Domain.Identity identity(Authentication authentication, @PathVariable String environmentId, @RequestBody IdentifierBody body) {
        return catalog.adminUpsertIdentity(user(authentication), environmentId, body.identifier());
    }

    @PutMapping("/api/v1/environments/{environmentId}/identities/{identityId}/traits")
    public Map<String, String> trait(
            Authentication authentication,
            @PathVariable String environmentId,
            @PathVariable String identityId,
            @RequestBody TraitBody body
    ) {
        return catalog.setTrait(user(authentication), environmentId, identityId, body.key(), body.value());
    }

    @PutMapping("/api/v1/environments/{environmentId}/features/{featureId}/identity-overrides")
    public Domain.FeatureState identityOverride(
            Authentication authentication,
            @PathVariable String environmentId,
            @PathVariable String featureId,
            @RequestBody IdentityOverride body
    ) {
        return catalog.setIdentityOverride(
                user(authentication), environmentId, featureId, body.identityId(), body.enabled(), body.value());
    }

    @GetMapping("/api/v1/environments/{environmentId}/webhooks")
    public List<Domain.Webhook> listWebhooks(Authentication authentication, @PathVariable String environmentId) {
        return webhooks.list(user(authentication), environmentId);
    }

    @PostMapping("/api/v1/environments/{environmentId}/webhooks")
    @ResponseStatus(HttpStatus.CREATED)
    public Domain.Webhook createWebhook(Authentication authentication, @PathVariable String environmentId, @RequestBody UrlBody body) {
        return webhooks.register(user(authentication), environmentId, body.url());
    }

    private static String user(Authentication authentication) {
        return (String) authentication.getPrincipal();
    }

    public record Credentials(String email, String password) {
    }

    public record NameBody(String name) {
    }

    public record EmailBody(String email) {
    }

    public record FeatureBody(String name, String valueType) {
    }

    public record EnabledValue(boolean enabled, String value) {
    }

    public record OptionBody(String value, int percentage) {
    }

    public record OptionsBody(List<OptionBody> options) {
    }

    public record ConditionBody(String traitKey, String operator, String traitValue) {
    }

    public record SegmentBody(String name, List<ConditionBody> conditions) {
    }

    public record SegmentOverride(String segmentId, boolean enabled, String value, int priority) {
    }

    public record IdentifierBody(String identifier) {
    }

    public record TraitBody(String key, String value) {
    }

    public record IdentityOverride(String identityId, boolean enabled, String value) {
    }

    public record UrlBody(String url) {
    }
}
