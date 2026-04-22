package com.example.auction.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean public NewTopic lotPublished() { return TopicBuilder.name("lot.published").partitions(3).replicas(1).build(); }
    @Bean public NewTopic bidPlaced() { return TopicBuilder.name("bid.placed").partitions(3).replicas(1).build(); }
    @Bean public NewTopic auctionEndingSoon() { return TopicBuilder.name("auction.ending.soon").partitions(3).replicas(1).build(); }
    @Bean public NewTopic auctionCompleted() { return TopicBuilder.name("auction.completed").partitions(3).replicas(1).build(); }
    @Bean public NewTopic auctionCancelled() { return TopicBuilder.name("auction.cancelled").partitions(3).replicas(1).build(); }
}
