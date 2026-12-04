package com.flagkit.worker;

import com.flagkit.domain.Domain;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

@Component
public class OutboxProcessor {
    private final Domain.Delivery delivery;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    public OutboxProcessor(Domain.Delivery delivery) {
        this.delivery = delivery;
    }

    @Transactional
    public int processOnce() {
        int processed = 0;
        for (Domain.OutboxJob job : delivery.pendingOutbox()) {
            boolean ok = true;
            for (Domain.Webhook webhook : delivery.listWebhooks(job.environmentId())) {
                int first = post(webhook.url(), job.payload());
                record(webhook.id(), job.id(), first);
                if (!success(first)) {
                    int second = post(webhook.url(), job.payload());
                    record(webhook.id(), job.id(), second);
                    if (!success(second)) {
                        ok = false;
                    }
                }
            }
            delivery.markOutbox(job.id(), ok ? "DONE" : "FAILED", job.attempts() + 1);
            processed++;
        }
        return processed;
    }

    private void record(String webhookId, String outboxId, int code) {
        delivery.saveAttempt(new Domain.Attempt(
                UUID.randomUUID().toString(),
                webhookId,
                outboxId,
                success(code) ? "SUCCEEDED" : "FAILED",
                code
        ));
    }

    private static boolean success(int code) {
        return code >= 200 && code < 300;
    }

    int post(String url, String body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(2))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (Exception exception) {
            return 0;
        }
    }
}
