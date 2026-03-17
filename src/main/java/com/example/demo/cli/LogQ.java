package com.example.demo.cli;


import com.example.demo.engine.PipelineEngine;
import com.example.demo.parser.Command;
import com.example.demo.parser.DslParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;

/**
 * LogQ - A custom metrics explorer tool with pipeline DSL.
 *
 * Usage:
 *   Single line mode: logq 'FROM file | FILTER expr | FIELDS f1,f2'
 *   Interactive mode: logq (then enter multi-line queries)
 */
public class LogQ {

    private static final String VERSION = "1.0.0";
    private static final DslParser parser = new DslParser();

    public static void main(String[] args) {
        if (args.length == 0) {
            runInteractiveMode();
        } else if (args.length == 1) {
            String arg = args[0];
            if (arg.equals("-h") || arg.equals("--help")) {
                printHelp();
            } else if (arg.equals("-v") || arg.equals("--version")) {
                printVersion();
            } else {
                runSingleLineQuery(arg);
            }
        } else {
            System.err.println("Error: Too many arguments");
            printHelp();
            System.exit(1);
        }
    }

    private static void runSingleLineQuery(String query) {
        try {
            List<Command> commands = parser.parse(query);
            PipelineEngine engine = new PipelineEngine();
            engine.configure(commands);
            engine.execute(System.out);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void runInteractiveMode() {
        System.out.println("LogQ v" + VERSION + " - Interactive Mode");
        System.out.println("Type your query (END on a new line to execute, or 'quit' to exit)");
        System.out.println();

        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));

        while (true) {
            System.out.print("> ");
            System.out.flush();

            StringBuilder queryBuilder = new StringBuilder();
            String line;

            try {
                while ((line = reader.readLine()) != null) {
                    if (line.trim().equalsIgnoreCase("quit") || line.trim().equalsIgnoreCase("exit")) {
                        System.out.println("Goodbye!");
                        return;
                    }

                    if (line.trim().equalsIgnoreCase("END")) {
                        break;
                    }

                    if (line.trim().equalsIgnoreCase("help")) {
                        printHelp();
                        System.out.print("> ");
                        System.out.flush();
                        continue;
                    }

                    queryBuilder.append(line).append(" ");
                    System.out.print("  ");
                    System.out.flush();
                }

                if (line == null) {
                    // EOF reached
                    break;
                }

                String query = queryBuilder.toString().trim();
                if (query.isEmpty()) {
                    continue;
                }

                try {
                    List<Command> commands = parser.parse(query);
                    PipelineEngine engine = new PipelineEngine();
                    engine.configure(commands);
                    engine.execute(System.out);
                } catch (Exception e) {
                    System.err.println("Error: " + e.getMessage());
                }

            } catch (IOException e) {
                System.err.println("Error reading input: " + e.getMessage());
                break;
            }
        }
    }

    private static void printHelp() {
        System.out.println("LogQ - A custom metrics explorer tool with pipeline DSL");
        System.out.println();
        System.out.println("Usage:");
        System.out.println("  logq 'FROM <file> [| FILTER <expr>] [| FIELDS <f1,f2,...>]'");
        System.out.println("  logq                           Run in interactive mode");
        System.out.println("  logq -h, --help                Show this help");
        System.out.println("  logq -v, --version             Show version");
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  FROM <file>                    Specify the source JSONL file");
        System.out.println("  FILTER <expression>            Filter records by expression");
        System.out.println("  FIELDS <field1,field2,...>     Select specific fields to output");
        System.out.println("  COUNT                          Count matching records (outputs number only)");
        System.out.println("  SORT <field> [ASC|DESC]        Sort records by field (default ASC)");
        System.out.println("  LIMIT <n>                      Limit output to n records");
        System.out.println("  DISTINCT <field1,field2,...>   Remove duplicate records based on fields");
        System.out.println();
        System.out.println("Filter Expressions:");
        System.out.println("  field = 'value'                Equal");
        System.out.println("  field != 'value'               Not equal");
        System.out.println("  field < 100                    Less than");
        System.out.println("  field > 100                    Greater than");
        System.out.println("  field <= 100                   Less than or equal");
        System.out.println("  field >= 100                   Greater than or equal");
        System.out.println("  field LIKE 'pattern'           Pattern match (% = wildcard)");
        System.out.println("  expr1 AND expr2                Logical AND");
        System.out.println("  expr1 OR expr2                 Logical OR");
        System.out.println("  NOT expr                       Logical NOT");
        System.out.println("  ( expr )                       Grouping");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  logq 'FROM logs.jsonl | FILTER level = \"ERROR\" | FIELDS ts,level,message'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER level = \"ERROR\" AND service = \"auth\"'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER duration_ms > 1000 | FIELDS ts,duration_ms'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER (level = \"ERROR\" OR level = \"WARN\") AND service = \"api\"'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER message LIKE \"%error%\" OR message LIKE \"%failed%\"'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER level = \"ERROR\" | COUNT'");
        System.out.println("  logq 'FROM logs.jsonl | SORT ts DESC | LIMIT 5 | FIELDS ts,level,message'");
        System.out.println("  logq 'FROM logs.jsonl | FILTER service = \"auth\" | SORT duration_ms DESC | LIMIT 3'");
        System.out.println("  logq 'FROM logs.jsonl | DISTINCT service | FIELDS service'");
        System.out.println();
        System.out.println("Interactive Mode:");
        System.out.println("  Type your query across multiple lines");
        System.out.println("  Type END on a new line to execute");
        System.out.println("  Type 'quit' or 'exit' to exit");
        System.out.println("  Type 'help' for help");
    }

    private static void printVersion() {
        System.out.println("LogQ version " + VERSION);
    }
}
