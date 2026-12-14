package com.dst.ontology.core;

import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.query.QuerySolution;
import org.apache.jena.query.ResultSet;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.Resource;
import org.apache.jena.riot.RDFDataMgr;
import org.topbraid.shacl.validation.ValidationUtil;
import org.topbraid.shacl.vocabulary.SH;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 本体装载与查询。SPARQL 只用于查本体图本身(ADR-0001),数据查询走 SQL。
 */
public class OntologyService {

    private static final String NS = "https://dstcar.com/ontology/bill#";
    private static final String PREFIXES = """
            PREFIX owl:  <http://www.w3.org/2002/07/owl#>
            PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
            PREFIX skos: <http://www.w3.org/2004/02/skos/core#>
            PREFIX bom:  <https://dstcar.com/ontology/bill#>
            """;

    private final Model model;
    private final Model shapes;

    public OntologyService(Path ontologyDir) {
        this.model = ModelFactory.createDefaultModel();
        try (Stream<Path> files = Files.list(ontologyDir)) {
            files.filter(f -> f.toString().endsWith(".ttl"))
                 .sorted()
                 .forEach(f -> RDFDataMgr.read(model, f.toString()));
        } catch (Exception e) {
            throw new IllegalStateException("加载本体失败: " + ontologyDir, e);
        }
        this.shapes = ModelFactory.createDefaultModel();
        try (Stream<Path> files = Files.walk(ontologyDir.resolve("shacl"))) {
            files.filter(f -> f.toString().endsWith(".ttl"))
                 .sorted()
                 .forEach(f -> RDFDataMgr.read(shapes, f.toString()));
        } catch (Exception e) {
            throw new IllegalStateException("加载 SHACL 约束失败", e);
        }
        if (model.isEmpty()) {
            throw new IllegalStateException("本体目录为空: " + ontologyDir);
        }
    }

    /** 返回违规消息;空列表 = 通过。CI 门禁第一道闸。 */
    public List<String> validate() {
        Resource report = ValidationUtil.validateModel(model, shapes, true);
        if (report.getProperty(SH.conforms).getBoolean()) {
            return List.of();
        }
        List<String> violations = new ArrayList<>();
        report.listProperties(SH.result).forEach(st -> {
            Resource r = st.getResource();
            String path = Optional.ofNullable(r.getProperty(SH.resultPath))
                    .map(p -> p.getObject().toString()).orElse("");
            String msg = Optional.ofNullable(r.getProperty(SH.resultMessage))
                    .map(m -> m.getString()).orElse("");
            violations.add(path + ": " + msg + " [" + r.getURI() + "]");
        });
        return violations;
    }

    /** 全部实体类:iri、中文名、说明、映射表。 */
    public List<Map<String, String>> listClasses() {
        String sparql = PREFIXES + """
                SELECT ?cls ?label ?comment ?table WHERE {
                  ?cls a owl:Class ; rdfs:label ?label .
                  FILTER(STRSTARTS(STR(?cls), "%s"))
                  FILTER(langMatches(lang(?label), "zh"))
                  FILTER NOT EXISTS { ?cls a bom:Metric }
                  OPTIONAL { ?cls rdfs:comment ?comment . FILTER(langMatches(lang(?comment), "zh")) }
                  OPTIONAL { ?cls bom:mappedToTable ?table }
                } ORDER BY ?label
                """.formatted(NS);
        return query(sparql, "cls", "label", "comment", "table");
    }

    /** 术语消歧:按中文名或别名模糊匹配实体与指标。 */
    public List<Map<String, String>> resolveTerm(String keyword) {
        String kw = sanitize(keyword);
        String sparql = PREFIXES + """
                SELECT ?cls ?label ?comment ?table WHERE {
                  { ?cls rdfs:label ?any } UNION { ?cls skos:altLabel ?any }
                  ?cls rdfs:label ?label . FILTER(langMatches(lang(?label), "zh"))
                  FILTER(CONTAINS(LCASE(STR(?any)), LCASE("%s")))
                  FILTER NOT EXISTS { ?cls a owl:ObjectProperty }
                  OPTIONAL { ?cls rdfs:comment ?comment . FILTER(langMatches(lang(?comment), "zh")) }
                  OPTIONAL { ?cls bom:mappedToTable ?table }
                } ORDER BY ?label LIMIT 10
                """.formatted(kw);
        return query(sparql, "cls", "label", "comment", "table");
    }

    /** 指标及口径;name 为空时列全部。 */
    public List<Map<String, String>> getMetrics(String name) {
        String kw = sanitize(name);
        String sparql = PREFIXES + """
                SELECT ?m ?label ?formula ?grain ?table WHERE {
                  ?m a bom:Metric ; rdfs:label ?label .
                  FILTER(langMatches(lang(?label), "zh"))
                  OPTIONAL { ?m bom:formula ?formula }
                  OPTIONAL { ?m bom:grain ?grain }
                  OPTIONAL { ?m bom:sourceTable ?table }
                  %s
                } ORDER BY ?label
                """.formatted(kw.isBlank() ? "" : "FILTER(CONTAINS(?label, \"%s\"))".formatted(kw));
        return query(sparql, "m", "label", "formula", "grain", "table");
    }

    /** 关系列表:谓词、中文标签、domain、range(均为 IRI)。 */
    public List<Map<String, String>> listRelations() {
        String sparql = PREFIXES + """
                SELECT ?p ?label ?domain ?range WHERE {
                  ?p a owl:ObjectProperty .
                  OPTIONAL { ?p rdfs:label ?label }
                  OPTIONAL { ?p rdfs:domain ?domain }
                  OPTIONAL { ?p rdfs:range ?range }
                }
                """;
        return query(sparql, "p", "label", "domain", "range");
    }

    /** 控制台图谱:节点=实体(含列注解),边=对象属性 domain→range。 */
    public Map<String, Object> buildOntologyGraph() {
        Map<String, List<String>> columns = new LinkedHashMap<>();
        String colQuery = PREFIXES + "SELECT ?cls ?col WHERE { ?cls bom:hasColumn ?col }";
        for (Map<String, String> r : query(colQuery, "cls", "col")) {
            columns.computeIfAbsent(localName(r.get("cls")), k -> new ArrayList<>()).add(r.get("col"));
        }
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (Map<String, String> c : listClasses()) {
            String id = localName(c.get("cls"));
            Map<String, Object> n = new LinkedHashMap<>();
            n.put("id", id);
            n.put("label", c.get("label"));
            n.put("comment", c.get("comment"));
            n.put("table", c.get("table"));
            n.put("columns", columns.getOrDefault(id, List.of()));
            nodes.add(n);
        }
        List<Map<String, Object>> edges = new ArrayList<>();
        for (Map<String, String> r : listRelations()) {
            if (r.get("domain") == null || r.get("range") == null) {
                continue;
            }
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("source", localName(r.get("domain")));
            e.put("target", localName(r.get("range")));
            e.put("label", r.getOrDefault("label", localName(r.get("p"))));
            edges.add(e);
        }
        return Map.of("nodes", nodes, "edges", edges);
    }

    private static String localName(String iri) {
        if (iri == null) {
            return "";
        }
        int i = iri.lastIndexOf('#');
        return i >= 0 ? iri.substring(i + 1) : iri.substring(iri.lastIndexOf('/') + 1);
    }

    private List<Map<String, String>> query(String sparql, String... vars) {
        List<Map<String, String>> rows = new ArrayList<>();
        try {
            ResultSet rs = QueryExecutionFactory.create(sparql, model).execSelect();
            while (rs.hasNext()) {
                QuerySolution sol = rs.next();
                Map<String, String> row = new LinkedHashMap<>();
                for (String v : vars) {
                    row.put(v, sol.contains(v) ? sol.get(v).toString() : "");
                }
                rows.add(row);
            }
        } catch (Exception e) {
            throw new IllegalStateException("本体查询失败: " + e.getMessage(), e);
        }
        return rows;
    }

    private static String sanitize(String s) {
        return s == null ? "" : s.replace("\"", "").replace("\\", "").trim();
    }
}
