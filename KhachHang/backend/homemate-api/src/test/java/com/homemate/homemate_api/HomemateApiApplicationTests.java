package com.homemate.homemate_api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
class HomemateApiApplicationTests {
	@Autowired
	JdbcTemplate jdbc;

	@DynamicPropertySource
	static void testDatabase(DynamicPropertyRegistry registry) {
		TestDatabaseSupport.configure(registry);
	}

	@Test
	void contextLoads() {
		TestDatabaseSupport.assertSafe(jdbc);
	}

}
