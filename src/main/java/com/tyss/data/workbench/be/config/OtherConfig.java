package com.tyss.data.workbench.be.config;

import jakarta.annotation.PostConstruct;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.io.File;

@Configuration
public class OtherConfig {

    @PostConstruct
    public void createDir(){
        File directory = new File("C:/Data_workbench_results");
        if (!directory.exists()) {
            directory.mkdirs();
        }
    }
    @Bean
    public ModelMapper modelMapper() {
        var modelMapper = new ModelMapper();
        modelMapper.getConfiguration().setSkipNullEnabled(true);
        modelMapper.getConfiguration().setCollectionsMergeEnabled(false);

        return modelMapper;
    }
}
