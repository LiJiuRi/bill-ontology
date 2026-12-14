package com.dst.ontology.web;

import com.dst.ontology.core.OntologyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 控制台-本体图谱页数据。 */
@RestController
@RequestMapping("/api/ontology")
public class OntologyController {

    private final OntologyService ontologyService;

    public OntologyController(OntologyService ontologyService) {
        this.ontologyService = ontologyService;
    }

    @GetMapping("/graph")
    public Map<String, Object> graph() {
        return ontologyService.buildOntologyGraph();
    }

    @GetMapping("/metrics")
    public List<Map<String, String>> metrics() {
        return ontologyService.getMetrics("");
    }
}
