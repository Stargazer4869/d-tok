package com.dtok.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.cassandra")
public record AppCassandraProperties(
        String host,
        int port,
        String datacenter,
        String keyspace
) {
}
