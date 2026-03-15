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

        // Start automatic backup (every 30 seconds, deletes files older than 30 minutes)
        database.startAutoBackup();
        System.out.println("Auto-backup enabled (30s interval, 30min retention)");
        System.out.println();

        // ===== SAVE Commands =====
        System.out.println("=== SAVE Commands ===\n");

        // Save multiple suppliers with different ratings
        String command1 = "SAVE SUPPLIER \"TechCorp\" RATING 5 STATUS \"Active\"";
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

        String constraintSupplierActive = "CONSTRAINT SUPPLIER STATUS = \"Active\"";
        System.out.println("Command: " + constraintSupplierActive);
        executeCommand(database, constraintSupplierActive);
        System.out.println();

        String constraintSupplierRating = "CONSTRAINT SUPPLIER RATING >= 3";
        System.out.println("Command: " + constraintSupplierRating);
        executeCommand(database, constraintSupplierRating);
        System.out.println();

        String command4b = "SAVE SUPPLIER \"Dormant Services\" RATING 2 STATUS \"Pending\"";
        System.out.println("Command: " + command4b);
        executeCommand(database, command4b);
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

        // Fetch top 2 suppliers by rating
        String fetchTopSuppliers = "FETCH SUPPLIERS GIVEN RATING >= 3 ORDER BY RATING DESC LIMIT 2";
        System.out.println("Command: " + fetchTopSuppliers);
        executeCommand(database, fetchTopSuppliers);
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

        // Fetch products sorted by price (ascending)
        String fetchProductsSorted = "FETCH PRODUCTS ORDER BY PRICE ASC";
        System.out.println("Command: " + fetchProductsSorted);
        executeCommand(database, fetchProductsSorted);
        System.out.println();

        // ===== Multiple AND Conditions =====
        System.out.println("\n=== Multiple AND Conditions ===\n");

        // Fetch suppliers with rating > 4 AND status = "Active"
        String fetchHighRatedActive = "FETCH SUPPLIERS GIVEN RATING > 4 AND STATUS = \"Active\"";
        System.out.println("Command: " + fetchHighRatedActive);
        executeCommand(database, fetchHighRatedActive);
        System.out.println();

        // Fetch suppliers with rating >= 4 AND status = "Active"
        String fetchGoodRatedActive = "FETCH SUPPLIERS GIVEN RATING >= 4 AND STATUS = \"Active\"";
        System.out.println("Command: " + fetchGoodRatedActive);
        executeCommand(database, fetchGoodRatedActive);
        System.out.println();

        // Count suppliers with rating >= 4 AND status = "Active"
        String countGoodRatedActive = "COUNT SUPPLIERS GIVEN RATING >= 4 AND STATUS = \"Active\"";
        System.out.println("Command: " + countGoodRatedActive);
        executeCommand(database, countGoodRatedActive);
        System.out.println();

        // Fetch products with price < 50 AND stock > 200
        String fetchAffordableHighStock = "FETCH PRODUCTS GIVEN PRICE < 50 AND STOCK > 200";
        System.out.println("Command: " + fetchAffordableHighStock);
        executeCommand(database, fetchAffordableHighStock);
        System.out.println();

        // ===== COUNT Commands =====
        System.out.println("\n=== COUNT Commands ===\n");

        String countSuppliers = "COUNT SUPPLIERS";
        System.out.println("Command: " + countSuppliers);
        executeCommand(database, countSuppliers);
        System.out.println();

        String countActiveSuppliers = "COUNT SUPPLIERS GIVEN STATUS = \"Active\"";
        System.out.println("Command: " + countActiveSuppliers);
        executeCommand(database, countActiveSuppliers);
        System.out.println();

        String countSuppliersByStatus = "COUNT SUPPLIERS BY STATUS";
        System.out.println("Command: " + countSuppliersByStatus);
        executeCommand(database, countSuppliersByStatus);
        System.out.println();

        String countHighRatedByStatus = "COUNT SUPPLIERS GIVEN RATING >= 4 BY STATUS";
        System.out.println("Command: " + countHighRatedByStatus);
        executeCommand(database, countHighRatedByStatus);
        System.out.println();

        // ===== OR Conditions =====
        System.out.println("\n=== OR Conditions ===\n");

        // Fetch suppliers with status = "Active" OR status = "Pending"
        String fetchActiveOrPending = "FETCH SUPPLIERS GIVEN STATUS = \"Active\" OR STATUS = \"Pending\"";
        System.out.println("Command: " + fetchActiveOrPending);
        executeCommand(database, fetchActiveOrPending);
        System.out.println();

        // Fetch suppliers with rating = 3 OR rating = 5
        String fetchRating3Or5 = "FETCH SUPPLIERS GIVEN RATING = 3 OR RATING = 5";
        System.out.println("Command: " + fetchRating3Or5);
        executeCommand(database, fetchRating3Or5);
        System.out.println();

        // ===== Combined AND/OR Conditions =====
        System.out.println("\n=== Combined AND/OR Conditions ===\n");

        // Fetch suppliers with rating >= 4 AND (status = "Active" OR status = "Pending")
        String fetchRatedActiveOrPending = "FETCH SUPPLIERS GIVEN RATING >= 4 AND STATUS = \"Active\" OR STATUS = \"Pending\"";
        System.out.println("Command: " + fetchRatedActiveOrPending);
        executeCommand(database, fetchRatedActiveOrPending);
        System.out.println();

        // ===== String Filtering Conditions =====
        System.out.println("\n=== String Filtering Conditions ===\n");

        // Fetch suppliers with name CONTAINS "Tech"
        String fetchTechSuppliers = "FETCH SUPPLIERS GIVEN name CONTAINS \"Tech\"";
        System.out.println("Command: " + fetchTechSuppliers);
        executeCommand(database, fetchTechSuppliers);
        System.out.println();

        // Fetch products with name STARTS_WITH "Budget"
        String fetchBudgetProducts = "FETCH PRODUCTS GIVEN name STARTS_WITH \"Budget\"";
        System.out.println("Command: " + fetchBudgetProducts);
        executeCommand(database, fetchBudgetProducts);
        System.out.println();

        // Fetch suppliers with name CONTAINS "Corp" OR name CONTAINS "Inc"
        String fetchCorpOrInc = "FETCH SUPPLIERS GIVEN name CONTAINS \"Corp\" OR name CONTAINS \"Inc\"";
        System.out.println("Command: " + fetchCorpOrInc);
        executeCommand(database, fetchCorpOrInc);
        System.out.println();

        // Fetch suppliers with name STARTS_WITH \"Premium\" AND RATING = 5
        String fetchPremiumRated = "FETCH SUPPLIERS GIVEN name STARTS_WITH \"Premium\" AND RATING = 5";
        System.out.println("Command: " + fetchPremiumRated);
        executeCommand(database, fetchPremiumRated);
        System.out.println();

        // ===== UPDATE and DELETE Commands =====
        System.out.println("\n=== UPDATE and DELETE Commands ===\n");

        String updatePendingSuppliers = "UPDATE SUPPLIERS GIVEN STATUS = \"Pending\" SET STATUS = \"Active\"";
        System.out.println("Command: " + updatePendingSuppliers);
        executeCommand(database, updatePendingSuppliers);
        System.out.println();

        String updateActiveConstraintViolation = "UPDATE SUPPLIERS GIVEN STATUS = \"Active\" SET STATUS = \"Pending\"";
        System.out.println("Command: " + updateActiveConstraintViolation);
        executeCommand(database, updateActiveConstraintViolation);
        System.out.println();

        String updateMultiFieldSuppliers = "UPDATE SUPPLIERS GIVEN RATING >= 4 SET TIER = \"Gold\", SEGMENT = \"Priority\"";
        System.out.println("Command: " + updateMultiFieldSuppliers);
        executeCommand(database, updateMultiFieldSuppliers);
        System.out.println();

        String deleteLowRated = "DELETE SUPPLIERS GIVEN RATING < 3";
        System.out.println("Command: " + deleteLowRated);
        executeCommand(database, deleteLowRated);
        System.out.println();

        String fetchAfterUpdates = "FETCH SUPPLIERS ORDER BY RATING DESC";
        System.out.println("Command: " + fetchAfterUpdates);
        executeCommand(database, fetchAfterUpdates);
        System.out.println();

        // ===== TRANSACTION Commands =====
        System.out.println("\n=== TRANSACTION Commands ===\n");

        String beginTransaction = "BEGIN";
        System.out.println("Command: " + beginTransaction);
        executeCommand(database, beginTransaction);
        System.out.println();

        String bufferedSave = "SAVE SUPPLIER \"Transaction Vendor\" RATING 4 STATUS \"Pending\"";
        System.out.println("Command: " + bufferedSave);
        executeCommand(database, bufferedSave);
        System.out.println();

        String bufferedUpdate = "UPDATE SUPPLIERS GIVEN name = \"Budget Parts\" SET STATUS = \"Active\"";
        System.out.println("Command: " + bufferedUpdate);
        executeCommand(database, bufferedUpdate);
        System.out.println();

        String fetchDuringTransaction = "FETCH SUPPLIERS GIVEN name CONTAINS \"Transaction\"";
        System.out.println("Command: " + fetchDuringTransaction);
        executeCommand(database, fetchDuringTransaction);
        System.out.println();

        String rollbackTransaction = "ROLLBACK";
        System.out.println("Command: " + rollbackTransaction);
        executeCommand(database, rollbackTransaction);
        System.out.println();

        String beginTransactionCommit = "BEGIN";
        System.out.println("Command: " + beginTransactionCommit);
        executeCommand(database, beginTransactionCommit);
        System.out.println();

        String bufferedDelete = "DELETE SUPPLIERS GIVEN name = \"Budget Parts\"";
        System.out.println("Command: " + bufferedDelete);
        executeCommand(database, bufferedDelete);
        System.out.println();

        String commitTransaction = "COMMIT";
        System.out.println("Command: " + commitTransaction);
        executeCommand(database, commitTransaction);
        System.out.println();

        String fetchAfterTransaction = "FETCH SUPPLIERS ORDER BY RATING DESC";
        System.out.println("Command: " + fetchAfterTransaction);
        executeCommand(database, fetchAfterTransaction);
        System.out.println();

        // ===== NAMED QUERY Commands =====
        System.out.println("\n=== NAMED QUERY Commands ===\n");

        String defineHighRated = "DEFINE QUERY high_rated_suppliers AS FETCH SUPPLIERS GIVEN RATING >= 4 AND STATUS = \"Active\"";
        System.out.println("Command: " + defineHighRated);
        executeCommand(database, defineHighRated);
        System.out.println();

        String runHighRated = "RUN QUERY high_rated_suppliers";
        System.out.println("Command: " + runHighRated);
        executeCommand(database, runHighRated);
        System.out.println();

        String defineAffordableProducts = "DEFINE QUERY affordable_products AS FETCH PRODUCTS GIVEN PRICE <= 50";
        System.out.println("Command: " + defineAffordableProducts);
        executeCommand(database, defineAffordableProducts);
        System.out.println();

        String runAffordableProducts = "RUN QUERY affordable_products";
        System.out.println("Command: " + runAffordableProducts);
        executeCommand(database, runAffordableProducts);
        System.out.println();

        // ===== PARAMETERIZED QUERY Commands =====
        System.out.println("\n=== PARAMETERIZED QUERY Commands ===\n");

        // Define a parameterized query for high-rated suppliers with dynamic rating and status
        String defineHighRatedParam = "DEFINE QUERY high_rated AS FETCH SUPPLIERS GIVEN RATING >= :min_rating AND STATUS = :status";
        System.out.println("Command: " + defineHighRatedParam);
        executeCommand(database, defineHighRatedParam);
        System.out.println();

        // Run the parameterized query with min_rating 4 and status "Active"
        String runHighRatedParam1 = "RUN QUERY high_rated WITH min_rating 4, status \"Active\"";
        System.out.println("Command: " + runHighRatedParam1);
        executeCommand(database, runHighRatedParam1);
        System.out.println();

        // Run the same query with different parameters (min_rating 3, status "Active")
        String runHighRatedParam2 = "RUN QUERY high_rated WITH min_rating 3, status \"Active\"";
        System.out.println("Command: " + runHighRatedParam2);
        executeCommand(database, runHighRatedParam2);
        System.out.println();

        // Define a parameterized query for products with dynamic price limit
        String defineAffordableParam = "DEFINE QUERY affordable_by_price AS FETCH PRODUCTS GIVEN PRICE <= :max_price";
        System.out.println("Command: " + defineAffordableParam);
        executeCommand(database, defineAffordableParam);
        System.out.println();

        // Run with max_price 50
        String runAffordable50 = "RUN QUERY affordable_by_price WITH max_price 50";
        System.out.println("Command: " + runAffordable50);
        executeCommand(database, runAffordable50);
        System.out.println();

        // Run with max_price 100
        String runAffordable100 = "RUN QUERY affordable_by_price WITH max_price 100";
        System.out.println("Command: " + runAffordable100);
        executeCommand(database, runAffordable100);
        System.out.println();

        // Define a parameterized query with string parameter for name search
        String defineNameSearch = "DEFINE QUERY suppliers_by_name AS FETCH SUPPLIERS GIVEN name CONTAINS :search_term";
        System.out.println("Command: " + defineNameSearch);
        executeCommand(database, defineNameSearch);
        System.out.println();

        // Run with different search terms
        String runSearchTech = "RUN QUERY suppliers_by_name WITH search_term \"Tech\"";
        System.out.println("Command: " + runSearchTech);
        executeCommand(database, runSearchTech);
        System.out.println();

        String runSearchCorp = "RUN QUERY suppliers_by_name WITH search_term \"Corp\"";
        System.out.println("Command: " + runSearchCorp);
        executeCommand(database, runSearchCorp);
        System.out.println();

        // ===== PARAMETER VALIDATION Error Cases =====
        System.out.println("\n=== PARAMETER VALIDATION Error Cases ===\n");

        // Error: Missing required parameter
        String runMissingParam = "RUN QUERY high_rated WITH min_rating 4";
        System.out.println("Command: " + runMissingParam);
        System.out.println("(Expected error: missing 'status' parameter)");
        executeCommand(database, runMissingParam);
        System.out.println();

        // Error: Unknown parameter
        String runUnknownParam = "RUN QUERY high_rated WITH min_rating 4, status \"Active\", extra_param 123";
        System.out.println("Command: " + runUnknownParam);
        System.out.println("(Expected error: unknown 'extra_param' parameter)");
        executeCommand(database, runUnknownParam);
        System.out.println();

        // Error: Missing multiple parameters
        String runNoParams = "RUN QUERY high_rated";
        System.out.println("Command: " + runNoParams);
        System.out.println("(Expected error: missing 'min_rating' and 'status' parameters)");
        executeCommand(database, runNoParams);
        System.out.println();

        // ===== LIST QUERIES Command =====
        System.out.println("\n=== LIST QUERIES Command ===\n");

        // List all defined queries and their parameters
        String listQueries = "LIST QUERIES";
        System.out.println("Command: " + listQueries);
        executeCommand(database, listQueries);
        System.out.println();

        // ===== DROP QUERY Command =====
        System.out.println("\n=== DROP QUERY Command ===\n");

        // Drop a query
        String dropQuery = "DROP QUERY suppliers_by_name";
        System.out.println("Command: " + dropQuery);
        executeCommand(database, dropQuery);
        System.out.println();

        // List queries again to verify removal
        System.out.println("Command: " + listQueries);
        executeCommand(database, listQueries);
        System.out.println();

        // Try to drop a non-existent query (should error)
        String dropNonExistent = "DROP QUERY non_existent_query";
        System.out.println("Command: " + dropNonExistent);
        System.out.println("(Expected error: query not defined)");
        executeCommand(database, dropNonExistent);
        System.out.println();

        // ===== QUERY HELP Command =====
        System.out.println("\n=== QUERY HELP Command ===\n");

        // Display help for named queries
        String queryHelp = "QUERY HELP";
        System.out.println("Command: " + queryHelp);
        executeCommand(database, queryHelp);
        System.out.println();

        // ===== BACKUP and RESTORE Commands =====
        System.out.println("\n=== BACKUP and RESTORE Commands ===\n");

        // Backup the database
        String backupCommand = "BACKUP TO \"backup.db\"";
        System.out.println("Command: " + backupCommand);
        executeCommand(database, backupCommand);
        System.out.println();

        // Clear the database
        System.out.println("Clearing database...");
        database.clear();
        System.out.println("Database tables: " + database.getTableNames());
        System.out.println();

        // Restore the database
        String restoreCommand = "RESTORE FROM \"backup.db\"";
        System.out.println("Command: " + restoreCommand);
        executeCommand(database, restoreCommand);
        System.out.println();

        // Fetch all suppliers to verify restore
        System.out.println("Verifying restore...");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Show database statistics
        System.out.println("\n=== Database Statistics ===\n");
        String statsCommand = "STATS";
        System.out.println("Command: " + statsCommand);
        executeCommand(database, statsCommand);
        System.out.println();

        // ===== MIN and MAX Aggregate Commands =====
        System.out.println("\n=== MIN and MAX Aggregate Commands ===\n");

        String minRating = "MIN SUPPLIERS FIELD RATING";
        System.out.println("Command: " + minRating);
        executeCommand(database, minRating);
        System.out.println();

        String maxRatingActive = "MAX SUPPLIERS GIVEN STATUS = \"Active\" FIELD RATING";
        System.out.println("Command: " + maxRatingActive);
        executeCommand(database, maxRatingActive);
        System.out.println();

        String minPriceProducts = "MIN PRODUCTS FIELD PRICE";
        System.out.println("Command: " + minPriceProducts);
        executeCommand(database, minPriceProducts);
        System.out.println();

        String maxPriceAffordable = "MAX PRODUCTS GIVEN PRICE < 50 FIELD PRICE";
        System.out.println("Command: " + maxPriceAffordable);
        executeCommand(database, maxPriceAffordable);
        System.out.println();

        // Error case: non-numeric field
        String minNameError = "MIN SUPPLIERS FIELD name";
        System.out.println("Command: " + minNameError);
        executeCommand(database, minNameError);
        System.out.println();

        // ===== AVG and SUM Aggregate Commands =====
        System.out.println("\n=== AVG and SUM Aggregate Commands ===\n");

        String avgRating = "AVG SUPPLIERS FIELD RATING";
        System.out.println("Command: " + avgRating);
        executeCommand(database, avgRating);
        System.out.println();

        String sumStock = "SUM PRODUCTS FIELD STOCK";
        System.out.println("Command: " + sumStock);
        executeCommand(database, sumStock);
        System.out.println();

        String avgRatingActive = "AVG SUPPLIERS GIVEN STATUS = \"Active\" FIELD RATING";
        System.out.println("Command: " + avgRatingActive);
        executeCommand(database, avgRatingActive);
        System.out.println();

        String sumStockAffordable = "SUM PRODUCTS GIVEN PRICE < 50 FIELD STOCK";
        System.out.println("Command: " + sumStockAffordable);
        executeCommand(database, sumStockAffordable);
        System.out.println();

        // Error case: non-numeric field for AVG
        String avgNameError = "AVG SUPPLIERS FIELD name";
        System.out.println("Command: " + avgNameError);
        executeCommand(database, avgNameError);
        System.out.println();

        // Error case: non-numeric field for SUM
        String sumNameError = "SUM SUPPLIERS FIELD name";
        System.out.println("Command: " + sumNameError);
        executeCommand(database, sumNameError);
        System.out.println();

        // ===== INDEX Commands =====
        System.out.println("\n=== INDEX Commands ===\n");

        String createIndexRating = "CREATE INDEX ON SUPPLIERS RATING";
        System.out.println("Command: " + createIndexRating);
        executeCommand(database, createIndexRating);
        System.out.println();

        String createIndexPrice = "CREATE INDEX ON PRODUCTS PRICE";
        System.out.println("Command: " + createIndexPrice);
        executeCommand(database, createIndexPrice);
        System.out.println();

        String listIndexes = "LIST INDEXES";
        System.out.println("Command: " + listIndexes);
        executeCommand(database, listIndexes);
        System.out.println();

        // Fetch using index (simple equality on indexed field)
        String fetchByRating = "FETCH SUPPLIERS GIVEN RATING = 5";
        System.out.println("Command: " + fetchByRating);
        executeCommand(database, fetchByRating);
        System.out.println();

        String countByPrice = "COUNT PRODUCTS GIVEN PRICE = 99.99";
        System.out.println("Command: " + countByPrice);
        executeCommand(database, countByPrice);
        System.out.println();

        String avgWithIndex = "AVG SUPPLIERS GIVEN RATING = 5 FIELD RATING";
        System.out.println("Command: " + avgWithIndex);
        executeCommand(database, avgWithIndex);
        System.out.println();

        // ===== HISTORY Commands =====
        System.out.println("\n=== HISTORY Commands ===\n");

        String historyDefault = "HISTORY";
        System.out.println("Command: " + historyDefault);
        executeCommand(database, historyDefault);
        System.out.println();

        String historyCount = "HISTORY 5";
        System.out.println("Command: " + historyCount);
        executeCommand(database, historyCount);
        System.out.println();

        String historySuppliers = "HISTORY SUPPLIERS 5";
        System.out.println("Command: " + historySuppliers);
        executeCommand(database, historySuppliers);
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

                // Print grouped counts if present
                if (!result.getGroupedCounts().isEmpty()) {
                    result.getGroupedCounts().forEach((key, count) -> {
                        System.out.println("  " + key + ": " + count);
                    });
                }
            } else {
                System.out.println("Error: " + result.getMessage());
            }
        } catch (Exception e) {
            System.out.println("Exception: " + e.getMessage());
        }
    }
}
