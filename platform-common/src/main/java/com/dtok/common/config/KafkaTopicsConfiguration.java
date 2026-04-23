package com.dtok.common.config;

import com.dtok.contracts.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicsConfiguration {

    @Bean
    public NewTopic videoUploadInitiatedTopic() {
        return topic(Topics.VIDEO_UPLOAD_INITIATED);
    }

    @Bean
    public NewTopic videoFinalizedTopic() {
        return topic(Topics.VIDEO_FINALIZED);
    }

    @Bean
    public NewTopic videoProcessingStartedTopic() {
        return topic(Topics.VIDEO_PROCESSING_STARTED);
    }

    @Bean
    public NewTopic videoProcessedTopic() {
        return topic(Topics.VIDEO_PROCESSED);
    }

    @Bean
    public NewTopic videoRejectedTopic() {
        return topic(Topics.VIDEO_REJECTED);
    }

    @Bean
    public NewTopic userInteractionTopic() {
        return topic(Topics.USER_INTERACTION);
    }

    @Bean
    public NewTopic telemetryRecordedTopic() {
        return topic(Topics.TELEMETRY_RECORDED);
    }

    @Bean
    public NewTopic counterUpdatedTopic() {
        return topic(Topics.COUNTER_UPDATED);
    }

    @Bean
    public NewTopic feedFeaturesUpdatedTopic() {
        return topic(Topics.FEED_FEATURES_UPDATED);
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }
}
