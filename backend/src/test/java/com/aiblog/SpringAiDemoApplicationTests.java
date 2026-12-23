package com.aiblog;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.sql.init.mode=never",
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/unused",
        "spring.ai.dashscope.api-key=offline",
        "jwt.secret=test-only-signing-key-for-isolated-context-12345678"
})
class SpringAiDemoApplicationTests {

	@Test
	void contextLoads() {
	}

}
