package com.mysteel.ai.gateway;

import com.banksteel.boot.LocalBootstrap;
import org.junit.Assert;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = LocalBootstrap.class)
public class MysteelAiGatewayApplicationTests {

	@Test
	public void contextLoads() {
		Assert.assertTrue(true);
	}

}
