package org.example;
import java.sql.*;
import java.util.Scanner;

public class UserAppUnsafe {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        System.out.println("Введіть SQL запит:");
        String sql = sc.nextLine();

        try (Connection conn = Database.getConnection()){
            Statement st = conn.createStatement();

            boolean hasResult = st.execute(sql);

            if (hasResult){ // повертає true, якщо запит повертає результат (ResultSet)
                ResultSet rs = st.getResultSet();
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();

                System.out.println();
                for (int i = 1; i <= cols; i++){
                    System.out.printf("%-20s", md.getColumnName(i));
                }
                System.out.println();
                System.out.println("-".repeat(cols * 20));

                // Выводим данные
                while (rs.next()){
                    for (int i = 1; i <= cols; i++){
                        String value = rs.getString(i);
                        System.out.printf("%-20s", value != null ? value : "NULL");
                    }
                    System.out.println();
                }
            } else{
                System.out.println("Операція виконана");
            }

        } catch (Exception e){
            System.out.println("Помилка: " + e.getMessage());
        }
    }
}
