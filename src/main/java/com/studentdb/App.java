package com.studentdb;
import com.studentdb.config.DatabaseConfig;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
public class App {
    public static void main(String[] args) {
        DataSource dataSource = DatabaseConfig.getDataSource();
        // Borrow a connection from the pool
        try (Connection conn = dataSource.getConnection()) {
            System.out.println("Connected via HikariCP!");
            System.out.println("Database: " + conn.getCatalog());
            String sql = "SELECT COUNT(*) AS total FROM students";
            try (PreparedStatement stmt = conn.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("Total students: " + rs.getInt("total"));
                }
            }
        } catch (SQLException e) {
            System.out.println("Query failed: " + e.getMessage());
        } finally {
            // Shutdown the pool when the app exits
            DatabaseConfig.close();
        }
    }
}