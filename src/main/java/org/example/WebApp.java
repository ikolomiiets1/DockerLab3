package org.example;
import io.javalin.Javalin;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

public class WebApp {
    public static void main(String[] args) {
        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public");
        }).start(7070);

        //Головна сторінка
        app.get("/", ctx -> {
            ctx.redirect("/index.html");
        });

        //АПІ - Отримання всіх станцій
        app.get("/api/stations", ctx -> {
           try{
               Connection conn = Database.getConnection();
               Statement stmt = conn.createStatement();
               ResultSet rs = stmt.executeQuery("SELECT * FROM station");

               StringBuilder json = new StringBuilder("[");
               boolean first = true;

               while (rs.next()){
                   if (!first) json.append(",");
                   json.append("{")
                           .append("\"id\":").append(rs.getInt("id")).append(",")
                           .append("\"name\":\"").append(rs.getString("name")).append("\"")
//                           .append("\"city\":\"").append(rs.getString("city")).append("\"")
                           .append("}");
                   first = false;
               }
               json.append("]");

               ctx.json(json.toString());
               conn.close();
           } catch (Exception e){
               ctx.status(500).json("{\"error\":\"" + e.getMessage() + "\"}");
           }
        });

        //АПІ - Виконання SQL-запиту (Без захисту від SQL Injection)
        app.post("/api/execute-sql", ctx -> {
            //Дістаємо параметр sql з форми (з POST-запиту)
            String sqlQuery = ctx.formParam("sql");

            //Перевіряємо, що запит не порожній
            if (sqlQuery == null || sqlQuery.trim().isEmpty()){
                ctx.status(400).contentType("application/json")
                        .result("{\"error\":\"SQL запит не може бути порожнім\"}");
                return;
            }

            //Відкриваємо з'єднання
            try (Connection conn = Database.getConnection()){
                Statement stmt = conn.createStatement();

                //Приводимо SQL до верхнього регістру
                String trimmedSql = sqlQuery.trim().toUpperCase();

                //Перевірка, чи це SELECT запит
                if (trimmedSql.startsWith("SELECT")){
                    //SELECT запит - повертаємо результати
                    try (ResultSet rs = stmt.executeQuery(trimmedSql)){
                        //Отриуємо метадані
                        java.sql.ResultSetMetaData metaData = rs.getMetaData(); //інформація стосовно колонок таблиці
                        int columnCount = metaData.getColumnCount(); //кількість колонок

                        //Починаємо збирати JSON вручну
                        StringBuilder json = new StringBuilder("{\"success\":true,\"type\":\"SELECT\",\"columns\":[");
                        //Додаємо назви колонок
                        for (int i = 1; i <= columnCount; i++){
                            if (i > 1) json.append(",");
                            json.append("\"").append(escapeJson(metaData.getColumnName(i))).append("\"");
                        }
                        json.append("],\"rows\":[");

                        //Додаємо дані
                        boolean firstRow = true;
                        while (rs.next()){
                            if (!firstRow) json.append(",");
                            json.append("[");
                            for (int i=1; i<=columnCount; i++){
                                if (i > 1) json.append(",");
                                Object value = rs.getObject(i);
                                if (value == null){
                                    json.append("null");
                                } else if (value instanceof Number){
                                    json.append(value);
                                } else{
                                    json.append("\"").append(escapeJson(value.toString())).append("\"");
                                }
                            }
                            json.append("]");
                            firstRow = false;
                        }
                        json.append("]}");
                        ctx.contentType("application/json").result(json.toString());
                    }
                }
                else if (trimmedSql.startsWith("INSERT") || trimmedSql.startsWith("UPDATE") || trimmedSql.startsWith("DELETE")){
                    //INSERT, UPDATE, DELETE - повертаємо кількість змінених рядків
                    int affectedRows = stmt.executeUpdate(sqlQuery);
                    ctx.contentType("application/json")
                            .result("{\"success\":true,\"type\":\"" +
                                    trimmedSql.split("\\s++")[0] + "\",\"affectedRows\":" + affectedRows + "}");
                }
                else{
                    //Інші типи запитів (CREATE, DROP, ALTER тощо)
                    boolean hasResultSet = stmt.execute(sqlQuery);
                    if (hasResultSet){

                    } else{
                        int updateCount = stmt.getUpdateCount();
                        ctx.contentType("application/json")
                                .result("{\"success\":true,\"type\":\"OTHER\",\"affectedRows\":" + updateCount + "}");
                    }
                }
            }
            catch (Exception e){
                ctx.status(500).contentType("application/json")
                        .result("\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
        });


        //Апі для виконання безпечного SQL-запиту з захистом від SQL Injection
        app.post("/api/execute-safe-sql", ctx -> {
            String sqlQuery = ctx.formParam("sql");
            if (sqlQuery == null || sqlQuery.trim().isEmpty()){
                ctx.status(400).contentType("application/json")
                        .result("{\"success\":false,\"error\":\"Команда не може бути порожньою\"}");
                return;
            }

            try{
                SaveDatabaseCommandApp.Command parsedCommand = SaveDatabaseCommandApp.parseCommand(sqlQuery);

                Map<String, Object> result = new HashMap<>();
                result.put("type", parsedCommand.getType());

                switch(parsedCommand.getType().toLowerCase()){
                    case "insert":
                        int insertRows = SaveDatabaseCommandApp.executeInsert(
                            parsedCommand.getTableName(),
                            parsedCommand.getFields()
                        );
                        result.put("success", true);
                        result.put("affectedRows", insertRows);
                        break;
                    case "delete":
                        int deleteRows = SaveDatabaseCommandApp.executeDelete(
                                parsedCommand.getTableName(),
                                parsedCommand.getFields()
                        );
                        result.put("success", true);
                        result.put("affectedRows", deleteRows);
                        break;
                    case "update":
                        int updateRows = SaveDatabaseCommandApp.executeUpdate(
                                parsedCommand.getTableName(),
                                parsedCommand.getFields()
                        );
                        result.put("success", true);
                        result.put("affectedRows", updateRows);
                        break;
                    case "read":
                        Map<String, Object> readResult = SaveDatabaseCommandApp.executeRead(
                                parsedCommand.getTableName(),
                                parsedCommand.getFields()
                        );
                        result.put("success", true);
                        result.put("columns", readResult.get("columns"));
                        result.put("rows", readResult.get("rows"));
                        break;
                    default:
                        throw new IllegalArgumentException("Невідома команда: " + parsedCommand.getType());
                }

                ctx.contentType("application/json").json(result);

            } catch (IllegalArgumentException e){
                ctx.status(400).contentType("application/json")
                        .result("{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            } catch (Exception e){
                ctx.status(500).contentType("application/json")
                        .result("{\"success\":false,\"error\":\"" + escapeJson(e.getMessage()) + "\"}");
            }
        });
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
