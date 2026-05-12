package com.cdc.poc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jms")
public class ProductJmsQueues {

	/** Onde os eventos CDC de produto ficam guardados até o horário liberado. */
	private String productPendingQueue = "PRODUCT.CDC.PENDING";

	/** Destino das mensagens após o disparo às 17h (consumo/processamento pode escutar esta fila). */
	private String productReleasedQueue = "PRODUCT.CDC.RELEASED";

	public String getProductPendingQueue() {
		return productPendingQueue;
	}

	public void setProductPendingQueue(String productPendingQueue) {
		this.productPendingQueue = productPendingQueue;
	}

	public String getProductReleasedQueue() {
		return productReleasedQueue;
	}

	public void setProductReleasedQueue(String productReleasedQueue) {
		this.productReleasedQueue = productReleasedQueue;
	}

}
