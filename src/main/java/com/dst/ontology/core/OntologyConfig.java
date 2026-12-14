package com.dst.ontology.core;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

@Configuration
public class OntologyConfig {

    @Bean
    public OntologyService ontologyService(
            @Value("${ontology.path:ontology}") String ontologyPath) {
        return new OntologyService(Path.of(ontologyPath));
    }
}
