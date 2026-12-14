package am.demo.library.borrows;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {
    public static final String TOPIC = "library.book-borrowed";

    @Bean
    NewTopic bookBorrowedTopic() {
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }
}
