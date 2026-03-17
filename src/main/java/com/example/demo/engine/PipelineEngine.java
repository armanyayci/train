package com.example.demo.engine;


import com.example.demo.parser.Command;
import com.example.demo.parser.Expression;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Pipeline execution engine that processes log files sequentially.
 * IMPORTANT: Uses single-threaded sequential file reading - NO parallel processing.
 */
public class PipelineEngine {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExpressionEvaluator evaluator = new ExpressionEvaluator();

    private String sourceFile;
    private Expression filterExpression;
    private List<String> outputFields;
    private boolean countOnly;
    private String sortField;
    private Command.SortCommand.SortOrder sortOrder;
    private Integer limit;
    private List<String> distinctFields;

    /**
     * Configure the pipeline from parsed commands.
     */
    public void configure(List<Command> commands) {
        for (Command cmd : commands) {
            switch (cmd) {
                case Command.FromCommand from -> this.sourceFile = from.filePath();
                case Command.FilterCommand filter -> this.filterExpression = filter.expression();
                case Command.FieldsCommand fields -> this.outputFields = fields.fields();
                case Command.CountCommand count -> this.countOnly = true;
                case Command.SortCommand sort -> {
                    this.sortField = sort.field();
                    this.sortOrder = sort.order();
                }
                case Command.LimitCommand lim -> this.limit = lim.count();
                case Command.DistinctCommand distinct -> this.distinctFields = distinct.fields();
            }
        }
    }

    /**
     * Execute the pipeline and write results to output.
     * Reads file sequentially, one line at a time - NO parallel streams.
     */
    public void execute(OutputStream output) throws IOException {
        if (sourceFile == null) {
            throw new IllegalStateException("No source file specified. Use FROM command.");
        }

        Path filePath = Paths.get(sourceFile);
        if (!Files.exists(filePath)) {
            throw new IOException("File not found: " + sourceFile);
        }

        PrintWriter writer = new PrintWriter(output);

        // If COUNT is requested, just count and return
        if (countOnly) {
            long count = countRecords(filePath);
            writer.println(count);
            writer.flush();
            return;
        }

        // If DISTINCT is requested, we need to buffer and deduplicate
        if (distinctFields != null) {
            executeWithDistinct(filePath, writer);
            return;
        }

        // If SORT is requested, we need to buffer all records
        if (sortField != null) {
            executeWithSort(filePath, writer);
            return;
        }

        // Otherwise, stream records (with optional LIMIT)
        executeStreaming(filePath, writer);
    }

    /**
     * Count matching records (for COUNT command).
     */
    private long countRecords(Path filePath) throws IOException {
        long count = 0;

        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                try {
                    JsonNode record = objectMapper.readTree(line);

                    if (filterExpression != null) {
                        if (!evaluator.evaluate(filterExpression, record)) {
                            continue;
                        }
                    }

                    count++;
                } catch (Exception e) {
                    System.err.println("Error processing line " + lineNumber + ": " + e.getMessage());
                }
            }
        }

        return count;
    }

    /**
     * Execute with distinct - buffers records, removes duplicates based on specified fields.
     */
    private void executeWithDistinct(Path filePath, PrintWriter writer) throws IOException {
        List<JsonNode> records = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        // Read all matching records, keeping only distinct ones
        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                try {
                    JsonNode record = objectMapper.readTree(line);

                    if (filterExpression != null) {
                        if (!evaluator.evaluate(filterExpression, record)) {
                            continue;
                        }
                    }

                    String key = computeDistinctKey(record);
                    if (!seenKeys.contains(key)) {
                        seenKeys.add(key);
                        records.add(record);
                    }
                } catch (Exception e) {
                    System.err.println("Error processing line " + lineNumber + ": " + e.getMessage());
                }
            }
        }

        // Apply sorting if specified
        if (sortField != null) {
            records.sort(createComparator());
        }

        // Apply limit if specified
        int outputCount = (limit != null) ? Math.min(limit, records.size()) : records.size();

        // Output records
        for (int i = 0; i < outputCount; i++) {
            JsonNode outputRecord = projectFields(records.get(i));
            writer.println(objectMapper.writeValueAsString(outputRecord));
        }

        writer.flush();
    }

    /**
     * Compute a distinct key for a record based on the distinct fields.
     */
    private String computeDistinctKey(JsonNode record) {
        return distinctFields.stream()
                .map(field -> {
                    JsonNode value = getNestedField(record, field);
                    return value != null ? value.toString() : "null";
                })
                .collect(Collectors.joining("|"));
    }

    /**
     * Execute with sorting - buffers all records, sorts, then outputs.
     */
    private void executeWithSort(Path filePath, PrintWriter writer) throws IOException {
        List<JsonNode> records = new ArrayList<>();

        // Read all matching records
        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                try {
                    JsonNode record = objectMapper.readTree(line);

                    if (filterExpression != null) {
                        if (!evaluator.evaluate(filterExpression, record)) {
                            continue;
                        }
                    }

                    records.add(record);
                } catch (Exception e) {
                    System.err.println("Error processing line " + lineNumber + ": " + e.getMessage());
                }
            }
        }

        // Sort records
        records.sort(createComparator());

        // Apply limit if specified
        int outputCount = (limit != null) ? Math.min(limit, records.size()) : records.size();

        // Output records
        for (int i = 0; i < outputCount; i++) {
            JsonNode outputRecord = projectFields(records.get(i));
            writer.println(objectMapper.writeValueAsString(outputRecord));
        }

        writer.flush();
    }

    /**
     * Create a comparator for sorting records.
     */
    private Comparator<JsonNode> createComparator() {
        Comparator<JsonNode> comparator = (a, b) -> {
            JsonNode fieldA = getNestedField(a, sortField);
            JsonNode fieldB = getNestedField(b, sortField);

            // Handle nulls - nulls sort last
            if (fieldA == null || fieldA.isNull()) {
                return (fieldB == null || fieldB.isNull()) ? 0 : 1;
            }
            if (fieldB == null || fieldB.isNull()) {
                return -1;
            }

            // Compare based on type
            int result;
            if (fieldA.isNumber() && fieldB.isNumber()) {
                result = Double.compare(fieldA.doubleValue(), fieldB.doubleValue());
            } else if (fieldA.isTextual() && fieldB.isTextual()) {
                result = fieldA.asText().compareTo(fieldB.asText());
            } else {
                // Fall back to string comparison
                result = fieldA.toString().compareTo(fieldB.toString());
            }

            return result;
        };

        if (sortOrder == Command.SortCommand.SortOrder.DESC) {
            return comparator.reversed();
        }
        return comparator;
    }

    /**
     * Execute in streaming mode (no sorting).
     */
    private void executeStreaming(Path filePath, PrintWriter writer) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;
            long outputCount = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                // Check limit
                if (limit != null && outputCount >= limit) {
                    break;
                }

                try {
                    JsonNode record = objectMapper.readTree(line);

                    if (filterExpression != null) {
                        if (!evaluator.evaluate(filterExpression, record)) {
                            continue;
                        }
                    }

                    JsonNode outputRecord = projectFields(record);
                    writer.println(objectMapper.writeValueAsString(outputRecord));
                    outputCount++;

                } catch (Exception e) {
                    System.err.println("Error processing line " + lineNumber + ": " + e.getMessage());
                }
            }
        }

        writer.flush();
    }

    /**
     * Project only specified fields from the record.
     */
    private JsonNode projectFields(JsonNode record) {
        if (outputFields == null || outputFields.isEmpty()) {
            return record;
        }

        ObjectNode result = objectMapper.createObjectNode();

        for (String field : outputFields) {
            JsonNode value = getNestedField(record, field);
            if (value != null) {
                setNestedField(result, field, value);
            }
        }

        return result;
    }

    /**
     * Get a potentially nested field from a JSON node using dot notation.
     */
    private JsonNode getNestedField(JsonNode node, String fieldPath) {
        String[] parts = fieldPath.split("\\.");
        JsonNode current = node;

        for (String part : parts) {
            if (current == null || !current.isObject()) {
                return null;
            }
            current = current.get(part);
        }

        return current;
    }

    /**
     * Set a potentially nested field in a JSON node using dot notation.
     */
    private void setNestedField(ObjectNode node, String fieldPath, JsonNode value) {
        String[] parts = fieldPath.split("\\.");
        ObjectNode current = node;

        for (int i = 0; i < parts.length - 1; i++) {
            String part = parts[i];
            JsonNode existing = current.get(part);
            if (existing == null || !existing.isObject()) {
                ObjectNode newNode = objectMapper.createObjectNode();
                current.set(part, newNode);
                current = newNode;
            } else {
                current = (ObjectNode) existing;
            }
        }

        current.set(parts[parts.length - 1], value);
    }
}
