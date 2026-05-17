package com.digitalasset.payment_service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentServiceApplicationTests {

	@Test
	void applicationClass_ShouldBeAvailable() {
		assertThat(PaymentServiceApplication.class).isNotNull();
	}

}
