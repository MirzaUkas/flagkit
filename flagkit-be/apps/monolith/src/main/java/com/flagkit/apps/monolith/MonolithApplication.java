package com.flagkit.apps.monolith;

import com.flagkit.worker.OutboxProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@SpringBootApplication(scanBasePackages = "com.flagkit")
@EntityScan(basePackageClasses = com.flagkit.persistence.Tables.class)
@EnableScheduling
public class MonolithApplication {
    public static void main(String[] args) {
        SpringApplication.run(MonolithApplication.class, args);
    }

    @Bean
    @ConditionalOnProperty(name = "flagkit.webhooks.pump", havingValue = "true")
    OutboxPump outboxPump(OutboxProcessor processor) {
        return new OutboxPump(processor);
    }

    static class OutboxPump {
        private final OutboxProcessor processor;

        OutboxPump(OutboxProcessor processor) {
            this.processor = processor;
        }

        @Scheduled(fixedDelay = 5000)
        public void tick() {
            processor.processOnce();
        }
    }
}
