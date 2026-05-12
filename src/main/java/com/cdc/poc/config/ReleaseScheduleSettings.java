package com.cdc.poc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.schedule")
public class ReleaseScheduleSettings {

	/** Spring cron (segundo, minuto, hora, dia do mês, mês, dia da semana). Padrão da POC: a cada 10 s. */
	private String releaseCron = "0/10 * * * * ?";

	/** Ex.: America/Sao_Paulo */
	private String zone = "America/Sao_Paulo";

	public String getReleaseCron() {
		return releaseCron;
	}

	public void setReleaseCron(String releaseCron) {
		this.releaseCron = releaseCron;
	}

	public String getZone() {
		return zone;
	}

	public void setZone(String zone) {
		this.zone = zone;
	}

}
