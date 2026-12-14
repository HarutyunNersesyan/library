package am.demo.library.books;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {
    public static final String TOPIC = "library.book-borrowed";

    @Bean
    org.springframework.kafka.listener.DefaultErrorHandler kafkaErrorHandler() {
        return new org.springframework.kafka.listener.DefaultErrorHandler(
                new org.springframework.util.backoff.FixedBackOff(2000L, org.springframework.util.backoff.FixedBackOff.UNLIMITED_ATTEMPTS));
    }

    @Bean
    NewTopic bookBorrowedTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }
}
