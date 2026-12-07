package com.Bruno_Negro.config_server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "CONFIG_SERVER_PASSWORD=test")
class ConfigServerApplicationTests {

	@Test
	void contextLoads() {
	}

}
