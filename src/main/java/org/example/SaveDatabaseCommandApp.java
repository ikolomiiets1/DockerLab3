package org.example;

import java.sql.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SaveDatabaseCommandApp {
    //Парсить команду у форматі: command table(field1='value1', field2='value2',...)
    public static Command parseCommand(String input){
        if (input ==null || input.trim().isEmpty()){
            throw new IllegalArgumentException("Команда не може бути порожньо");
        }

        String trimmed = input.trim().replaceAll(";\\s*$", "").trim();

        Pattern readPattern = Pattern.compile("^read\\s+(\\w+)\\s*$", Pattern.CASE_INSENSITIVE);
        Matcher readMatcher = readPattern.matcher(trimmed);
        if (readMatcher.matches()){
            return new Command("read", readMatcher.group(1), new LinkedHashMap<>());
        }

        //Парсимо комаду з полями
        Pattern pattern = Pattern.compile("^(\\w+)\\s+(\\w+)\\s*\\((.+)\\)$", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(trimmed);

        if (!matcher.matches()){
            throw new IllegalArgumentException("Неправильний формат команди. Приклад: insert student(id='1001', name='Taras');");
        }

        String commandType = matcher.group(1).toLowerCase();
        String tableName = matcher.group(2);
        String fieldsPart = matcher.group(3);

        Map<String, String> fields = parseFields(fieldsPart);
        return new Command(commandType, tableName, fields);

    }

    //Парсимо поля в форматі: fied1='value1', field2='value2'
    private static Map<String, String> parseFields(String fieldsPart){
        Map<String, String> fields = new LinkedHashMap<>();
        Pattern pattern = Pattern.compile("(\\w+)\\s*=\\s*'([^']*)'");
        Matcher matcher = pattern.matcher(fieldsPart);

        while (matcher.find()){
            fields.put(matcher.group(1), matcher.group(2));
        }

        if (fields.isEmpty()){
            throw new IllegalArgumentException("Не знайдено полів у форматі field='value'");
        }
        return fields;
    }

    //Виконує INSERT операцію
    public static int executeInsert(String tableName, Map<String, String> fields) throws SQLException {
        if (fields.isEmpty()){
            throw new IllegalArgumentException("Необхідно вказати хоча б одне поле");
        }

        List<String> columns = new ArrayList<>(fields.keySet());
        List<String> values = new ArrayList<>(fields.values());

        //Формуємо список колонок з валідацією
        List<String> validatedColumns = new ArrayList<>();
        for (String col : columns){
            validatedColumns.add(validateIdentifier(col));
        }

        //Формуємо список плейсхолдерів
        List<String> placeholders = new ArrayList<>();
        for (int i = 0; i<values.size(); i++){
            placeholders.add("?");
        }

        String sql = String.format("INSERT INTO %s (%s) VALUES (%s)",
                validateIdentifier(tableName),
                String.join(", ", validatedColumns),
                String.join(", ", placeholders));

        return executePreparedStatement(sql, values);
    }

    //Виконує UPDATE операцію
    public static int executeUpdate(String tableName, Map<String, String> fields) throws SQLException {
        if (fields.size() < 2){
            throw new IllegalArgumentException("Для UPDATE потрібно мінімум 2 поля: одне для WHERE, інші для SET");
        }

        List<String> fieldNames = new ArrayList<>(fields.keySet());
        String whereField = fieldNames.get(0);
        String whereValue = fields.get(whereField);

        //SET частина
        List<String> setParts = new ArrayList<>();
        List<String> setValues = new ArrayList<>();
        for (int i = 1; i<fieldNames.size(); i++){
            String col = fieldNames.get(i);
            setParts.add(validateIdentifier(col) + " = ?");
            setValues.add(fields.get(col));
        }

        String sql = String.format("UPDATE %s SET %s WHERE %s = ?",
                validateIdentifier(tableName),
                String.join(", ", setParts),
                validateIdentifier(whereField)
                );

        setValues.add(whereValue);
        return executePreparedStatement(sql, setValues);
    }

    public static Map<String, Object> executeRead(String tableName, Map<String, String> fields) throws SQLException {
        List<String> conditions = new ArrayList<>();
        List<String> values = new ArrayList<>();

        for (Map.Entry<String, String> entry : fields.entrySet()){
            conditions.add(validateIdentifier(entry.getKey()) + " = ?");
            values.add(entry.getValue());
        }

        String sql = "SELECT * FROM " + validateIdentifier(tableName);
        if (!conditions.isEmpty()){
            sql += " WHERE " + String.join(" AND ", conditions);
        }
        Map<String, Object> result = new HashMap<>();
        List<String> columns = new ArrayList<>();
        List<List<Object>> rows = new ArrayList<>();

        try(Connection conn = Database.getConnection();
            PreparedStatement pstmt = conn.prepareStatement(sql)){
            for (int i=0; i<values.size(); i++){
                pstmt.setString(i+1, values.get(i));
            }

            try (ResultSet rs = pstmt.executeQuery()){
                ResultSetMetaData metaData = rs.getMetaData();
                int columnCount = metaData.getColumnCount();

                for (int i = 1; i<= columnCount; i++){
                    columns.add(metaData.getColumnName(i));
                }

                while (rs.next()){
                    List<Object> row = new ArrayList<>();
                    for (int i = 1; i<=columnCount; i++){
                        row.add(rs.getObject(i));
                    }
                    rows.add(row);
                }
            }
        }

        result.put("columns", columns);
        result.put("rows", rows);
        return result;
    }

    public static int executeDelete(String tableName, Map<String, String> fields) throws SQLException {
        if (fields.isEmpty()){
            throw new IllegalArgumentException("Необхідно вказати хоча б одне поле для WHERE");
        }

        List<String> conditions = new ArrayList<>();
        List<String> values = new ArrayList<>();

        for (Map.Entry<String, String> entry : fields.entrySet()){
            conditions.add(validateIdentifier(entry.getKey()) + " = ?");
            values.add(entry.getValue());
        }

        String sql = String.format("DELETE FROM %s WHERE %s",
                validateIdentifier(tableName),
        String.join( " AND ", conditions)
        );

        return executePreparedStatement(sql, values);
    }



    //Виконує SQL запит з параметрами через PreparedStatement
    private static int executePreparedStatement(String sql, List<String> values) throws SQLException {
        try (Connection conn = Database.getConnection();
            PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.size(); i++) {
                pstmt.setString(i + 1, values.get(i));
            }
            return pstmt.executeUpdate();
        }
    }

    //Валідує ідентифікатор (таблиця/колонка)
    private static String validateIdentifier(String name){
        if (name == null || !name.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")){
            throw new IllegalArgumentException("Неправильна назва: " + name);
        }
        return name;
    }

    //Клас для представлення команди
    public static class Command{
        private final String type;
        private final String tableName;
        private final Map<String, String> fields;

        public Command(String type, String tableName, Map<String, String> fields) {
            this.type = type;
            this.tableName = tableName;
            this.fields = fields;
        }

        public String getType() {return type;}
        public String getTableName() {return tableName;}
        public Map<String, String> getFields() {return fields;}
    }
}
