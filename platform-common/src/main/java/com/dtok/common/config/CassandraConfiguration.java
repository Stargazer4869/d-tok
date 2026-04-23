package com.dtok.common.config;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.CqlSessionBuilder;
import com.datastax.oss.driver.api.core.CqlIdentifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetSocketAddress;

@Configuration
@EnableConfigurationProperties(AppCassandraProperties.class)
public class CassandraConfiguration {

    @Bean(name = "adminCqlSession", destroyMethod = "close")
    public CqlSession adminCqlSession(AppCassandraProperties properties) {
        return builder(properties).build();
    }

    @Primary
    @Bean(destroyMethod = "close")
    public CqlSession cqlSession(AppCassandraProperties properties, CassandraSchemaInitializer initializer) {
        initializer.initialize();
        return builder(properties)
                .withKeyspace(CqlIdentifier.fromCql(properties.keyspace()))
                .build();
    }

    private CqlSessionBuilder builder(AppCassandraProperties properties) {
        return CqlSession.builder()
                .addContactPoint(new InetSocketAddress(properties.host(), properties.port()))
                .withLocalDatacenter(properties.datacenter());
    }
}
