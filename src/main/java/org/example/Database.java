package org.example;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.TimeZone;

public class Database {
//    private static final String URL = "jdbc:postgresql://localhost:5432/railway";
    private static final String URL = "jdbc:postgresql://localhost:5432/railway";

    private static final String USER = "postgres";
    private static final String PASSWORD = "postgres";

    static {
        // Устанавливаем корректную таймзону для PostgreSQL (Kyiv вместо устаревшей Kiev)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Kyiv"));
    }

    public static Connection getConnection() {
        try{
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (Exception e){
            throw new RuntimeException("Помилка підключення до БД: " + e.getMessage());
        }
    }
}
