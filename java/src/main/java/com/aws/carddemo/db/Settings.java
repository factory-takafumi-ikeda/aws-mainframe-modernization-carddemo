package com.aws.carddemo.db;

import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Where the database is, from the environment variables that application.yml also uses. */
public record Settings(String url, String user, String password) {

    public static final String VARIABLES = "CARDDEMO_DB_URL, CARDDEMO_DB_USER and CARDDEMO_DB_PASSWORD";

    public static Settings fromEnvironment() {
        Map<String, String> env = System.getenv();
        return new Settings(
                env.getOrDefault("CARDDEMO_DB_URL", "jdbc:postgresql://localhost:5432/carddemo"),
                env.getOrDefault("CARDDEMO_DB_USER", "carddemo"),
                env.getOrDefault("CARDDEMO_DB_PASSWORD", "carddemo"));
    }

    public DataSource dataSource() {
        return new DriverManagerDataSource(url, user, password);
    }
}
