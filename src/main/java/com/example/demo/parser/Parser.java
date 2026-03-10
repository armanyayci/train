package com.example.demo.parser;


import com.example.demo.lexer.Token;
import com.example.demo.lexer.TokenType;
import com.example.demo.model.Record;
import com.example.demo.storage.Database;
import com.example.demo.storage.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Parser for the custom database syntax.
 * Takes a list of tokens from the Lexer and executes the corresponding database operations.
 *
 * Currently supported commands:
 * - SAVE: SAVE <entity_type> "name" FIELD_NAME value ...
 * - FETCH: FETCH <entity_type_plural> [GIVEN <field> <operator> <value>]
 *
 * Examples:
 * - SAVE SUPPLIER "TechCorp" RATING 5
 * - FETCH SUPPLIERS GIVEN RATING > 4
 */
public class Parser {
    private final Database database;
    private final List<Token> tokens;
    private int current = 0;

    /**
     * Creates a new parser with the given tokens and database.
     *
     * @param tokens the list of tokens to parse
     * @param database the database to operate on
     */
    public Parser(List<Token> tokens, Database database) {
        this.tokens = Objects.requireNonNull(tokens, "Tokens cannot be null");
        this.database = Objects.requireNonNull(database, "Database cannot be null");
    }

    /**
     * Parses and executes all commands in the token list.
     *
     * @return a ParseResult containing the result of the operation
     */
    public ParseResult parse() {
        if (tokens.isEmpty()) {
            return ParseResult.error("No tokens to parse");
        }

        Token firstToken = peek();

        if (firstToken.getType() == TokenType.EOF) {
            return ParseResult.error("Empty command");
        }

        if (!firstToken.getType().isCommand()) {
            return ParseResult.error("Expected a command (SAVE, FETCH, DELETE, UPDATE) but got: " +
                    firstToken.getType() + " at position " + firstToken.getPosition());
        }

        switch (firstToken.getType()) {
            case SAVE:
                return parseSave();
            case FETCH:
                return parseFetch();
            case BACKUP:
                return parseBackup();
            case RESTORE:
                return parseRestore();
            case DELETE:
                return ParseResult.error("DELETE command not yet implemented");
            case UPDATE:
                return ParseResult.error("UPDATE command not yet implemented");
            default:
                return ParseResult.error("Unknown command: " + firstToken.getType());
        }
    }

    /**
     * Parses a BACKUP TO command.
     * Syntax: BACKUP TO "filename"
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseBackup() {
        consume(TokenType.BACKUP, "Expected BACKUP keyword");
        consume(TokenType.TO, "Expected TO keyword after BACKUP");
        Token fileNameToken = consume(TokenType.STRING, "Expected backup filename as a string literal");
        String fileName = (String) fileNameToken.getLiteral();

        try {
            database.backup(fileName);
            return ParseResult.success("Database successfully backed up to " + fileName);
        } catch (Exception e) {
            return ParseResult.error("Failed to backup database: " + e.getMessage());
        }
    }

    /**
     * Parses a RESTORE FROM command.
     * Syntax: RESTORE FROM "filename"
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseRestore() {
        consume(TokenType.RESTORE, "Expected RESTORE keyword");
        consume(TokenType.FROM, "Expected FROM keyword after RESTORE");
        Token fileNameToken = consume(TokenType.STRING, "Expected backup filename as a string literal");
        String fileName = (String) fileNameToken.getLiteral();

        try {
            database.restore(fileName);
            return ParseResult.success("Database successfully restored from " + fileName);
        } catch (Exception e) {
            return ParseResult.error("Failed to restore database: " + e.getMessage());
        }
    }

    /**
     * Parses a SAVE command.
     * Syntax: SAVE <entity_type> "name" FIELD_NAME value ...
     *
     * Example: SAVE SUPPLIER "TechCorp" RATING 5
     *
     * @return a ParseResult containing the inserted record
     */
    private ParseResult parseSave() {
        // Consume SAVE token
        consume(TokenType.SAVE, "Expected SAVE keyword");

        // Get entity type (e.g., SUPPLIER, PRODUCT)
        Token entityTypeToken = consumeEntityType("Expected entity type after SAVE");
        String tableName = entityTypeToken.getLexeme();

        // Get the name (string literal)
        Token nameToken = consume(TokenType.STRING, "Expected entity name as a string literal");
        String entityName = (String) nameToken.getLiteral();

        // Build the record with the name field
        Record.RecordBuilder recordBuilder = Record.builder()
                .field("name", entityName);

        // Parse field-value pairs
        while (!isAtEnd() && !check(TokenType.EOF)) {
            // Expect: FIELD_NAME value
            if (check(TokenType.IDENTIFIER)) {
                Token fieldNameToken = consume(TokenType.IDENTIFIER, "Expected field name");
                String fieldName = fieldNameToken.getLexeme();

                // Get the value (can be STRING, INTEGER, or DECIMAL)
                Token valueToken = consumeValue("Expected value after field name '" + fieldName + "'");
                Object value = valueToken.getLiteral();

                recordBuilder.field(fieldName, value);
            } else {
                // Unexpected token
                Token unexpected = peek();
                return ParseResult.error("Unexpected token '" + unexpected.getLexeme() +
                        "' at position " + unexpected.getPosition());
            }
        }

        // Build the record
        Record record = recordBuilder.build();

        // Get or create the table and insert the record
        Table table = database.getOrCreateTable(tableName);
        Record previous = table.insert(record);

        if (previous != null) {
            return ParseResult.success("Updated existing record in " + tableName + ": " + record.getId(), record);
        } else {
            return ParseResult.success("Inserted new record into " + tableName + ": " + record.getId(), record);
        }
    }

    /**
     * Parses a FETCH command.
     * Syntax: FETCH <entity_type_plural> [GIVEN <conditions>]
     *
     * Examples:
     * - FETCH SUPPLIERS
     * - FETCH SUPPLIERS GIVEN RATING > 4
     * - FETCH PRODUCTS GIVEN PRICE <= 99.99
     * - FETCH SUPPLIERS GIVEN RATING > 4 AND STATUS = "Active"
     * - FETCH SUPPLIERS GIVEN STATUS = "Active" OR STATUS = "Pending"
     *
     * @return a ParseResult containing the fetched records
     */
    private ParseResult parseFetch() {
        // Consume FETCH token
        consume(TokenType.FETCH, "Expected FETCH keyword");

        // Get entity type (plural form, e.g., SUPPLIERS, PRODUCTS)
        Token entityTypeToken = consumeEntityType("Expected entity type after FETCH");
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        // Check if table exists
        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        List<Record> results;

        // Check for GIVEN clause
        if (check(TokenType.GIVEN)) {
            advance(); // consume GIVEN

            // Parse conditions with AND/OR support
            List<List<Condition>> orGroups = parseConditions();

            // Build combined predicate from all conditions (AND/OR logic)
            Predicate<Record> predicate = buildOrPredicate(orGroups);

            // Execute query with predicate
            results = table.find(predicate);
        } else {
            // No condition - fetch all records
            results = table.findAll();
        }

        return ParseResult.success("Found " + results.size() + " record(s) in " + tableName, results);
    }

    /**
     * Parses conditions with AND/OR support.
     * Syntax: <and_condition> [OR <and_condition> ...]
     * where <and_condition> is: <condition> [AND <condition> ...]
     *
     * AND has higher precedence than OR.
     *
     * @return the list of AND-groups (each group is a list of conditions that are ANDed together)
     */
    private List<List<Condition>> parseConditions() {
        List<List<Condition>> orGroups = new ArrayList<>();

        // Parse the first AND-group
        orGroups.add(parseAndGroup());

        // Parse additional AND-groups separated by OR
        while (check(TokenType.OR)) {
            advance(); // consume OR
            orGroups.add(parseAndGroup());
        }

        return orGroups;
    }

    /**
     * Parses a group of conditions separated by AND.
     * Syntax: <condition> [AND <condition> ...]
     *
     * @return the list of conditions that are ANDed together
     */
    private List<Condition> parseAndGroup() {
        List<Condition> conditions = new ArrayList<>();

        // Parse the first condition
        conditions.add(parseCondition());

        // Parse additional conditions separated by AND
        while (check(TokenType.AND)) {
            advance(); // consume AND
            conditions.add(parseCondition());
        }

        return conditions;
    }

    /**
     * Parses a condition: <field> <operator> <value>
     *
     * @return the parsed Condition
     */
    private Condition parseCondition() {
        // Get field name
        Token fieldToken;
        if (check(TokenType.IDENTIFIER)) {
            fieldToken = advance();
        } else {
            Token current = peek();
            throw new ParserException("Expected field name in condition",
                    current.getPosition(), current.getLine());
        }
        String fieldName = fieldToken.getLexeme();

        // Get operator
        Token operatorToken = consumeOperator("Expected comparison operator");
        TokenType operator = operatorToken.getType();

        // Get value
        Token valueToken = consumeValue("Expected value in condition");
        Object value = valueToken.getLiteral();

        return new Condition(fieldName, operator, value);
    }

    /**
     * Consumes a comparison operator token.
     *
     * @param message the error message if the token is not an operator
     * @return the operator token
     */
    private Token consumeOperator(String message) {
        Token token = peek();

        if (token.getType().isOperator()) {
            advance();
            return token;
        }

        throw new ParserException(message + ", got " + token.getType() +
                " at position " + token.getPosition(), token.getPosition(), token.getLine());
    }

    /**
     * Builds a combined predicate from OR groups using AND/OR logic.
     * Each group is ANDed together, and groups are ORed together.
     *
     * @param orGroups the list of AND-groups to combine
     * @return a Predicate for filtering records
     */
    private Predicate<Record> buildOrPredicate(List<List<Condition>> orGroups) {
        Predicate<Record> combined = record -> false; // Start with false for OR logic

        for (List<Condition> andGroup : orGroups) {
            Predicate<Record> andPredicate = buildAndPredicate(andGroup);
            combined = combined.or(andPredicate); // Combine groups with OR logic
        }

        return combined;
    }

    /**
     * Builds a combined predicate from multiple conditions using AND logic.
     * All conditions must be true for a record to match.
     *
     * @param conditions the list of conditions to combine
     * @return a Predicate for filtering records
     */
    private Predicate<Record> buildAndPredicate(List<Condition> conditions) {
        Predicate<Record> combined = record -> true; // Start with identity (always true)

        for (Condition condition : conditions) {
            Predicate<Record> conditionPredicate = buildPredicate(condition);
            combined = combined.and(conditionPredicate); // Combine with AND logic
        }

        return combined;
    }

    /**
     * Builds a predicate from a condition for filtering records.
     *
     * @param condition the condition to build from
     * @return a Predicate for filtering records
     */
    @SuppressWarnings("unchecked")
    private Predicate<Record> buildPredicate(Condition condition) {
        return record -> {
            Object fieldValue = record.getField(condition.fieldName);
            if (fieldValue == null) {
                return false;
            }

            // For string specific operators
            if (condition.operator == TokenType.CONTAINS || condition.operator == TokenType.STARTS_WITH) {
                if (fieldValue instanceof String && condition.value instanceof String) {
                    String fieldStr = (String) fieldValue;
                    String valueStr = (String) condition.value;

                    return switch (condition.operator) {
                        case CONTAINS -> fieldStr.contains(valueStr);
                        case STARTS_WITH -> fieldStr.startsWith(valueStr);
                        default -> false;
                    };
                }
                return false;
            }

            // For numeric comparisons, both values must be comparable
            if (fieldValue instanceof Comparable && condition.value instanceof Comparable) {
                try {
                    int comparison;
                    if (fieldValue instanceof Number && condition.value instanceof Number) {
                        // Handle numeric comparison
                        comparison = compareNumbers((Number) fieldValue, (Number) condition.value);
                    } else {
                        comparison = ((Comparable<Object>) fieldValue).compareTo(condition.value);
                    }

                    return switch (condition.operator) {
                        case EQUALS -> comparison == 0;
                        case NOT_EQUAL -> comparison != 0;
                        case GREATER_THAN -> comparison > 0;
                        case GREATER_THAN_OR_EQUAL -> comparison >= 0;
                        case LESS_THAN -> comparison < 0;
                        case LESS_THAN_OR_EQUAL -> comparison <= 0;
                        default -> false;
                    };
                } catch (ClassCastException e) {
                    return false;
                }
            }

            // For equality comparison on non-comparable types
            if (condition.operator == TokenType.EQUALS) {
                return Objects.equals(fieldValue, condition.value);
            }

            return false;
        };
    }

    /**
     * Compares two numbers, handling different numeric types.
     *
     * @param a the first number
     * @param b the second number
     * @return the comparison result
     */
    private int compareNumbers(Number a, Number b) {
        double aDouble = a.doubleValue();
        double bDouble = b.doubleValue();
        return Double.compare(aDouble, bDouble);
    }

    /**
     * Converts a plural table name to singular form.
     * This is a simple implementation that handles common cases.
     *
     * @param pluralName the plural form
     * @return the singular form
     */
    private String singularizeTableName(String pluralName) {
        if (pluralName == null || pluralName.isEmpty()) {
            return pluralName;
        }

        String upper = pluralName.toUpperCase();

        // Handle known plural forms
        switch (upper) {
            case "SUPPLIERS":
                return "SUPPLIER";
            case "PRODUCTS":
                return "PRODUCT";
            case "CUSTOMERS":
                return "CUSTOMER";
            case "ORDERS":
                return "ORDER";
            default:
                // Simple heuristic: remove trailing 'S' if present
                if (upper.endsWith("S") && upper.length() > 1) {
                    return pluralName.substring(0, pluralName.length() - 1);
                }
                return pluralName;
        }
    }

    /**
     * Consumes an entity type token (SUPPLIER, PRODUCT, CUSTOMER, ORDER, etc.).
     *
     * @param message the error message if the token is not an entity type
     * @return the entity type token
     */
    private Token consumeEntityType(String message) {
        Token token = peek();

        // Check if it's a known entity type
        switch (token.getType()) {
            case SUPPLIER:
            case SUPPLIERS:
            case PRODUCT:
            case PRODUCTS:
            case CUSTOMER:
            case CUSTOMERS:
            case ORDER:
            case ORDERS:
                advance();
                return token;
            default:
                // Also accept identifiers as custom entity types
                if (token.getType() == TokenType.IDENTIFIER) {
                    advance();
                    return token;
                }
                throw new ParserException(message, token.getPosition(), token.getLine());
        }
    }

    /**
     * Consumes a value token (STRING, INTEGER, or DECIMAL).
     *
     * @param message the error message if the token is not a value
     * @return the value token
     */
    private Token consumeValue(String message) {
        Token token = peek();

        if (token.getType() == TokenType.STRING ||
                token.getType() == TokenType.INTEGER ||
                token.getType() == TokenType.DECIMAL) {
            advance();
            return token;
        }

        throw new ParserException(message, token.getPosition(), token.getLine());
    }

    /**
     * Checks if the current token matches the expected type and consumes it.
     *
     * @param type the expected token type
     * @param message the error message if the token doesn't match
     * @return the consumed token
     */
    private Token consume(TokenType type, String message) {
        if (check(type)) {
            return advance();
        }
        Token current = peek();
        throw new ParserException(message + ", got " + current.getType() +
                " at position " + current.getPosition(), current.getPosition(), current.getLine());
    }

    /**
     * Checks if the current token is of the given type.
     *
     * @param type the type to check for
     * @return true if the current token matches the type
     */
    private boolean check(TokenType type) {
        if (isAtEnd()) {
            return false;
        }
        return peek().getType() == type;
    }

    /**
     * Advances to the next token and returns the previous one.
     *
     * @return the previous token
     */
    private Token advance() {
        if (!isAtEnd()) {
            current++;
        }
        return tokens.get(current - 1);
    }

    /**
     * Returns the current token without consuming it.
     *
     * @return the current token
     */
    private Token peek() {
        return tokens.get(current);
    }

    /**
     * Checks if we've reached the end of the token list.
     *
     * @return true if at the end
     */
    private boolean isAtEnd() {
        return peek().getType() == TokenType.EOF;
    }

    /**
     * Gets the database associated with this parser.
     *
     * @return the database
     */
    public Database getDatabase() {
        return database;
    }

    /**
     * Represents a condition in a FETCH query.
     */
    private static class Condition {
        final String fieldName;
        final TokenType operator;
        final Object value;

        Condition(String fieldName, TokenType operator, Object value) {
            this.fieldName = fieldName;
            this.operator = operator;
            this.value = value;
        }
    }
}
