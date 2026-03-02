package com.studentdb.config;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
public class DatabaseConfig {
    private static final HikariDataSource dataSource;
    // Static initializer block — runs ONCE when the class is first loaded
    static {
        Properties props = new Properties();
        try (InputStream input = DatabaseConfig.class.getClassLoader()
                .getResourceAsStream("database.properties")) {
            if (input == null) {
                throw new RuntimeException("database.properties not found on classpath");
            }
            props.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load database.properties", e);
        }
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(props.getProperty("db.url"));
        config.setUsername(props.getProperty("db.username"));
        config.setPassword(props.getProperty("db.password"));
        // Pool sizing: cores * 2 + spindles (for SSDs, spindles = 0)
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(5);
        // Connection timeout: how long to wait for a connection from the pool
        config.setConnectionTimeout(30000);  // 30 seconds
        // Idle timeout: how long a connection can sit idle before being removed
        config.setIdleTimeout(600000);  // 10 minutes
        // Max lifetime: how long a connection can exist total (prevents stale connections)
        config.setMaxLifetime(1800000);  // 30 minutes
        // Pool name for logging — helps identify which pool in logs
        config.setPoolName("StudentDB-Pool");
        dataSource = new HikariDataSource(config);
    }
    public static DataSource getDataSource() {
        return dataSource;
    }
    // Call this when the application shuts down
    public static void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}