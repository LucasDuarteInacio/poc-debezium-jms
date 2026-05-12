package com.cdc.poc.schedule;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.cdc.poc.config.ProductJmsQueues;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Em intervalos definidos por {@code app.schedule.release-cron}, esvazia a fila pendente enviando cada payload para a fila “liberada”.
 */
@Component
public class ProductQueueReleaseScheduler {

	private static final Logger log = LoggerFactory.getLogger(ProductQueueReleaseScheduler.class);

	private final JmsTemplate jmsTemplate;
	private final ProductJmsQueues queues;
	private final ObjectMapper objectMapper;

	public ProductQueueReleaseScheduler(JmsTemplate jmsTemplate, ProductJmsQueues queues, ObjectMapper objectMapper) {
		this.jmsTemplate = jmsTemplate;
		this.queues = queues;
		this.objectMapper = objectMapper;
	}

	@Scheduled(cron = "${app.schedule.release-cron}", zone = "${app.schedule.zone}")
	public void releasePendingProductMessages() {
		log.info("iniciando schedule");
		int moved = 0;
		while (true) {
			Object body = jmsTemplate.receiveAndConvert(queues.getProductPendingQueue());
			if (body == null) {
				break;
			}
			logRegistroCdc(body);
			jmsTemplate.convertAndSend(queues.getProductReleasedQueue(), body);
			moved++;
		}
		if (moved > 0) {
			log.info("Liberação agendada: {} mensagens de {} → {}", moved, queues.getProductPendingQueue(),
					queues.getProductReleasedQueue());
		}
	}

	/** Exibe operação, tabela e snapshot do registro (after/before) do envelope Debezium. */
	private void logRegistroCdc(Object body) {
		if (!(body instanceof String json) || json.isBlank()) {
			log.info("Registro liberado: {}", body);
			return;
		}
		try {
			JsonNode root = objectMapper.readTree(json);
			JsonNode payload = root.path("payload");
			String op = payload.path("op").asText("?");
			String table = payload.path("source").path("table").asText("?");
			JsonNode registro = payload.hasNonNull("after") ? payload.get("after") : payload.get("before");
			log.info("Registro liberado: op={} tabela={} registro={}", op, table, registro);
		}
		catch (Exception e) {
			log.info("Registro liberado (JSON bruto): {}", json);
		}
	}

}
