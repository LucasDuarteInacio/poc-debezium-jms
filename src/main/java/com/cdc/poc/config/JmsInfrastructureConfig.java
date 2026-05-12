package com.cdc.poc.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.annotation.EnableJms;
import org.springframework.jms.core.JmsTemplate;

import jakarta.jms.ConnectionFactory;

@Configuration
@EnableJms
@EnableConfigurationProperties({ DebeziumSettings.class, ProductJmsQueues.class, ReleaseScheduleSettings.class })
public class JmsInfrastructureConfig {

	@Bean
	public JmsTemplate jmsTemplate(ConnectionFactory connectionFactory) {
		JmsTemplate template = new JmsTemplate(connectionFactory);
		template.setReceiveTimeout(500L);
		return template;
	}

}
