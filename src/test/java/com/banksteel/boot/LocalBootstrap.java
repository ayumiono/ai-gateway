package com.banksteel.boot;

import java.net.UnknownHostException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

@Slf4j
@SpringBootApplication
public class LocalBootstrap {

	public static void main(String[] args) throws UnknownHostException {
		ConfigurableApplicationContext application = Main.run(LocalBootstrap.class, args);
		Environment env = application.getEnvironment();
		log.info("\n----------------------------------------------------------\n\t" +
                        "Application '{}' is running! Access URLs:\n\t" +
                        "External: \thttp://{}:{}\n\t" +
                        "API测试: \thttp://{}:{}/swagger-ui.html\n\t" +
                        "API文档: \thttp://{}:{}/doc.html\n" +
                        "----------------------------------------------------------", 
				env.getProperty("spring.application.name"), 
				java.net.InetAddress.getLocalHost().getHostAddress(), 
				env.getProperty("server.port"), 
				java.net.InetAddress.getLocalHost().getHostAddress(), 
				env.getProperty("server.port"), 
				java.net.InetAddress.getLocalHost().getHostAddress(), 
				env.getProperty("server.port"));
	}

}
