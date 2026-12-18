package com.laawe.purchasing.purchasing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.laawe.purchasing.purchasing", "com.laawe.purchasing.common"})
@ConfigurationPropertiesScan("com.laawe.purchasing")
@EnableScheduling
public class PurchasingServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(PurchasingServiceApplication.class, args);
	}

}
