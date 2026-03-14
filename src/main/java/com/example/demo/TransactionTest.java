package com.example.demo;


import com.example.demo.lexer.Lexer;
import com.example.demo.lexer.Token;
import com.example.demo.parser.ParseResult;
import com.example.demo.parser.Parser;
import com.example.demo.storage.Database;

import java.util.List;

/**
 * Test class for the transaction mechanism.
 */
public class TransactionTest {
    public static void main(String[] args) {
        System.out.println("=== Transaction Mechanism Test ===\n");

        Database database = new Database("TestDB");

        // Test 1: SAVE outside transaction (should work immediately)
        System.out.println("Test 1: SAVE outside transaction");
        executeCommand(database, "SAVE SUPPLIER \"TestCorp\" RATING 5");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 2: BEGIN transaction
        System.out.println("Test 2: BEGIN transaction");
        executeCommand(database, "BEGIN");
        System.out.println("Transaction active: " + database.isTransactionActive());
        System.out.println();

        // Test 3: SAVE during transaction (should be buffered)
        System.out.println("Test 3: SAVE during transaction (buffered)");
        executeCommand(database, "SAVE SUPPLIER \"Buffered Corp\" RATING 4");
        System.out.println("Records after buffered SAVE:");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 4: UPDATE during transaction (should be buffered)
        System.out.println("Test 4: UPDATE during transaction (buffered)");
        executeCommand(database, "UPDATE SUPPLIERS GIVEN name = \"TestCorp\" SET RATING = 3");
        System.out.println("Records after buffered UPDATE:");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 5: COMMIT transaction
        System.out.println("Test 5: COMMIT transaction");
        executeCommand(database, "COMMIT");
        System.out.println("Transaction active: " + database.isTransactionActive());
        System.out.println("Records after COMMIT:");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 6: ROLLBACK test
        System.out.println("Test 6: ROLLBACK test");
        executeCommand(database, "BEGIN");
        executeCommand(database, "SAVE SUPPLIER \"Rollback Corp\" RATING 2");
        executeCommand(database, "UPDATE SUPPLIERS GIVEN name = \"TestCorp\" SET STATUS = \"Inactive\"");
        System.out.println("Records before ROLLBACK:");
        executeCommand(database, "COUNT SUPPLIERS");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        System.out.println("Rolling back...");
        executeCommand(database, "ROLLBACK");
        System.out.println("Transaction active: " + database.isTransactionActive());
        System.out.println("Records after ROLLBACK:");
        executeCommand(database, "COUNT SUPPLIERS");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 7: DELETE during transaction
        System.out.println("Test 7: DELETE during transaction (buffered)");
        executeCommand(database, "BEGIN");
        executeCommand(database, "DELETE SUPPLIERS GIVEN name = \"TestCorp\"");
        System.out.println("Records after buffered DELETE (should still show TestCorp):");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        System.out.println("Rolling back DELETE...");
        executeCommand(database, "ROLLBACK");
        System.out.println("Records after ROLLBACK:");
        executeCommand(database, "FETCH SUPPLIERS");
        System.out.println();

        // Test 8: Nested transaction error
        System.out.println("Test 8: Nested transaction error");
        executeCommand(database, "BEGIN");
        executeCommand(database, "BEGIN");  // Should fail
        executeCommand(database, "ROLLBACK");
        System.out.println();

        // Test 9: COMMIT without transaction
        System.out.println("Test 9: COMMIT without transaction");
        executeCommand(database, "COMMIT");  // Should fail
        System.out.println();

        // Test 10: ROLLBACK without transaction
        System.out.println("Test 10: ROLLBACK without transaction");
        executeCommand(database, "ROLLBACK");  // Should fail
        System.out.println();

        // Test 11: Multiple operations in one transaction
        System.out.println("Test 11: Multiple operations in one transaction");
        executeCommand(database, "BEGIN");
        executeCommand(database, "SAVE SUPPLIER \"Multi1\" RATING 5");
        executeCommand(database, "SAVE SUPPLIER \"Multi2\" RATING 4");
        executeCommand(database, "UPDATE SUPPLIERS GIVEN name = \"Multi1\" SET STATUS = \"Active\"");
        executeCommand(database, "COMMIT");
        System.out.println("Final records:");
        executeCommand(database, "FETCH SUPPLIERS");

        System.out.println("\n=== All Tests Completed ===");
    }

    private static void executeCommand(Database database, String command) {
        System.out.println("  > " + command);
        try {
            Lexer lexer = new Lexer(command);
            List<Token> tokens = lexer.tokenize();
            Parser parser = new Parser(tokens, database);
            ParseResult result = parser.parse();

            if (result.isSuccess()) {
                System.out.println("  [OK] " + result.getMessage());
            } else {
                System.out.println("  [ERR] " + result.getMessage());
            }
        } catch (Exception e) {
            System.out.println("  [EX] " + e.getMessage());
        }
    }
}
