package com.flagkit.application;

import com.flagkit.domain.Domain;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CallbackDelivery {
    private final Domain.Delivery delivery;

    public CallbackDelivery(Domain.Delivery delivery) {
        this.delivery = delivery;
    }

    @Transactional
    public void register(String environmentId, String url) {
        if (environmentId == null || environmentId.isBlank() || url == null || url.isBlank()) {
            return;
        }
        boolean exists = delivery.listWebhooks(environmentId).stream().anyMatch(hook -> url.equals(hook.url()));
        if (exists) {
            return;
        }
        delivery.saveWebhook(new Domain.Webhook(UUID.randomUUID().toString(), environmentId, url));
    }

    @Transactional
    public void notifyChange(String environmentId, String change) {
        if (environmentId == null || environmentId.isBlank() || delivery.listWebhooks(environmentId).isEmpty()) {
            return;
        }
        String safe = change == null ? "change" : change.replace("\"", "");
        delivery.saveOutbox(new Domain.OutboxJob(
                UUID.randomUUID().toString(),
                environmentId,
                "{\"change\":\"" + safe + "\"}",
                "PENDING",
                0));
    }
}
