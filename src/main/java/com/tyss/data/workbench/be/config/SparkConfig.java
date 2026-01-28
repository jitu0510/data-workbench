package com.tyss.data.workbench.be.config;

import org.apache.spark.sql.SparkSession;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SparkConfig {

    @Bean
    public SparkSession getSparkSession() {

        return SparkSession.builder()
                .appName("DataReconciliation")
//                .master("spark://10.10.51.120:7077") // Spark master URL
                .master("local[*]")// Adjust according to your needs
                .config("spark.executor.memory", "6g")  // Adjust based on available RAM
                .config("spark.executor.cores", "8")   // Adjust based on available CPU cores
                .config("spark.sql.shuffle.partitions", "8")  // Adjust based on the number of CPU cores
                .config("spark.driver.memory", "512m") // to configure spark ram session
                .config("spark.local.dir", "C:/spark-temp")
                .getOrCreate();
    }

}
