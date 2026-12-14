package com.dst.ontology.core;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Set;
import java.util.stream.Collectors;

import javax.sql.DataSource;

/**
 * 只读数据源 + SQL 护栏。默认关闭(ontology.db.enabled=false),CI 不需要数据库。
 * 白名单从本体 mappedToTable 自动派生——本体治理即访问控制(ADR-0002),杜绝 yml 与本体脱节。
 * shortcut: DriverManagerDataSource 无连接池,单机代查够用,上量后换 HikariCP
 */
@Configuration
@ConditionalOnProperty(name = "ontology.db.enabled", havingValue = "true")
public class DbConfig {

    @Bean
    public DataSource billDataSource(
            @Value("${ontology.db.url}") String url,
            @Value("${ontology.db.username}") String username,
            @Value("${ontology.db.password}") String password) {
        DriverManagerDataSource ds = new DriverManagerDataSource(url, username, password);
        return ds;
    }

    @Bean
    public SqlGuard sqlGuard(OntologyService ontologyService,
                             @Value("${ontology.db.max-rows:200}") int maxRows) {
        Set<String> tables = ontologyService.listClasses().stream()
                .map(r -> r.get("table"))
                .filter(t -> t != null && !t.isBlank())
                .collect(Collectors.toSet());
        return new SqlGuard(tables, maxRows);
    }
}
