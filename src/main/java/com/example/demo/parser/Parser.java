package com.example.demo.parser;


import com.example.demo.lexer.Lexer;
import com.example.demo.lexer.Token;
import com.example.demo.lexer.TokenType;
import com.example.demo.model.Record;
import com.example.demo.storage.Database;
import com.example.demo.storage.Index;
import com.example.demo.storage.NamedQuery;
import com.example.demo.storage.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Parser for the custom database syntax.
 * Takes a list of tokens from the Lexer and executes the corresponding database operations.
 *
 * Currently supported commands:
 * - SAVE: SAVE <entity_type> "name" FIELD_NAME value ...
 * - FETCH: FETCH <entity_type_plural> [GIVEN <field> <operator> <value>]
 * - COUNT: COUNT <entity_type_plural> [GIVEN <field> <operator> <value>]
 * - UPDATE: UPDATE <entity_type_plural> [GIVEN <conditions>] SET <field> = <value> [, ...]
 * - DELETE: DELETE <entity_type_plural> [GIVEN <conditions>]
 * - CONSTRAINT: CONSTRAINT <entity_type> <conditions>
 * - HISTORY: HISTORY [<count>] | HISTORY <entity_type_plural> <count>
 *
 * Examples:
 * - SAVE SUPPLIER "TechCorp" RATING 5
 * - FETCH SUPPLIERS GIVEN RATING > 4
 * - COUNT SUPPLIERS GIVEN RATING > 4
 * - UPDATE SUPPLIERS GIVEN STATUS = "Pending" SET STATUS = "Active"
 * - DELETE SUPPLIERS GIVEN RATING < 3
 * - CONSTRAINT SUPPLIER RATING >= 3 AND STATUS = "Active"
 * - HISTORY 10
 * - HISTORY SUPPLIERS 5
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
            return ParseResult.error("Expected a command (SAVE, FETCH, DELETE, UPDATE, CONSTRAINT, MIN, MAX, AVG, SUM, HISTORY) but got: " +
                    firstToken.getType() + " at position " + firstToken.getPosition());
        }

        // Increment total command count
        database.incrementCommandsExecuted();

        if (firstToken.getType() != TokenType.HISTORY) {
            database.recordCommand(buildOriginalCommand());
        }

        switch (firstToken.getType()) {
            case SAVE:
                return parseSave();
            case FETCH:
                return parseFetch();
            case COUNT:
                return parseCount();
            case STATS:
                return parseStats();
            case BACKUP:
                return parseBackup();
            case RESTORE:
                return parseRestore();
            case DELETE:
                return parseDelete();
            case UPDATE:
                return parseUpdate();
            case CONSTRAINT:
                return parseConstraint();
            case MIN:
                return parseAggregate(TokenType.MIN);
            case MAX:
                return parseAggregate(TokenType.MAX);
            case AVG:
                return parseAggregate(TokenType.AVG);
            case SUM:
                return parseAggregate(TokenType.SUM);
            case CREATE:
                return parseCreateIndex();
            case SEED:
                return parseSeedDatabase();
            case TRUNCATE:
                return parseTruncateTable();
            case HISTORY:
                return parseHistory();
            case DISTINCT:
                return parseDistinct();
            case BEGIN:
                return parseBegin();
            case COMMIT:
                return parseCommit();
            case ROLLBACK:
                return parseRollback();
            case DEFINE:
                return parseDefineQuery();
            case RUN:
                return parseRunQuery();
            case LIST:
                return parseListCommand();
            case DROP:
                return parseDropQuery();
            case QUERY:
                return parseQueryCommand();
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
     * Parses a STATS command.
     * Syntax: STATS
     *
     * @return a ParseResult containing database metrics
     */
    private ParseResult parseStats() {
        consume(TokenType.STATS, "Expected STATS keyword");

        StringBuilder sb = new StringBuilder();
        sb.append("Database Statistics for ").append(database.getName()).append("\n");
        sb.append("Total Tables: ").append(database.getTableCount()).append("\n");
        sb.append("Total Commands Executed: ").append(database.getCommandsExecuted()).append("\n");

        Long lastBackup = database.getLastBackupTimestamp();
        if (lastBackup != null) {
            sb.append("Last Successful Backup: ").append(new java.util.Date(lastBackup)).append("\n");
        } else {
            sb.append("Last Successful Backup: Never\n");
        }

        sb.append("Table Record Counts:");
        for (String tableName : database.getTableNames()) {
            Table table = database.getTable(tableName);
            sb.append("\n  ").append(tableName).append(": ").append(table.count()).append(" record(s)");
        }

        return ParseResult.success(sb.toString());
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

        // Check if we're in a transaction
        if (database.isTransactionActive()) {
            database.getTransaction().bufferSave(tableName, record);
            return ParseResult.success("Buffered SAVE to " + tableName + " (transaction pending): " + record.getId(), record);
        }

        // Get or create the table and insert the record
        Table table = database.getOrCreateTable(tableName);
        Record previous;
        try {
            previous = table.insert(record);
        } catch (IllegalArgumentException e) {
            return ParseResult.error(e.getMessage());
        }

        if (previous != null) {
            return ParseResult.success("Updated existing record in " + tableName + ": " + record.getId(), record);
        } else {
            return ParseResult.success("Inserted new record into " + tableName + ": " + record.getId(), record);
        }
    }

    /**
     * Parses a FETCH command.
     * Syntax: FETCH <entity_type_plural> [GIVEN <conditions>]
     * [ORDER BY <field> [ASC|DESC]] [LIMIT <n>]
     *
     * Examples:
     * - FETCH SUPPLIERS
     * - FETCH SUPPLIERS GIVEN RATING > 4
     * - FETCH PRODUCTS GIVEN PRICE <= 99.99
     * - FETCH SUPPLIERS GIVEN RATING > 4 AND STATUS = "Active"
     * - FETCH SUPPLIERS GIVEN STATUS = "Active" OR STATUS = "Pending"
     * - FETCH SUPPLIERS GIVEN RATING >= 3 ORDER BY RATING DESC LIMIT 2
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

            // Try to use index for simple single-condition queries
            results = tryIndexLookup(table, orGroups);
            if (results == null) {
                // Fall back to predicate-based scan
                Predicate<Record> predicate = buildOrPredicate(orGroups);
                results = table.find(predicate);
            }
        } else {
            // No condition - fetch all records
            results = table.findAll();
        }

        // Check for ORDER BY clause
        if (check(TokenType.ORDER)) {
            advance(); // consume ORDER
            consume(TokenType.BY, "Expected BY keyword after ORDER");
            Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after ORDER BY");
            String sortField = fieldToken.getLexeme();

            boolean ascending = true;
            if (check(TokenType.ASC)) {
                advance();
            } else if (check(TokenType.DESC)) {
                advance();
                ascending = false;
            }

            // Sort results
            sortResults(results, sortField, ascending);
        }

        // Check for LIMIT clause
        if (check(TokenType.LIMIT)) {
            advance(); // consume LIMIT
            Token limitToken = consume(TokenType.INTEGER, "Expected integer after LIMIT");
            long limit = (long) limitToken.getLiteral();

            // Limit results
            if (limit >= 0 && limit < results.size()) {
                results = new ArrayList<>(results.subList(0, (int) limit));
            } else if (limit < 0) {
                return ParseResult.error("LIMIT value must be non-negative");
            }
        }

        return ParseResult.success("Found " + results.size() + " record(s) in " + tableName, results);
    }

    /**
     * Tries to use an index for a simple single-condition query.
     * Returns null if index cannot be used (complex conditions, no index, etc.)
     */
    private List<Record> tryIndexLookup(Table table, List<List<Condition>> orGroups) {
        // Only support simple single-condition queries for indexing
        if (orGroups.size() != 1 || orGroups.get(0).size() != 1) {
            return null;
        }

        Condition condition = orGroups.get(0).get(0);
        String fieldName = condition.fieldName;
        TokenType operator = condition.operator;
        Object value = condition.value;

        // Check if there's an index on this field
        if (!table.hasIndex(fieldName)) {
            return null;
        }

        // Only support equals for now (can be extended)
        if (operator == TokenType.EQUALS) {
            return table.findByFieldWithIndex(fieldName, value, operator);
        }

        // For other operators, fall back to full scan
        return null;
    }

    /**
     * Parses a COUNT command.
     * Syntax: COUNT <entity_type_plural> [GIVEN <conditions>]
     *
     * Examples:
     * - COUNT SUPPLIERS
     * - COUNT SUPPLIERS GIVEN STATUS = "Active"
     *
     * @return a ParseResult containing the count of matching records
     */
    private ParseResult parseCount() {
        consume(TokenType.COUNT, "Expected COUNT keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after COUNT");
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        List<Record> results;
        if (check(TokenType.GIVEN)) {
            advance();
            List<List<Condition>> orGroups = parseConditions();
            // Try to use index for simple single-condition queries
            results = tryIndexLookup(table, orGroups);
            if (results == null) {
                Predicate<Record> predicate = buildOrPredicate(orGroups);
                results = table.find(predicate);
            }
        } else {
            results = table.findAll();
        }

        // Check for BY clause
        if (check(TokenType.BY)) {
            advance(); // consume BY
            Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after BY");
            String groupField = fieldToken.getLexeme();

            Map<Object, Long> groups = results.stream()
                    .collect(Collectors.groupingBy(
                            r -> {
                                Object val = r.getField(groupField);
                                return val != null ? val : "NULL";
                            },
                            Collectors.counting()
                    ));

            return ParseResult.grouped("Grouped count by " + groupField + " in " + tableName, groups);
        } else {
            return ParseResult.success("Counted " + results.size() + " record(s) in " + tableName, results.size());
        }
    }

    /**
     * Parses a CONSTRAINT command.
     * Syntax: CONSTRAINT <entity_type> <conditions>
     *
     * Example:
     * - CONSTRAINT SUPPLIER RATING >= 3 AND STATUS = "Active"
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseConstraint() {
        consume(TokenType.CONSTRAINT, "Expected CONSTRAINT keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after CONSTRAINT");
        String tableName = entityTypeToken.getLexeme();

        if (!check(TokenType.IDENTIFIER)) {
            return ParseResult.error("Expected constraint conditions after entity type");
        }

        int conditionStart = current;
        List<List<Condition>> orGroups = parseConditions();
        Predicate<Record> predicate = buildOrPredicate(orGroups);
        String description = buildConstraintDescription(entityTypeToken.getLexeme(), conditionStart, current);

        Table table = database.getOrCreateTable(tableName);

        List<Record> existingRecords = table.findAll();
        for (Record record : existingRecords) {
            if (!predicate.test(record)) {
                return ParseResult.error("Constraint would reject existing record " + record.getId() + " in " + tableName);
            }
        }

        table.addConstraint(description, predicate);

        return ParseResult.success("Constraint registered on " + tableName + ": " + description);
    }

    /**
     * Parses a DELETE command.
     * Syntax: DELETE <entity_type_plural> [GIVEN <conditions>]
     *
     * Example:
     * - DELETE SUPPLIERS GIVEN RATING < 3
     *
     * @return a ParseResult containing the number of deleted records
     */
    private ParseResult parseDelete() {
        consume(TokenType.DELETE, "Expected DELETE keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after DELETE");
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        Predicate<Record> predicate = record -> true;
        if (check(TokenType.GIVEN)) {
            advance();
            List<List<Condition>> orGroups = parseConditions();
            predicate = buildOrPredicate(orGroups);
        }

        // Check if we're in a transaction
        if (database.isTransactionActive()) {
            database.getTransaction().bufferDelete(tableName, predicate);
            return ParseResult.success("Buffered DELETE from " + tableName + " (transaction pending)");
        }

        int deletedCount = table.deleteIf(predicate);
        return ParseResult.success("Deleted " + deletedCount + " record(s) from " + tableName, deletedCount);
    }

    /**
     * Parses an UPDATE command.
     * Syntax: UPDATE <entity_type_plural> [GIVEN <conditions>] SET <field> = <value> [, ...]
     *
     * Example:
     * - UPDATE SUPPLIERS GIVEN STATUS = "Pending" SET STATUS = "Active"
     *
     * @return a ParseResult containing the number of updated records
     */
    private ParseResult parseUpdate() {
        consume(TokenType.UPDATE, "Expected UPDATE keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after UPDATE");
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        Predicate<Record> predicate = record -> true;
        if (check(TokenType.GIVEN)) {
            advance();
            List<List<Condition>> orGroups = parseConditions();
            predicate = buildOrPredicate(orGroups);
        }

        consume(TokenType.SET, "Expected SET keyword after UPDATE conditions");

        Map<String, Object> updates = new java.util.LinkedHashMap<>();
        boolean expectMore = true;
        while (expectMore && !isAtEnd()) {
            Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after SET");
            consume(TokenType.EQUALS, "Expected '=' after field name");
            Token valueToken = consumeValue("Expected value after '='");
            updates.put(fieldToken.getLexeme(), valueToken.getLiteral());

            if (check(TokenType.COMMA)) {
                advance();
            } else {
                expectMore = false;
            }
        }

        if (updates.isEmpty()) {
            return ParseResult.error("UPDATE requires at least one field assignment");
        }

        // Check if we're in a transaction
        if (database.isTransactionActive()) {
            database.getTransaction().bufferUpdate(tableName, predicate, updates);
            return ParseResult.success("Buffered UPDATE to " + tableName + " (transaction pending)");
        }

        int updatedCount;
        try {
            updatedCount = table.updateIf(predicate, updates);
        } catch (IllegalArgumentException e) {
            return ParseResult.error(e.getMessage());
        }

        return ParseResult.success("Updated " + updatedCount + " record(s) in " + tableName, updatedCount);
    }

    /**
     * Parses a MIN, MAX, AVG, or SUM aggregate command.
     * Syntax: MIN|MAX|AVG|SUM <entity_type_plural> [GIVEN <conditions>] FIELD <field_name>
     *
     * @param type the aggregate type (MIN, MAX, AVG, or SUM)
     * @return a ParseResult containing the result of the aggregate operation
     */
    private ParseResult parseAggregate(TokenType type) {
        consume(type, "Expected " + type + " keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after " + type);
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        Predicate<Record> predicate = record -> true;
        List<Record> results;
        if (check(TokenType.GIVEN)) {
            advance();
            List<List<Condition>> orGroups = parseConditions();
            // Try to use index for simple single-condition queries
            results = tryIndexLookup(table, orGroups);
            if (results == null) {
                predicate = buildOrPredicate(orGroups);
                results = table.find(predicate);
            }
        } else {
            results = table.findAll();
        }

        consume(TokenType.FIELD, "Expected FIELD keyword after " + type + " conditions");
        Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after FIELD keyword");
        String fieldName = fieldToken.getLexeme();
        if (results.isEmpty()) {
            return ParseResult.success("No records found in " + tableName + " for " + type + " calculation", (Double) null);
        }

        try {
            double aggregateValue;
            boolean isAvgOrSum = (type == TokenType.AVG || type == TokenType.SUM);

            if (isAvgOrSum) {
                // For AVG and SUM, start with 0 and sum all values
                aggregateValue = 0.0;
            } else {
                // For MIN and MAX, initialize with extreme values
                aggregateValue = type == TokenType.MIN ? Double.MAX_VALUE : -Double.MAX_VALUE;
            }

            boolean foundNumeric = false;
            int numericCount = 0;

            for (Record record : results) {
                Object val = record.getField(fieldName);
                if (val instanceof Number) {
                    double num = ((Number) val).doubleValue();
                    if (type == TokenType.MIN) {
                        aggregateValue = Math.min(aggregateValue, num);
                    } else if (type == TokenType.MAX) {
                        aggregateValue = Math.max(aggregateValue, num);
                    } else {
                        // AVG or SUM - accumulate sum
                        aggregateValue += num;
                    }
                    foundNumeric = true;
                    numericCount++;
                } else if (val != null) {
                    return ParseResult.error(type + " calculation failed: Field '" + fieldName + "' contains non-numeric value: " + val);
                }
            }

            if (!foundNumeric) {
                return ParseResult.error(type + " calculation failed: No numeric values found in field '" + fieldName + "'");
            }

            // For AVG, divide by count
            if (type == TokenType.AVG) {
                aggregateValue = aggregateValue / numericCount;
            }

            return ParseResult.success(type + " " + fieldName + " in " + tableName + " is " + aggregateValue, aggregateValue);
        } catch (Exception e) {
            return ParseResult.error("Failed to calculate " + type + ": " + e.getMessage());
        }
    }

    /**
     * Parses a HISTORY command.
     * Syntax:
     * - HISTORY
     * - HISTORY <count>
     * - HISTORY <entity_type_plural> <count>
     *
     * @return a ParseResult containing recent command history
     */
    private ParseResult parseHistory() {
        consume(TokenType.HISTORY, "Expected HISTORY keyword");

        int count = 10;
        String entityType = null;

        if (check(TokenType.INTEGER)) {
            Token countToken = consume(TokenType.INTEGER, "Expected count after HISTORY");
            count = Math.toIntExact((long) countToken.getLiteral());
        } else if (check(TokenType.IDENTIFIER) || isEntityTypeToken(peek().getType())) {
            Token entityToken = advance();
            entityType = entityToken.getLexeme();

            if (check(TokenType.INTEGER)) {
                Token countToken = consume(TokenType.INTEGER, "Expected count after entity type");
                count = Math.toIntExact((long) countToken.getLiteral());
            } else {
                return ParseResult.error("Expected count after entity type in HISTORY command");
            }
        }

        if (count < 0) {
            return ParseResult.error("HISTORY count must be non-negative");
        }

        List<Database.CommandHistoryEntry> entries = database.getCommandHistory(entityType, count);
        List<Record> results = new ArrayList<>();
        for (Database.CommandHistoryEntry entry : entries) {
            Record record = Record.builder()
                    .field("command", entry.getCommand())
                    .field("entity", entry.getEntityType())
                    .build();
            results.add(record);
        }

        return ParseResult.success("Showing " + results.size() + " history entr" + (results.size() == 1 ? "y" : "ies"), results);
    }

    /**
     * Parses a DISTINCT command.
     * Syntax: DISTINCT <entity_type_plural> [GIVEN <conditions>] BY <field>
     *
     * @return a ParseResult containing the distinct values
     */
    private ParseResult parseDistinct() {
        consume(TokenType.DISTINCT, "Expected DISTINCT keyword");

        Token entityTypeToken = consumeEntityType("Expected entity type after DISTINCT");
        String tableName = singularizeTableName(entityTypeToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        Predicate<Record> predicate = record -> true;
        if (check(TokenType.GIVEN)) {
            advance();
            List<List<Condition>> orGroups = parseConditions();
            predicate = buildOrPredicate(orGroups);
        }

        consume(TokenType.BY, "Expected BY keyword after DISTINCT conditions");
        Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after BY");
        String fieldName = fieldToken.getLexeme();

        List<Record> results = table.find(predicate);
        List<Record> distinctRecords = new ArrayList<>();
        java.util.Set<Object> seen = new java.util.LinkedHashSet<>();
        for (Record record : results) {
            Object value = record.getField(fieldName);
            if (seen.add(value)) {
                Record distinctRecord = Record.builder()
                        .field(fieldName, value)
                        .build();
                distinctRecords.add(distinctRecord);
            }
        }

        return ParseResult.success("Found " + distinctRecords.size() + " distinct value(s) for " + fieldName + " in " + tableName, distinctRecords);
    }

    /**
     * Parses a BEGIN command to start a transaction.
     * Syntax: BEGIN
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseBegin() {
        consume(TokenType.BEGIN, "Expected BEGIN keyword");

        try {
            database.beginTransaction();
            return ParseResult.success("Transaction started");
        } catch (IllegalStateException e) {
            return ParseResult.error(e.getMessage());
        }
    }

    /**
     * Parses a COMMIT command to commit the current transaction.
     * Syntax: COMMIT
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseCommit() {
        consume(TokenType.COMMIT, "Expected COMMIT keyword");

        try {
            int count = database.commitTransaction();
            return ParseResult.success("Transaction committed: " + count + " operation(s) applied");
        } catch (IllegalStateException e) {
            return ParseResult.error(e.getMessage());
        }
    }

    /**
     * Parses a ROLLBACK command to rollback the current transaction.
     * Syntax: ROLLBACK
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseRollback() {
        consume(TokenType.ROLLBACK, "Expected ROLLBACK keyword");

        try {
            int count = database.rollbackTransaction();
            return ParseResult.success("Transaction rolled back: " + count + " operation(s) discarded");
        } catch (IllegalStateException e) {
            return ParseResult.error(e.getMessage());
        }
    }

    /**
     * Parses a DEFINE QUERY command.
     * Syntax: DEFINE QUERY <name> AS <command>
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseDefineQuery() {
        consume(TokenType.DEFINE, "Expected DEFINE keyword");
        consume(TokenType.QUERY, "Expected QUERY keyword after DEFINE");
        Token nameToken = consume(TokenType.IDENTIFIER, "Expected query name after DEFINE QUERY");
        consume(TokenType.AS, "Expected AS keyword after query name");

        int queryStart = current;
        if (queryStart >= tokens.size() || peek().getType() == TokenType.EOF) {
            return ParseResult.error("Expected query definition after AS");
        }

        String query = buildCommandFromTokens(queryStart, tokens.size());
        if (query.isEmpty()) {
            return ParseResult.error("Query definition cannot be empty");
        }

        try {
            database.defineQuery(nameToken.getLexeme(), query);
            return ParseResult.success("Defined query '" + nameToken.getLexeme() + "'");
        } catch (IllegalArgumentException e) {
            return ParseResult.error(e.getMessage());
        }
    }

    /**
     * Parses a RUN QUERY command.
     * Syntax: RUN QUERY <name> [WITH param1 value1, param2 value2, ...]
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseRunQuery() {
        consume(TokenType.RUN, "Expected RUN keyword");
        consume(TokenType.QUERY, "Expected QUERY keyword after RUN");
        Token nameToken = consume(TokenType.IDENTIFIER, "Expected query name after RUN QUERY");

        // Get the named query object to access parameter information
        NamedQuery namedQuery = database.getNamedQuery(nameToken.getLexeme());
        if (namedQuery == null) {
            return ParseResult.error("Query '" + nameToken.getLexeme() + "' is not defined");
        }

        // Parse optional WITH clause for parameters
        Map<String, Object> parameters = new java.util.HashMap<>();
        if (check(TokenType.WITH)) {
            advance(); // consume WITH
            parseParameters(parameters);
        }

        // Validate parameters against required parameters
        NamedQuery.ValidationResult validationResult =
                namedQuery.validateParameters(parameters.keySet());
        if (!validationResult.isValid()) {
            return ParseResult.error("Parameter validation failed for query '" +
                    nameToken.getLexeme() + "': " + validationResult.getErrorMessage());
        }

        // Substitute parameters in the query
        String substitutedQuery = substituteParameters(namedQuery.getQueryString(), parameters);

        try {
            Lexer lexer = new Lexer(substitutedQuery);
            List<Token> queryTokens = lexer.tokenize();
            Parser queryParser = new Parser(queryTokens, database);
            return queryParser.parse();
        } catch (Exception e) {
            return ParseResult.error("Failed to run query '" + nameToken.getLexeme() + "': " + e.getMessage());
        }
    }

    /**
     * Parses parameter assignments from the WITH clause.
     * Syntax: param1 value1, param2 value2, ...
     *
     * @param parameters the map to populate with parameter names and values
     */
    private void parseParameters(Map<String, Object> parameters) {
        boolean expectMore = true;
        while (expectMore && !isAtEnd()) {
            // Expect parameter name (identifier)
            Token paramNameToken = consume(TokenType.IDENTIFIER, "Expected parameter name");
            String paramName = paramNameToken.getLexeme();

            // Expect value (string, integer, or decimal)
            Token valueToken = consumeValue("Expected value for parameter '" + paramName + "'");
            parameters.put(paramName, valueToken.getLiteral());

            // Check for comma to continue
            if (check(TokenType.COMMA)) {
                advance(); // consume comma
            } else {
                expectMore = false;
            }
        }
    }

    /**
     * Substitutes parameter placeholders in a query with actual values.
     *
     * @param query the query string with parameter placeholders (e.g., :min_rating)
     * @param parameters the map of parameter names to values
     * @return the query string with parameters substituted
     */
    private String substituteParameters(String query, Map<String, Object> parameters) {
        String result = query;
        for (Map.Entry<String, Object> entry : parameters.entrySet()) {
            String placeholder = ":" + entry.getKey();
            String value;
            if (entry.getValue() instanceof String) {
                value = "\"" + entry.getValue() + "\"";
            } else {
                value = entry.getValue().toString();
            }
            result = result.replace(placeholder, value);
        }
        return result;
    }

    /**
     * Parses a LIST command (QUERIES or INDEXES).
     * Syntax: LIST QUERIES | LIST INDEXES
     *
     * @return a ParseResult containing the list of defined queries or indexes
     */
    private ParseResult parseListCommand() {
        consume(TokenType.LIST, "Expected LIST keyword");

        if (check(TokenType.QUERIES)) {
            return parseListQueries();
        } else if (check(TokenType.INDEXES)) {
            return parseListIndexes();
        } else {
            return ParseResult.error("Expected QUERIES or INDEXES after LIST");
        }
    }

    /**
     * Parses a LIST QUERIES command.
     * Syntax: LIST QUERIES
     *
     * @return a ParseResult containing the list of defined queries
     */
    private ParseResult parseListQueries() {
        consume(TokenType.QUERIES, "Expected QUERIES keyword after LIST");

        java.util.Map<String, NamedQuery> queries = database.getNamedQueriesMap();

        if (queries.isEmpty()) {
            return ParseResult.success("No queries defined");
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Defined queries (").append(queries.size()).append("):\n");

        for (java.util.Map.Entry<String, NamedQuery> entry : queries.entrySet()) {
            String name = entry.getKey();
            NamedQuery query = entry.getValue();

            sb.append("  ").append(name);

            if (query.hasParameters()) {
                sb.append(" (parameters: ").append(String.join(", ", query.getRequiredParameters())).append(")");
            } else {
                sb.append(" (no parameters)");
            }
            sb.append("\n");
        }

        return ParseResult.success(sb.toString().trim());
    }

    /**
     * Parses a LIST INDEXES command.
     * Syntax: LIST INDEXES
     *
     * @return a ParseResult containing the list of defined indexes
     */
    private ParseResult parseListIndexes() {
        consume(TokenType.INDEXES, "Expected INDEXES keyword after LIST");

        StringBuilder sb = new StringBuilder();
        int totalIndexes = 0;

        for (String tableName : database.getTableNames()) {
            Table table = database.getTable(tableName);
            List<Index> tableIndexes = table.getIndexes();
            if (!tableIndexes.isEmpty()) {
                if (totalIndexes == 0) {
                    sb.append("Defined indexes:\n");
                }
                for (Index index : tableIndexes) {
                    sb.append("  ").append(tableName).append(".").append(index.getFieldName()).append("\n");
                    totalIndexes++;
                }
            }
        }

        if (totalIndexes == 0) {
            return ParseResult.success("No indexes defined");
        }

        return ParseResult.success(sb.toString().trim());
    }

    /**
     * Parses a CREATE INDEX command.
     * Syntax: CREATE INDEX ON table_name field_name
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseCreateIndex() {
        consume(TokenType.CREATE, "Expected CREATE keyword");
        consume(TokenType.INDEX, "Expected INDEX keyword after CREATE");
        consume(TokenType.ON, "Expected ON keyword after INDEX");

        Token tableToken = consumeEntityType("Expected table name after ON");
        String tableName = singularizeTableName(tableToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name after table name");
        String fieldName = fieldToken.getLexeme();

        try {
            table.createIndex(fieldName);
            return ParseResult.success("Index created on " + tableName + "." + fieldName);
        } catch (IllegalArgumentException e) {
            return ParseResult.error(e.getMessage());
        }
    }

    /**
     * Parses a SEED DATABASE command.
     * Syntax: SEED DATABASE <table_name> <field_1> <field_2> ... N
     * Only existing tables can be populated.
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseSeedDatabase() {
        consume(TokenType.SEED, "Expected SEED keyword");
        consume(TokenType.DATABASE, "Expected DATABASE keyword after SEED");

        // Get table name
        Token tableToken = consumeEntityType("Expected table name after DATABASE");
        String tableName = singularizeTableName(tableToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        // Collect field names until we find the count (INTEGER)
        java.util.List<String> fieldNames = new ArrayList<>();
        while (!isAtEnd() && !check(TokenType.EOF)) {
            if (check(TokenType.INTEGER)) {
                break;
            }
            if (check(TokenType.IDENTIFIER)) {
                Token fieldToken = consume(TokenType.IDENTIFIER, "Expected field name");
                fieldNames.add(fieldToken.getLexeme());
            } else {
                Token unexpected = peek();
                return ParseResult.error("Unexpected token '" + unexpected.getLexeme() +
                        "' at position " + unexpected.getPosition());
            }
        }

        if (fieldNames.isEmpty()) {
            return ParseResult.error("SEED DATABASE requires at least one field name");
        }

        // Get the count (N)
        Token countToken = consume(TokenType.INTEGER, "Expected number of records at end");
        long count = (long) countToken.getLiteral();

        if (count <= 0) {
            return ParseResult.error("Record count must be positive");
        }

        if (count > 100000) {
            return ParseResult.error("Record count cannot exceed 100000");
        }

        // Generate and insert random records
        int insertedCount = 0;
        java.util.Random random = new java.util.Random();

        String[] sampleNames = {"Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta", "Eta", "Theta",
                "Iota", "Kappa", "Lambda", "Mu", "Nu", "Xi", "Omicron", "Pi", "Rho", "Sigma",
                "Tau", "Upsilon", "Phi", "Chi", "Psi", "Omega", "Nova", "Pulsar", "Quasar", "Nebula",
                "Cosmos", "Astro", "Celestial", "Stellar", "Lunar", "Solar", "Galaxy", "Comet"};

        String[] sampleStatuses = {"Active", "Pending", "Inactive", "Suspended", "Verified", "New", "Approved", "Rejected"};

        for (int i = 0; i < count; i++) {
            Record.RecordBuilder builder = Record.builder();

            for (String fieldName : fieldNames) {
                // Generate random value based on field name patterns
                Object value = generateRandomValue(fieldName, random, sampleNames, sampleStatuses);
                builder.field(fieldName, value);
            }

            try {
                Record record = builder.build();
                table.insert(record);
                insertedCount++;
            } catch (Exception e) {
                // Continue with next record if one fails (e.g., constraint violation)
            }
        }

        return ParseResult.success("Seeded " + insertedCount + " record(s) into " + tableName, insertedCount);
    }

    /**
     * Parses a TRUNCATE TABLE command.
     * Syntax: TRUNCATE TABLE <table_name>
     * This is a risky operation that clears all data - requires confirmation.
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseTruncateTable() {
        consume(TokenType.TRUNCATE, "Expected TRUNCATE keyword");
        consume(TokenType.TABLE, "Expected TABLE keyword after TRUNCATE");

        Token tableToken = consumeEntityType("Expected table name after TABLE");
        String tableName = singularizeTableName(tableToken.getLexeme());

        Table table = database.getTable(tableName);
        if (table == null) {
            return ParseResult.error("Table '" + tableName + "' does not exist");
        }

        // Confirmation prompt for risky operation
        System.out.println("WARNING: TRUNCATE TABLE " + tableName + " will permanently delete ALL records.");
        System.out.print("Are you sure you want to continue? (yes/no): ");

        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
            String response = reader.readLine();
            if (response == null || !response.trim().equalsIgnoreCase("yes")) {
                return ParseResult.success("TRUNCATE TABLE " + tableName + " cancelled by user");
            }
        } catch (java.io.IOException e) {
            return ParseResult.error("Failed to read confirmation: " + e.getMessage());
        }

        // Perform single table-level truncate operation
        long deletedCount = table.truncate();
        return ParseResult.success("Truncated " + tableName + " (deleted " + deletedCount + " record(s))", (int) Math.min(deletedCount, Integer.MAX_VALUE));
    }

    /**
     * Generates a random value based on field name patterns.
     */
    private Object generateRandomValue(String fieldName, java.util.Random random,
                                       String[] sampleNames, String[] sampleStatuses) {
        String lowerField = fieldName.toLowerCase();

        // Generate based on common field name patterns
        if (lowerField.contains("name") || lowerField.contains("title")) {
            return sampleNames[random.nextInt(sampleNames.length)] + " " +
                    sampleNames[random.nextInt(sampleNames.length)];
        }

        if (lowerField.contains("status") || lowerField.contains("state")) {
            return sampleStatuses[random.nextInt(sampleStatuses.length)];
        }

        if (lowerField.contains("rating") || lowerField.contains("score") || lowerField.contains("level")) {
            return (long) (random.nextInt(5) + 1); // 1-5
        }

        if (lowerField.contains("price") || lowerField.contains("amount") || lowerField.contains("cost")) {
            return Math.round((random.nextDouble() * 999 + 1) * 100.0) / 100.0; // 1.00-1000.00
        }

        if (lowerField.contains("stock") || lowerField.contains("quantity") || lowerField.contains("count") ||
                lowerField.contains("inventory")) {
            return (long) (random.nextInt(1000) + 1); // 1-1000
        }

        if (lowerField.contains("age") || lowerField.contains("year")) {
            return (long) (random.nextInt(100) + 1); // 1-100
        }

        if (lowerField.contains("id")) {
            return (long) (random.nextInt(100000) + 1); // 1-100000
        }

        if (lowerField.contains("percent") || lowerField.contains("rate")) {
            return Math.round(random.nextDouble() * 100 * 100.0) / 100.0; // 0.00-100.00
        }

        if (lowerField.contains("active") || lowerField.contains("enabled") || lowerField.contains("valid")) {
            return random.nextBoolean();
        }

        if (lowerField.contains("email") || lowerField.contains("mail")) {
            return sampleNames[random.nextInt(sampleNames.length)].toLowerCase() +
                    (random.nextInt(1000)) + "@example.com";
        }

        if (lowerField.contains("phone") || lowerField.contains("mobile")) {
            return String.format("555-%04d-%04d", random.nextInt(10000), random.nextInt(10000));
        }

        if (lowerField.contains("date") || lowerField.contains("time")) {
            long now = System.currentTimeMillis();
            long yearAgo = now - (365L * 24 * 60 * 60 * 1000);
            return new java.util.Date(yearAgo + (long) (random.nextDouble() * (now - yearAgo)));
        }

        // Default: generate a random string
        return sampleNames[random.nextInt(sampleNames.length)] + random.nextInt(10000);
    }

    /**
     * Parses a DROP QUERY command.
     * Syntax: DROP QUERY <name>
     *
     * @return a ParseResult indicating success or failure
     */
    private ParseResult parseDropQuery() {
        consume(TokenType.DROP, "Expected DROP keyword");
        consume(TokenType.QUERY, "Expected QUERY keyword after DROP");
        Token nameToken = consume(TokenType.IDENTIFIER, "Expected query name after DROP QUERY");
        String queryName = nameToken.getLexeme();

        if (!database.hasQuery(queryName)) {
            return ParseResult.error("Query '" + queryName + "' is not defined");
        }

        database.removeQuery(queryName);
        return ParseResult.success("Dropped query '" + queryName + "'");
    }

    /**
     * Parses a QUERY command.
     * Currently supports: QUERY HELP
     *
     * @return a ParseResult containing help information
     */
    private ParseResult parseQueryCommand() {
        consume(TokenType.QUERY, "Expected QUERY keyword");

        if (check(TokenType.HELP)) {
            advance(); // consume HELP
            return ParseResult.success(buildQueryHelpText());
        }

        return ParseResult.error("Expected HELP after QUERY");
    }

    /**
     * Builds the help text for named query operations.
     *
     * @return a formatted help string
     */
    private String buildQueryHelpText() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Named Query Help ===\n\n");

        sb.append("Named queries allow you to save and reuse frequently used queries with optional parameters.\n\n");

        sb.append("Available Commands:\n\n");

        sb.append("1. DEFINE QUERY - Create a new named query\n");
        sb.append("   Syntax: DEFINE QUERY <name> AS <query>\n");
        sb.append("   Example: DEFINE QUERY high_rated AS FETCH SUPPLIERS GIVEN RATING >= :min_rating\n");
        sb.append("   Note: Use :parameter_name syntax for dynamic parameters\n\n");

        sb.append("2. RUN QUERY - Execute a named query\n");
        sb.append("   Syntax: RUN QUERY <name> [WITH param1 value1, param2 value2, ...]\n");
        sb.append("   Example: RUN QUERY high_rated WITH min_rating 4\n");
        sb.append("   Example: RUN QUERY high_rated WITH min_rating 4, status \"Active\"\n");
        sb.append("   Note: String values must be quoted, numbers can be literal\n\n");

        sb.append("3. LIST QUERIES - Display all defined queries\n");
        sb.append("   Syntax: LIST QUERIES\n");
        sb.append("   Shows: Query names and their required parameters (if any)\n\n");

        sb.append("4. DROP QUERY - Remove a named query\n");
        sb.append("   Syntax: DROP QUERY <name>\n");
        sb.append("   Example: DROP QUERY high_rated\n\n");

        sb.append("5. QUERY HELP - Display this help message\n");
        sb.append("   Syntax: QUERY HELP\n\n");

        sb.append("Parameter Rules:\n");
        sb.append("- Parameters are defined using :parameter_name syntax in DEFINE QUERY\n");
        sb.append("- Parameter names must start with a letter or underscore, followed by alphanumeric chars\n");
        sb.append("- All parameters defined in the query must be provided when running\n");
        sb.append("- No extra parameters can be provided that weren't defined\n");
        sb.append("- Parameter values can be numbers (integer or decimal) or quoted strings\n\n");

        sb.append("Examples:\n\n");

        sb.append("-- Define a query with no parameters\n");
        sb.append("DEFINE QUERY all_active AS FETCH SUPPLIERS GIVEN STATUS = \"Active\"\n\n");

        sb.append("-- Define a query with one parameter\n");
        sb.append("DEFINE QUERY by_rating AS FETCH SUPPLIERS GIVEN RATING >= :min_rating\n\n");

        sb.append("-- Define a query with multiple parameters\n");
        sb.append("DEFINE QUERY filtered AS FETCH SUPPLIERS GIVEN RATING >= :min_rating AND STATUS = :status\n\n");

        sb.append("-- Run the queries\n");
        sb.append("RUN QUERY all_active\n");
        sb.append("RUN QUERY by_rating WITH min_rating 4\n");
        sb.append("RUN QUERY filtered WITH min_rating 3, status \"Active\"\n\n");

        sb.append("-- Manage queries\n");
        sb.append("LIST QUERIES\n");
        sb.append("DROP QUERY by_rating");

        return sb.toString();
    }

    private boolean isEntityTypeToken(TokenType type) {
        switch (type) {
            case SUPPLIER:
            case SUPPLIERS:
            case PRODUCT:
            case PRODUCTS:
            case CUSTOMER:
            case CUSTOMERS:
            case ORDER:
            case ORDERS:
                return true;
            default:
                return false;
        }
    }

    private String buildOriginalCommand() {
        return buildCommandFromTokens(0, tokens.size());
    }

    private String buildCommandFromTokens(int startIndex, int endIndex) {
        StringBuilder sb = new StringBuilder();
        int end = Math.min(endIndex, tokens.size());
        for (int i = startIndex; i < end; i++) {
            Token token = tokens.get(i);
            if (token.getType() == TokenType.EOF) {
                break;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            if (token.getType() == TokenType.STRING) {
                sb.append('"').append(token.getLiteral()).append('"');
            } else {
                sb.append(token.getLexeme());
            }
        }
        return sb.toString().trim();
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

    private String buildConstraintDescription(String entityType, int startIndex, int endIndex) {
        StringBuilder sb = new StringBuilder();
        sb.append("CONSTRAINT ").append(entityType);
        for (int i = startIndex; i < endIndex; i++) {
            Token token = tokens.get(i);
            if (token.getType() == TokenType.EOF) {
                break;
            }
            sb.append(' ').append(token.getLexeme());
        }
        return sb.toString();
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
     * Sorts the results by a specific field.
     *
     * @param records the list of records to sort
     * @param fieldName the field name to sort by
     * @param ascending true for ascending, false for descending
     */
    private void sortResults(List<Record> records, String fieldName, boolean ascending) {
        records.sort((r1, r2) -> {
            Object v1 = r1.getField(fieldName);
            Object v2 = r2.getField(fieldName);

            int comparison = compareValues(v1, v2);
            return ascending ? comparison : -comparison;
        });
    }

    /**
     * Compares two values for sorting.
     *
     * @param v1 the first value
     * @param v2 the second value
     * @return the comparison result
     */
    @SuppressWarnings("unchecked")
    private int compareValues(Object v1, Object v2) {
        if (v1 == null && v2 == null) return 0;
        if (v1 == null) return -1;
        if (v2 == null) return 1;

        if (v1 instanceof Number && v2 instanceof Number) {
            return compareNumbers((Number) v1, (Number) v2);
        }

        if (v1 instanceof Comparable && v2 instanceof Comparable) {
            try {
                if (v1.getClass().equals(v2.getClass())) {
                    return ((Comparable<Object>) v1).compareTo(v2);
                } else {
                    // Try to compare as numbers if they are different numeric types
                    if (v1 instanceof Number && v2 instanceof Number) {
                        return compareNumbers((Number) v1, (Number) v2);
                    }
                    // Fallback to string comparison for different types
                    return v1.toString().compareTo(v2.toString());
                }
            } catch (ClassCastException e) {
                return v1.toString().compareTo(v2.toString());
            }
        }

        return v1.toString().compareTo(v2.toString());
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
