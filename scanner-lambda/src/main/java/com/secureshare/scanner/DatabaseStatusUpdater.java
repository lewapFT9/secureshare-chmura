package com.secureshare.scanner;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class DatabaseStatusUpdater {

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;

    public DatabaseStatusUpdater() {
        this.dbUrl = System.getenv("SPRING_DATASOURCE_URL");
        this.dbUser = System.getenv("SPRING_DATASOURCE_USERNAME");
        this.dbPassword = System.getenv("SPRING_DATASOURCE_PASSWORD");
    }

    public void updateStatus(String storedFilename, String status) throws SQLException {
        String sql = "UPDATE files SET status = ? WHERE stored_filename = ?";

        try (Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status);
            stmt.setString(2, storedFilename);
            stmt.executeUpdate();
        }
    }
}