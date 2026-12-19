package database;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Manages JDBC connectivity to the MySQL 'medistock' database.
 * Reads db.properties from the JVM working directory if present; missing settings
 * use the documented defaults.
 */
public final class DBConnection {
    private static final String CONFIG_FILE = "db.properties";
    private static final String DEFAULT_HOST = "localhost";
    private static final String DEFAULT_PORT = "3306";
    private static final String DEFAULT_DB = "medistock";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    private static String host = DEFAULT_HOST;
    private static String port = DEFAULT_PORT;
    private static String database = DEFAULT_DB;
    private static String username = DEFAULT_USER;
    private static String password = DEFAULT_PASSWORD;

    static {
        loadConfig();
    }

    private DBConnection() {
    }

    /**
     * Loads MySQL connection parameters from db.properties in the JVM working
     * directory. Missing files or settings leave the corresponding defaults in place.
     */
    public static synchronized void loadConfig() {
        File file = new File(CONFIG_FILE);
        Properties props = new Properties();
        if (file.exists()) {
            try (FileInputStream fis = new FileInputStream(file)) {
                props.load(fis);
            } catch (IOException e) {
                System.err.println("Warning: Could not read db.properties, using defaults: " + e.getMessage());
                props.clear();
            }
        }
        host = props.getProperty("db.host", DEFAULT_HOST).trim();
        port = props.getProperty("db.port", DEFAULT_PORT).trim();
        database = props.getProperty("db.name", DEFAULT_DB).trim();
        username = props.getProperty("db.user", DEFAULT_USER).trim();
        password = props.getProperty("db.password", DEFAULT_PASSWORD);
    }

    /**
     * Persists MySQL credentials to db.properties in the JVM working directory.
     * Runtime settings are updated only after the file has been written successfully.
     */
    public static synchronized void saveConfig(String newHost, String newPort, String newDb,
                                               String newUser, String newPassword) throws IOException {
        String savedHost = newHost != null && !newHost.trim().isEmpty() ? newHost.trim() : DEFAULT_HOST;
        String savedPort = newPort != null && !newPort.trim().isEmpty() ? newPort.trim() : DEFAULT_PORT;
        String savedDatabase = newDb != null && !newDb.trim().isEmpty() ? newDb.trim() : DEFAULT_DB;
        String savedUsername = newUser != null && !newUser.trim().isEmpty() ? newUser.trim() : DEFAULT_USER;
        String savedPassword = newPassword != null ? newPassword : "";

        Properties props = new Properties();
        props.setProperty("db.host", savedHost);
        props.setProperty("db.port", savedPort);
        props.setProperty("db.name", savedDatabase);
        props.setProperty("db.user", savedUsername);
        props.setProperty("db.password", savedPassword);

        try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
            props.store(fos, "MediStock MySQL Database Configuration");
        }

        host = savedHost;
        port = savedPort;
        database = savedDatabase;
        username = savedUsername;
        password = savedPassword;
    }

    /**
     * Builds the JDBC connection URL for the configured MySQL server and database.
     */
    public static String getJdbcUrl() {
        return String.format(
                "jdbc:mysql://%s:%s/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                host, port, database
        );
    }

    /**
     * Opens and returns a new JDBC Connection to the medistock database.
     *
     * @return active SQL Connection
     * @throws SQLException if driver is missing or connection fails
     */
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "MySQL JDBC Driver (mysql-connector-j) is missing. " +
                    "Resolve the Maven dependencies before running MediStock.", e);
        }
        return DriverManager.getConnection(getJdbcUrl(), username, password);
    }

    /**
     * Returns whether a connection can be established right now. Use
     * {@link #getConnection()} when the failure reason is needed.
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    public static String getHost() {
        return host;
    }

    public static String getPort() {
        return port;
    }

    public static String getDatabase() {
        return database;
    }

    public static String getUsername() {
        return username;
    }

    public static String getPassword() {
        return password;
    }
}
