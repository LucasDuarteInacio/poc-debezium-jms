package com.cdc.poc.debezium;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

import com.cdc.poc.config.DebeziumSettings;
import com.cdc.poc.config.ProductJmsQueues;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.debezium.engine.ChangeEvent;
import io.debezium.engine.DebeziumEngine;
import io.debezium.engine.format.Json;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * CDC PostgreSQL/decodificador {@code pgoutput} (tabela em {@link DebeziumSettings#getTableIncludeList()}) → fila JMS pendente.
 */
@Component
@ConditionalOnProperty(prefix = "app.debezium", name = "enabled", havingValue = "true")
public class DebeziumPostgresProductToJms {

	private static final Logger log = LoggerFactory.getLogger(DebeziumPostgresProductToJms.class);

	private final DebeziumSettings debeziumSettings;
	private final ProductJmsQueues queues;
	private final JmsTemplate jmsTemplate;
	private final ObjectMapper objectMapper;

	private final AtomicReference<DebeziumEngine<ChangeEvent<String, String>>> engineRef = new AtomicReference<>();

	private ExecutorService executor;

	public DebeziumPostgresProductToJms(DebeziumSettings debeziumSettings, ProductJmsQueues queues,
			JmsTemplate jmsTemplate, ObjectMapper objectMapper) {
		this.debeziumSettings = debeziumSettings;
		this.queues = queues;
		this.jmsTemplate = jmsTemplate;
		this.objectMapper = objectMapper;
	}

	@PostConstruct
	public void start() throws Exception {
		Path storage = Path.of(debeziumSettings.getStorageDirectory());
		Files.createDirectories(storage);
		Path offsetFile = storage.resolve("offsets.dat");
		Path schemaHistoryFile = storage.resolve("schema-history.dat");

		Properties props = new Properties();
		props.setProperty("name", "product-cdc-engine");
		props.setProperty("connector.class", "io.debezium.connector.postgresql.PostgresConnector");
		props.setProperty("offset.storage", "org.apache.kafka.connect.storage.FileOffsetBackingStore");
		props.setProperty("offset.storage.file.filename", offsetFile.toAbsolutePath().toString());
		props.setProperty("offset.flush.interval.ms", String.valueOf(debeziumSettings.getOffsetFlushIntervalMs()));

		props.setProperty("database.hostname", debeziumSettings.getPostgresHostname());
		props.setProperty("database.port", String.valueOf(debeziumSettings.getPostgresPort()));
		props.setProperty("database.user", debeziumSettings.getPostgresUsername());
		props.setProperty("database.password", debeziumSettings.getPostgresPassword());
		props.setProperty("database.dbname", debeziumSettings.getPostgresDatabase());
		props.setProperty("topic.prefix", debeziumSettings.getTopicPrefix());
		props.setProperty("schema.include.list", debeziumSettings.getSchemaIncludeList());
		props.setProperty("table.include.list", debeziumSettings.getTableIncludeList());
		props.setProperty("plugin.name", "pgoutput");
		props.setProperty("slot.name", debeziumSettings.getSlotName());
		props.setProperty("publication.autocreate.mode", "filtered");
		props.setProperty("schema.history.internal", "io.debezium.storage.file.history.FileSchemaHistory");
		props.setProperty("schema.history.internal.file.filename", schemaHistoryFile.toAbsolutePath().toString());
		props.setProperty("snapshot.mode", "initial");

		DebeziumEngine<ChangeEvent<String, String>> engine = DebeziumEngine.create(Json.class)
			.using(props)
			.notifying(this::onChangeEvent)
			.build();

		engineRef.set(engine);
		executor = Executors.newSingleThreadExecutor(r -> {
			Thread t = new Thread(r, "debezium-postgres-product");
			t.setDaemon(true);
			return t;
		});
		executor.execute(engine);
		log.info("Debezium embarcado (PostgreSQL) iniciado; fila pendente: {}", queues.getProductPendingQueue());
	}

	private void onChangeEvent(ChangeEvent<String, String> record) {
		try {
			String value = record.value();
			if (value == null) {
				return;
			}
			JsonNode root = objectMapper.readTree(value);
			JsonNode payload = root.get("payload");
			if (payload == null || payload.isNull()) {
				return;
			}
			JsonNode source = payload.get("source");
			if (source == null || !source.hasNonNull("table")) {
				return;
			}
			String table = source.get("table").asText();
			if (!table.equalsIgnoreCase(expectedTableSimpleName())) {
				return;
			}
			String op = payload.path("op").asText("");
			if (op.isEmpty()) {
				return;
			}
			jmsTemplate.convertAndSend(queues.getProductPendingQueue(), value);
		}
		catch (Exception e) {
			log.error("Falha ao processar evento Debezium (ignorado para não parar o engine)", e);
		}
	}

	private String expectedTableSimpleName() {
		String full = debeziumSettings.getTableIncludeList();
		int dot = full.lastIndexOf('.');
		return dot >= 0 ? full.substring(dot + 1) : full;
	}

	@PreDestroy
	public void stop() throws Exception {
		DebeziumEngine<ChangeEvent<String, String>> engine = engineRef.getAndSet(null);
		if (engine != null) {
			engine.close();
		}
		if (executor != null) {
			executor.shutdown();
			if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
				executor.shutdownNow();
			}
		}
		log.info("Debezium embarcado (PostgreSQL) encerrado.");
	}

}
