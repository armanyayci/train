package com.example.demo;


import com.example.demo.lexer.Lexer;
import com.example.demo.lexer.Token;
import com.example.demo.model.Record;
import com.example.demo.parser.ParseResult;
import com.example.demo.parser.Parser;
import com.example.demo.storage.Database;
import com.example.demo.storage.Table;

import java.util.List;

/**
 * Demo application showing the custom database in action.
 */
public class Demo {
    public static void main(String[] args) {
        System.out.println("=== Custom Database Demo ===\n");

        // Create a database
        Database database = new Database("MyDatabase");
        System.out.println("Created database: " + database.getName());
        System.out.println();

        // ===== SAVE Commands =====
        System.out.println("=== SAVE Commands ===\n");

        // Save multiple suppliers with different ratings
        String command1 = "SAVE SUPPLIER \"TechCorp\" RATING 5";
        System.out.println("Command: " + command1);
        executeCommand(database, command1);
        System.out.println();

        String command2 = "SAVE SUPPLIER \"Global Supplies Inc\" RATING 4 STATUS \"Active\"";
        System.out.println("Command: " + command2);
        executeCommand(database, command2);
        System.out.println();

        String command3 = "SAVE SUPPLIER \"Budget Parts\" RATING 3 STATUS \"Pending\"";
        System.out.println("Command: " + command3);
        executeCommand(database, command3);
        System.out.println();

        String command4 = "SAVE SUPPLIER \"Premium Goods\" RATING 5 STATUS \"Active\"";
        System.out.println("Command: " + command4);
        executeCommand(database, command4);
        System.out.println();

        // Save some products
        String command5 = "SAVE PRODUCT \"Widget Pro\" PRICE 99.99 STOCK 100";
        System.out.println("Command: " + command5);
        executeCommand(database, command5);
        System.out.println();

        String command6 = "SAVE PRODUCT \"Budget Widget\" PRICE 29.99 STOCK 500";
        System.out.println("Command: " + command6);
        executeCommand(database, command6);
        System.out.println();

        // ===== FETCH Commands =====
        System.out.println("\n=== FETCH Commands ===\n");

        // Fetch all suppliers
        String fetchAll = "FETCH SUPPLIERS";
        System.out.println("Command: " + fetchAll);
        executeCommand(database, fetchAll);
        System.out.println();

        // Fetch suppliers with rating > 4
        String fetchHighRated = "FETCH SUPPLIERS GIVEN RATING > 4";
        System.out.println("Command: " + fetchHighRated);
        executeCommand(database, fetchHighRated);
        System.out.println();

        // Fetch suppliers with rating >= 4
        String fetchGoodRated = "FETCH SUPPLIERS GIVEN RATING >= 4";
        System.out.println("Command: " + fetchGoodRated);
        executeCommand(database, fetchGoodRated);
        System.out.println();

        // Fetch suppliers with rating < 5
        String fetchNotTop = "FETCH SUPPLIERS GIVEN RATING < 5";
        System.out.println("Command: " + fetchNotTop);
        executeCommand(database, fetchNotTop);
        System.out.println();

        // Fetch products with price <= 50
        String fetchAffordable = "FETCH PRODUCTS GIVEN PRICE <= 50";
        System.out.println("Command: " + fetchAffordable);
        executeCommand(database, fetchAffordable);
        System.out.println();

        // Fetch products with stock > 200
        String fetchHighStock = "FETCH PRODUCTS GIVEN STOCK > 200";
        System.out.println("Command: " + fetchHighStock);
        executeCommand(database, fetchHighStock);
        System.out.println();

        // Fetch products with price = 99.99
        String fetchExactPrice = "FETCH PRODUCTS GIVEN PRICE = 99.99";
        System.out.println("Command: " + fetchExactPrice);
        executeCommand(database, fetchExactPrice);
        System.out.println();

        // ===== Show Final Database State =====
        System.out.println("\n=== Final Database State ===");
        System.out.println("Tables: " + database.getTableNames());
        System.out.println();

        for (String tableName : database.getTableNames()) {
            Table table = database.getTable(tableName);
            System.out.println("Table: " + tableName + " (" + table.count() + " records)");
            for (Record record : table.findAll()) {
                System.out.println("  " + record);
            }
            System.out.println();
        }
    }

    /**
     * Executes a command string through the lexer and parser.
     */
    private static void executeCommand(Database database, String command) {
        try {
            // Tokenize
            Lexer lexer = new Lexer(command);
            List<Token> tokens = lexer.tokenize();

            // Parse and execute
            Parser parser = new Parser(tokens, database);
            ParseResult result = parser.parse();

            // Print result
            if (result.isSuccess()) {
                System.out.println("Success: " + result.getMessage());

                // Print single record if present
                if (result.getRecord() != null) {
                    System.out.println("  Record: " + result.getRecord());
                }

                // Print multiple records if present
                if (!result.getRecords().isEmpty()) {
                    for (Record record : result.getRecords()) {
                        System.out.println("  " + record);
                    }
                }
            } else {
                System.out.println("Error: " + result.getMessage());
            }
        } catch (Exception e) {
            System.out.println("Exception: " + e.getMessage());
        }
    }
}
