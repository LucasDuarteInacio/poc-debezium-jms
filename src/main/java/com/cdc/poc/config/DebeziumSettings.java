package com.cdc.poc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.debezium")
public class DebeziumSettings {

	private boolean enabled = true;

	/** Diretório para offsets.dat e schema history (sem barra final). */
	private String storageDirectory = System.getProperty("java.io.tmpdir") + "/debezium-poc";

	private String postgresHostname = "localhost";
	private int postgresPort = 5432;
	private String postgresUsername = "debezium";
	private String postgresPassword = "dbz";
	/** Nome do banco PostgreSQL (database.dbname). */
	private String postgresDatabase = "inventory";

	private String topicPrefix = "inventory-cdc";
	/** Ex.: public */
	private String schemaIncludeList = "public";
	/** Ex.: public.products */
	private String tableIncludeList = "public.products";

	/** Nome do slot de replicação lógica (único por conector). */
	private String slotName = "debezium_inventory_products";

	private long offsetFlushIntervalMs = 60_000L;

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public String getStorageDirectory() {
		return storageDirectory;
	}

	public void setStorageDirectory(String storageDirectory) {
		this.storageDirectory = storageDirectory;
	}

	public String getPostgresHostname() {
		return postgresHostname;
	}

	public void setPostgresHostname(String postgresHostname) {
		this.postgresHostname = postgresHostname;
	}

	public int getPostgresPort() {
		return postgresPort;
	}

	public void setPostgresPort(int postgresPort) {
		this.postgresPort = postgresPort;
	}

	public String getPostgresUsername() {
		return postgresUsername;
	}

	public void setPostgresUsername(String postgresUsername) {
		this.postgresUsername = postgresUsername;
	}

	public String getPostgresPassword() {
		return postgresPassword;
	}

	public void setPostgresPassword(String postgresPassword) {
		this.postgresPassword = postgresPassword;
	}

	public String getPostgresDatabase() {
		return postgresDatabase;
	}

	public void setPostgresDatabase(String postgresDatabase) {
		this.postgresDatabase = postgresDatabase;
	}

	public String getTopicPrefix() {
		return topicPrefix;
	}

	public void setTopicPrefix(String topicPrefix) {
		this.topicPrefix = topicPrefix;
	}

	public String getSchemaIncludeList() {
		return schemaIncludeList;
	}

	public void setSchemaIncludeList(String schemaIncludeList) {
		this.schemaIncludeList = schemaIncludeList;
	}

	public String getTableIncludeList() {
		return tableIncludeList;
	}

	public void setTableIncludeList(String tableIncludeList) {
		this.tableIncludeList = tableIncludeList;
	}

	public String getSlotName() {
		return slotName;
	}

	public void setSlotName(String slotName) {
		this.slotName = slotName;
	}

	public long getOffsetFlushIntervalMs() {
		return offsetFlushIntervalMs;
	}

	public void setOffsetFlushIntervalMs(long offsetFlushIntervalMs) {
		this.offsetFlushIntervalMs = offsetFlushIntervalMs;
	}

}
