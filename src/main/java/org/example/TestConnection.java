package org.example;

import java.sql.Connection;
import java.sql.SQLException;

public class TestConnection {
    public static void main(String[] args) {
        try (Connection conn = Database.getConnection()){
            System.out.println("Підключення успішне");
        }
        catch (Exception e){
            System.out.println("Помилка: " + e.getMessage());
        }
    }
}
