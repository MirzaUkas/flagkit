package flagkit.workerapp;

import com.flagkit.worker.OutboxProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@SpringBootApplication(scanBasePackages = "com.flagkit")
@EntityScan(basePackageClasses = com.flagkit.persistence.Tables.class)
@EnableScheduling
public class WorkerApplication {
    public static void main(String[] args) {
        SpringApplication.run(WorkerApplication.class, args);
    }

    @Bean
    Pump pump(OutboxProcessor processor) {
        return new Pump(processor);
    }

    static class Pump {
        private final OutboxProcessor processor;

        Pump(OutboxProcessor processor) {
            this.processor = processor;
        }

        @Scheduled(fixedDelay = 5000)
        public void tick() {
            processor.processOnce();
        }
    }
}
