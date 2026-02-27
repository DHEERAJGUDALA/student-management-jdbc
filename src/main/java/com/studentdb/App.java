package com.studentdb;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Properties;
public class App {
    public static void main(String[] args) {
        // Step 1: Load config from properties file
        Properties props = new Properties();
        try (InputStream input = App.class.getClassLoader().getResourceAsStream("database.properties")) {
            if (input == null) {
                System.out.println("database.properties not found!");
                return;
            }
            props.load(input);
        } catch (IOException e) {
            System.out.println("Error reading properties: " + e.getMessage());
            return;
        }
        String url = props.getProperty("db.url");
        String username = props.getProperty("db.username");
        String password = props.getProperty("db.password");
        // Step 2: Connect and query
        try (Connection conn = DriverManager.getConnection(url, username, password)) {
            System.out.println("Connected to PostgreSQL successfully!");
            System.out.println("Database: " + conn.getCatalog());
            // Step 3: Run a simple query
            String sql = "SELECT COUNT(*) AS total FROM students";
            try (PreparedStatement stmt = conn.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("Total students: " + rs.getInt("total"));
                }
            }
        } catch (SQLException e) {
            System.out.println("Connection failed: " + e.getMessage());
        }
    }
}