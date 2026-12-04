package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Service
public class WebhookService {
    private final Domain.Delivery delivery;
    private final Access access;
    private final boolean allowHttp;

    public WebhookService(Domain.Delivery delivery, Access access, @Value("${flagkit.webhooks.allow-http:false}") boolean allowHttp) {
        this.delivery = delivery;
        this.access = access;
        this.allowHttp = allowHttp;
    }

    @Transactional
    public Domain.Webhook register(String userId, String environmentId, String url) {
        access.environment(userId, environmentId);
        if (!allowed(url)) {
            throw ApiException.bad("webhook url must be https");
        }
        return delivery.saveWebhook(new Domain.Webhook(UUID.randomUUID().toString(), environmentId, url));
    }

    public List<Domain.Webhook> list(String userId, String environmentId) {
        access.environment(userId, environmentId);
        return delivery.listWebhooks(environmentId);
    }

    public boolean allowed(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException exception) {
            return false;
        }
        if ("https".equalsIgnoreCase(uri.getScheme())) {
            return true;
        }
        if (!allowHttp || !"http".equalsIgnoreCase(uri.getScheme())) {
            return false;
        }
        String host = uri.getHost();
        return "127.0.0.1".equals(host) || "localhost".equals(host);
    }
}
