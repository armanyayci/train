package com.example.demo;


import com.example.demo.lexer.Lexer;
import com.example.demo.lexer.Token;
import com.example.demo.model.Record;
import com.example.demo.parser.ParseResult;
import com.example.demo.parser.Parser;
import com.example.demo.storage.Database;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;

/**
 * Read-Eval-Print Loop (REPL) for the custom database.
 * Provides an interactive command-line interface for executing database commands.
 */
public class Repl {
    private static final String PROMPT = "> ";
    private static final String BANNER = """
            
            +-----------------------------------------------------------+
            |               Custom Database v1.0                        |
            |     A custom database with proprietary syntax             |
            +-----------------------------------------------------------+
            
            Supported Commands:
              SAVE <entity> "name" FIELD value ...   - Insert a record
              FETCH <entities> [GIVEN field op val]  - Query records
              COUNT <entities> [GIVEN field op val]  - Count records
              DISTINCT <entities> [GIVEN ...] BY <field>        - Unique field values
              CONSTRAINT <entity> <conditions>       - Register constraints
              MIN <entities> [GIVEN field op val] FIELD <field> - Find minimum value
              MAX <entities> [GIVEN field op val] FIELD <field> - Find maximum value
              HISTORY [count] | HISTORY <entities> <count>      - Show command history
              DEFINE QUERY <name> AS <command>       - Define a named query
              RUN QUERY <name>                       - Run a named query
              BEGIN                                  - Start a transaction
              COMMIT                                 - Commit current transaction
              ROLLBACK                               - Rollback current transaction
              STATS                                  - Show database statistics
              EXIT                                   - Exit the database
            
            Examples:
              SAVE SUPPLIER "Acme Corp" RATING 5
              CONSTRAINT SUPPLIER RATING >= 3 AND STATUS = "Active"
              MIN SUPPLIERS FIELD RATING
              HISTORY 10
              FETCH SUPPLIERS GIVEN RATING > 4
              FETCH SUPPLIERS
            
            Type EXIT to quit.
            """;

    private final Database database;
    private final BufferedReader reader;
    private volatile boolean running = true;

    /**
     * Creates a new REPL instance.
     *
     * @param database the database to operate on
     */
    public Repl(Database database) {
        this.database = database;
        this.reader = new BufferedReader(new InputStreamReader(System.in));
    }

    /**
     * Starts the REPL main loop.
     */
    public void start() {
        System.out.println(BANNER);

        while (running) {
            try {
                // Print prompt
                System.out.print(PROMPT);
                System.out.flush();

                // Read input
                String input = reader.readLine();

                // Handle EOF or null (Ctrl+D)
                if (input == null) {
                    System.out.println("\nGoodbye!");
                    break;
                }

                // Skip empty lines
                input = input.trim();
                if (input.isEmpty()) {
                    continue;
                }

                // Check for EXIT command
                if (isExitCommand(input)) {
                    shutdown();
                    break;
                }

                // Process the command
                processCommand(input);

            } catch (IOException e) {
                System.err.println("Error reading input: " + e.getMessage());
            }
        }
    }

    /**
     * Checks if the input is an EXIT command.
     *
     * @param input the user input
     * @return true if it's an EXIT command
     */
    private boolean isExitCommand(String input) {
        String upper = input.toUpperCase().trim();
        return upper.equals("EXIT") || upper.equals("QUIT") || upper.equals("Q");
    }

    /**
     * Processes a single command.
     *
     * @param input the command string
     */
    private void processCommand(String input) {
        try {
            // Tokenize
            Lexer lexer = new Lexer(input);
            List<Token> tokens = lexer.tokenize();

            // Parse and execute
            Parser parser = new Parser(tokens, database);
            ParseResult result = parser.parse();

            // Print result
            printResult(result);

        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    /**
     * Prints the result of a command execution.
     *
     * @param result the parse result
     */
    private void printResult(ParseResult result) {
        if (result.isSuccess()) {
            System.out.println("[OK] " + result.getMessage());

            // Print single record if present
            if (result.getRecord() != null) {
                printRecord(result.getRecord());
            }

            // Print multiple records if present
            if (!result.getRecords().isEmpty()) {
                for (Record record : result.getRecords()) {
                    printRecord(record);
                }
            }

            // Print grouped counts if present
            if (!result.getGroupedCounts().isEmpty()) {
                result.getGroupedCounts().forEach((key, count) -> {
                    System.out.println("  " + key + ": " + count);
                });
            }
        } else {
            System.out.println("[ERR] " + result.getMessage());
        }
    }

    /**
     * Prints a single record in a formatted way.
     *
     * @param record the record to print
     */
    private void printRecord(Record record) {
        StringBuilder sb = new StringBuilder();
        sb.append("  [").append(record.getId().substring(0, 8)).append("] ");

        // Print fields
        var fields = record.getFields();
        boolean first = true;
        for (var entry : fields.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(entry.getKey()).append("=");

            Object value = entry.getValue();
            if (value instanceof String) {
                sb.append("\"").append(value).append("\"");
            } else {
                sb.append(value);
            }
            first = false;
        }

        System.out.println(sb);
    }

    /**
     * Shuts down the REPL gracefully.
     */
    public void shutdown() {
        running = false;
        System.out.println("\nShutting down database...");
        // Stop auto-backup scheduler
        database.stopAutoBackup();
        System.out.println("Goodbye!");
    }

    /**
     * Main entry point for the REPL.
     *
     * @param args command-line arguments (optional database name)
     */
    public static void main(String[] args) {
        String dbName = args.length > 0 ? args[0] : "CustomDB";
        Database database = new Database(dbName);

        // Start automatic backup (every 30 seconds, deletes files older than 30 minutes)
        database.startAutoBackup();

        Repl repl = new Repl(database);
        repl.start();
    }
}

