package com.tyss.data.workbench.be;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class DataWorkbenchBeApplication {

	public static void main(String[] args) {
		SpringApplication.run(DataWorkbenchBeApplication.class, args);
	}

}
