import java.io.*;
import java.util.*;
import java.util.regex.*;

public class PostgresToMongoConverter {
    
    public static void main(String[] args) {
        try {
            List<String> tableDefinitions = readInputFile("tablas_postgres.txt");
            List<String> mongoScripts = convertToMongoScript(tableDefinitions);
            writeOutputFile("script_mongo.js", mongoScripts);
            
            System.out.println("Conversión completada. Script MongoDB generado: script_mongo.js");
            
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
    
    public static List<String> readInputFile(String filename) throws IOException {
        List<String> lines = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new FileReader(filename));
        String line;
        
        while ((line = reader.readLine()) != null) {
            lines.add(line);
        }
        reader.close();
        
        return lines;
    }
    
    public static List<String> convertToMongoScript(List<String> postgresLines) {
        List<String> mongoScripts = new ArrayList<>();
        List<TableDefinition> tables = parseTableDefinitions(postgresLines);
        
        mongoScripts.add("// Script para crear colecciones en MongoDB");
        mongoScripts.add("");
        
        for (TableDefinition table : tables) {
            mongoScripts.addAll(generateTableScript(table));
            mongoScripts.add("");
        }
        
        return mongoScripts;
    }
    
    public static List<TableDefinition> parseTableDefinitions(List<String> lines) {
        List<TableDefinition> tables = new ArrayList<>();
        TableDefinition currentTable = null;
        boolean inTableDefinition = false;
        
        for (String line : lines) {
            line = line.trim();
            
            if (line.startsWith("Tabla «") || line.startsWith("Tabla \"")) {
                if (currentTable != null) {
                    tables.add(currentTable);
                }
                currentTable = extractTableName(line);
                inTableDefinition = true;
                continue;
            }
            
            if (line.startsWith("Índices:") || line.startsWith("Foreign-key constraints:")) {
                inTableDefinition = false;
                continue;
            }
            
            if (inTableDefinition && currentTable != null && !line.isEmpty() && 
                !line.startsWith("--") && !line.startsWith("Columna") && 
                !line.startsWith("=====")) {
                
                ColumnDefinition column = parseColumn(line);
                if (column != null) {
                    currentTable.addColumn(column);
                }
            }
        }
        
        if (currentTable != null) {
            tables.add(currentTable);
        }
        
        return tables;
    }
    
    public static TableDefinition extractTableName(String line) {
        Pattern pattern = Pattern.compile("Tabla.*?[«\"]([^»\"]+)[»\"]");
        Matcher matcher = pattern.matcher(line);
        
        if (matcher.find()) {
            String fullTableName = matcher.group(1);
            String[] parts = fullTableName.split("\\.");
            String tableName = parts.length > 1 ? parts[1] : parts[0];
            return new TableDefinition(tableName, fullTableName);
        }
        
        return new TableDefinition("unknown_table", "unknown_table");
    }
    
    public static ColumnDefinition parseColumn(String line) {
        String[] parts = line.split("\\|");
        if (parts.length < 2) return null;
        
        String columnName = parts[0].trim();
        String type = parts[1].trim();
        
        if (columnName.isEmpty() || type.isEmpty() || 
            columnName.equals("Columna") || type.equals("Tipo")) {
            return null;
        }
        
        return new ColumnDefinition(columnName, type);
    }
    
    public static List<String> generateTableScript(TableDefinition table) {
        List<String> script = new ArrayList<>();
        
        script.add("// Colección: " + table.getFullName());
        script.add("db.createCollection(\"" + table.getName() + "\", {");
        script.add("    validator: {");
        script.add("        $jsonSchema: {");
        script.add("            bsonType: \"object\",");
        script.add("            properties: {");
        
        for (int i = 0; i < table.getColumns().size(); i++) {
            ColumnDefinition column = table.getColumns().get(i);
            String comma = (i < table.getColumns().size() - 1) ? "," : "";
            script.add("                " + generateProperty(column) + comma);
        }
        
        script.add("            }");
        script.add("        }");
        script.add("    }");
        script.add("});");
        
        return script;
    }
    
    public static String generateProperty(ColumnDefinition column) {
        String property = "\"" + column.getName() + "\": { ";
        property += "bsonType: \"" + mapPostgresTypeToMongo(column.getType()) + "\"";
        
        if (column.getType().toLowerCase().contains("varying")) {
            Pattern pattern = Pattern.compile("varying\\((\\d+)\\)");
            Matcher matcher = pattern.matcher(column.getType().toLowerCase());
            if (matcher.find()) {
                property += ", maxLength: " + matcher.group(1);
            }
        }
        
        property += " }";
        return property;
    }
    
    public static String mapPostgresTypeToMongo(String postgresType) {
        String type = postgresType.toLowerCase();
        
        if (type.contains("integer") || type.contains("serial")) {
            return "int";
        } else if (type.contains("character varying") || type.contains("varchar") || 
                   type.contains("text")) {
            return "string";
        } else if (type.contains("timestamp") || type.contains("date")) {
            return "date";
        } else if (type.contains("boolean")) {
            return "bool";
        } else if (type.contains("numeric") || type.contains("decimal")) {
            return "double";
        } else {
            return "string";
        }
    }
    
    public static void writeOutputFile(String filename, List<String> lines) throws IOException {
        BufferedWriter writer = new BufferedWriter(new FileWriter(filename));
        for (String line : lines) {
            writer.write(line);
            writer.newLine();
        }
        writer.close();
    }
}

class TableDefinition {
    private String name;
    private String fullName;
    private List<ColumnDefinition> columns;
    
    public TableDefinition(String name, String fullName) {
        this.name = name;
        this.fullName = fullName;
        this.columns = new ArrayList<>();
    }
    
    public void addColumn(ColumnDefinition column) {
        this.columns.add(column);
    }
    
    public String getName() { return name; }
    public String getFullName() { return fullName; }
    public List<ColumnDefinition> getColumns() { return columns; }
}

class ColumnDefinition {
    private String name;
    private String type;
    
    public ColumnDefinition(String name, String type) {
        this.name = name;
        this.type = type;
    }
    
    public String getName() { return name; }
    public String getType() { return type; }
}