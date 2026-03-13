package com.example.demo.parser;


import com.example.demo.model.Record;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Represents the result of a parse operation.
 * Contains success/error status, a message, and optionally the affected record(s).
 */
public final class ParseResult {
    private final boolean success;
    private final String message;
    private final Record record;
    private final List<Record> records;
    private final Map<Object, Long> groupedCounts;
    private final int affectedCount;
    private final Double aggregateValue;

    /**
     * Private constructor - use factory methods.
     */
    private ParseResult(boolean success, String message, Record record, List<Record> records, Map<Object, Long> groupedCounts, int affectedCount, Double aggregateValue) {
        this.success = success;
        this.message = Objects.requireNonNull(message, "Message cannot be null");
        this.record = record;
        this.records = records != null ? records : Collections.emptyList();
        this.groupedCounts = groupedCounts != null ? groupedCounts : Collections.emptyMap();
        this.affectedCount = affectedCount;
        this.aggregateValue = aggregateValue;
    }

    /**
     * Creates a successful result with a message.
     *
     * @param message the success message
     * @return a successful ParseResult
     */
    public static ParseResult success(String message) {
        return new ParseResult(true, message, null, null, null, 0, null);
    }

    /**
     * Creates a successful result with a message and affected record.
     *
     * @param message the success message
     * @param record the affected record
     * @return a successful ParseResult
     */
    public static ParseResult success(String message, Record record) {
        return new ParseResult(true, message, record, null, null, 1, null);
    }

    /**
     * Creates a successful result with multiple records.
     *
     * @param message the success message
     * @param records the list of records
     * @return a successful ParseResult
     */
    public static ParseResult success(String message, List<Record> records) {
        return new ParseResult(true, message, null, records, null, records.size(), null);
    }

    /**
     * Creates a successful result with grouped counts.
     *
     * @param message the success message
     * @param groupedCounts the map of grouped counts
     * @return a successful ParseResult
     */
    public static ParseResult grouped(String message, Map<Object, Long> groupedCounts) {
        return new ParseResult(true, message, null, null, groupedCounts, 0, null);
    }

    /**
     * Creates a successful result with multiple affected records.
     *
     * @param message the success message
     * @param affectedCount the number of affected records
     * @return a successful ParseResult
     */
    public static ParseResult success(String message, int affectedCount) {
        return new ParseResult(true, message, null, null, null, affectedCount, null);
    }

    /**
     * Creates a successful result with an aggregate value.
     *
     * @param message the success message
     * @param aggregateValue the calculated aggregate value
     * @return a successful ParseResult
     */
    public static ParseResult success(String message, Double aggregateValue) {
        return new ParseResult(true, message, null, null, null, 0, aggregateValue);
    }

    /**
     * Creates an error result with a message.
     *
     * @param message the error message
     * @return an error ParseResult
     */
    public static ParseResult error(String message) {
        return new ParseResult(false, message, null, null, null, 0, null);
    }

    /**
     * Checks if the parse operation was successful.
     *
     * @return true if successful
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * Checks if the parse operation failed.
     *
     * @return true if failed
     */
    public boolean isError() {
        return !success;
    }

    /**
     * Gets the result message.
     *
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Gets the affected record, if any.
     *
     * @return the record, or null if no single record was affected
     */
    public Record getRecord() {
        return record;
    }

    /**
     * Gets the list of records (for FETCH operations).
     *
     * @return an unmodifiable list of records, or empty list if none
     */
    public List<Record> getRecords() {
        return records;
    }

    /**
     * Gets the map of grouped counts.
     *
     * @return an unmodifiable map of grouped counts
     */
    public Map<Object, Long> getGroupedCounts() {
        return Collections.unmodifiableMap(groupedCounts);
    }

    /**
     * Gets the number of affected records.
     *
     * @return the count of affected records
     */
    public int getAffectedCount() {
        return affectedCount;
    }

    /**
     * Gets the calculated aggregate value.
     *
     * @return the aggregate value, or null if not an aggregate operation
     */
    public Double getAggregateValue() {
        return aggregateValue;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("ParseResult{success=").append(success);
        sb.append(", message='").append(message).append('\'');
        if (record != null) {
            sb.append(", record=").append(record.getId());
        }
        if (!records.isEmpty()) {
            sb.append(", records=").append(records.size());
        }
        if (affectedCount > 0) {
            sb.append(", affectedCount=").append(affectedCount);
        }
        sb.append('}');
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ParseResult that = (ParseResult) o;
        return success == that.success &&
                affectedCount == that.affectedCount &&
                Objects.equals(message, that.message) &&
                Objects.equals(record, that.record) &&
                Objects.equals(records, that.records);
    }

    @Override
    public int hashCode() {
        return Objects.hash(success, message, record, records, affectedCount);
    }
}
