package com.example.demo.storage;

import com.example.demo.model.Record;
import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * An index for a table field that maps field values to record IDs.
 * This enables faster lookups when filtering records by indexed fields.
 */
public class Index implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String tableName;
    private final String fieldName;
    private final ConcurrentHashMap<Object, Set<String>> valueToIds;

    /**
     * Creates a new index for the specified table and field.
     *
     * @param tableName the name of the table
     * @param fieldName the name of the field to index
     */
    public Index(String tableName, String fieldName) {
        if (tableName == null || tableName.trim().isEmpty()) {
            throw new IllegalArgumentException("Table name cannot be null or empty");
        }
        if (fieldName == null || fieldName.trim().isEmpty()) {
            throw new IllegalArgumentException("Field name cannot be null or empty");
        }
        this.tableName = tableName;
        this.fieldName = fieldName;
        this.valueToIds = new ConcurrentHashMap<>();
    }

    /**
     * Gets the name of the table this index belongs to.
     *
     * @return the table name
     */
    public String getTableName() {
        return tableName;
    }

    /**
     * Gets the name of the field this index is on.
     *
     * @return the field name
     */
    public String getFieldName() {
        return fieldName;
    }

    /**
     * Adds a record to the index.
     *
     * @param record the record to add
     */
    public void addRecord(Record record) {
        if (record == null) {
            return;
        }
        Object value = record.getField(fieldName);
        if (value != null) {
            valueToIds.computeIfAbsent(value, k -> ConcurrentHashMap.newKeySet()).add(record.getId());
        }
    }

    /**
     * Removes a record from the index.
     *
     * @param record the record to remove
     */
    public void removeRecord(Record record) {
        if (record == null) {
            return;
        }
        Object value = record.getField(fieldName);
        if (value != null) {
            Set<String> ids = valueToIds.get(value);
            if (ids != null) {
                ids.remove(record.getId());
                if (ids.isEmpty()) {
                    valueToIds.remove(value);
                }
            }
        }
    }

    /**
     * Updates a record in the index (removes old values, adds new values).
     *
     * @param oldRecord the old record state
     * @param newRecord the new record state
     */
    public void updateRecord(Record oldRecord, Record newRecord) {
        removeRecord(oldRecord);
        addRecord(newRecord);
    }

    /**
     * Rebuilds the index from all records in the table.
     *
     * @param records all records in the table
     */
    public void rebuild(Collection<Record> records) {
        valueToIds.clear();
        for (Record record : records) {
            addRecord(record);
        }
    }

    /**
     * Finds record IDs that match a specific value.
     *
     * @param value the value to search for
     * @return a set of record IDs, or empty set if no matches
     */
    public Set<String> findByValue(Object value) {
        Set<String> ids = valueToIds.get(value);
        return ids != null ? new HashSet<>(ids) : new HashSet<>();
    }

    /**
     * Finds record IDs where the field value is greater than the given value.
     *
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a set of record IDs
     */
    @SuppressWarnings("unchecked")
    public <T> Set<String> findByValueGreaterThan(T value) {
        if (!(value instanceof Comparable)) {
            return new HashSet<>();
        }

        Set<String> result = new HashSet<>();
        for (Map.Entry<Object, Set<String>> entry : valueToIds.entrySet()) {
            Object key = entry.getKey();
            if (key instanceof Comparable && key.getClass().equals(value.getClass())) {
                if (((Comparable<T>) key).compareTo(value) > 0) {
                    result.addAll(entry.getValue());
                }
            }
        }
        return result;
    }

    /**
     * Finds record IDs where the field value is less than the given value.
     *
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a set of record IDs
     */
    @SuppressWarnings("unchecked")
    public <T> Set<String> findByValueLessThan(T value) {
        if (!(value instanceof Comparable)) {
            return new HashSet<>();
        }

        Set<String> result = new HashSet<>();
        for (Map.Entry<Object, Set<String>> entry : valueToIds.entrySet()) {
            Object key = entry.getKey();
            if (key instanceof Comparable && key.getClass().equals(value.getClass())) {
                if (((Comparable<T>) key).compareTo(value) < 0) {
                    result.addAll(entry.getValue());
                }
            }
        }
        return result;
    }

    /**
     * Finds record IDs where the field value is greater than or equal to the given value.
     *
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a set of record IDs
     */
    @SuppressWarnings("unchecked")
    public <T> Set<String> findByValueGreaterThanOrEqual(T value) {
        if (!(value instanceof Comparable)) {
            return new HashSet<>();
        }

        Set<String> result = new HashSet<>();
        for (Map.Entry<Object, Set<String>> entry : valueToIds.entrySet()) {
            Object key = entry.getKey();
            if (key instanceof Comparable && key.getClass().equals(value.getClass())) {
                if (((Comparable<T>) key).compareTo(value) >= 0) {
                    result.addAll(entry.getValue());
                }
            }
        }
        return result;
    }

    /**
     * Finds record IDs where the field value is less than or equal to the given value.
     *
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a set of record IDs
     */
    @SuppressWarnings("unchecked")
    public <T> Set<String> findByValueLessThanOrEqual(T value) {
        if (!(value instanceof Comparable)) {
            return new HashSet<>();
        }

        Set<String> result = new HashSet<>();
        for (Map.Entry<Object, Set<String>> entry : valueToIds.entrySet()) {
            Object key = entry.getKey();
            if (key instanceof Comparable && key.getClass().equals(value.getClass())) {
                if (((Comparable<T>) key).compareTo(value) <= 0) {
                    result.addAll(entry.getValue());
                }
            }
        }
        return result;
    }

    /**
     * Finds record IDs where the field value is not equal to the given value.
     *
     * @param value the value to compare against
     * @return a set of record IDs
     */
    public Set<String> findByValueNotEqual(Object value) {
        Set<String> result = new HashSet<>();
        for (Map.Entry<Object, Set<String>> entry : valueToIds.entrySet()) {
            if (!Objects.equals(entry.getKey(), value)) {
                result.addAll(entry.getValue());
            }
        }
        return result;
    }

    /**
     * Gets all unique values in the index.
     *
     * @return a set of all indexed values
     */
    public Set<Object> getAllValues() {
        return new HashSet<>(valueToIds.keySet());
    }

    /**
     * Gets the number of unique values in the index.
     *
     * @return the count of unique values
     */
    public int getValueCount() {
        return valueToIds.size();
    }

    /**
     * Gets the total number of record IDs indexed.
     *
     * @return the total count of indexed entries
     */
    public int getTotalEntries() {
        int count = 0;
        for (Set<String> ids : valueToIds.values()) {
            count += ids.size();
        }
        return count;
    }

    @Override
    public String toString() {
        return "Index{table='" + tableName + "', field='" + fieldName +
                "', values=" + valueToIds.size() + ", entries=" + getTotalEntries() + '}';
    }
}

