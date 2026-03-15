package com.example.demo.storage;

import com.example.demo.lexer.TokenType;
import com.example.demo.model.Record;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * A thread-safe table implementation using ConcurrentHashMap for storing records.
 * This class provides atomic operations for inserting, updating, deleting, and querying records.
 * All operations are thread-safe and can be accessed concurrently from multiple threads.
 */
public class Table implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String name;
    private final ConcurrentHashMap<String, Record> records;
    private final AtomicLong recordCount;
    private final Set<String> columns;
    private transient List<Constraint> constraints;
    private transient Object columnLock = new Object();
    private final ConcurrentHashMap<String, Index> indexes;

    /**
     * Creates a new table with the specified name.
     *
     * @param name the name of the table
     */
    public Table(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Table name cannot be null or empty");
        }
        this.name = name;
        this.records = new ConcurrentHashMap<>();
        this.recordCount = new AtomicLong(0);
        this.columns = new HashSet<>();
        this.constraints = Collections.synchronizedList(new ArrayList<>());
        this.indexes = new ConcurrentHashMap<>();
    }

    /**
     * Re-initializes transient fields after deserialization.
     */
    private void readObject(java.io.ObjectInputStream in) throws java.io.IOException, ClassNotFoundException {
        in.defaultReadObject();
        this.columnLock = new Object();
        this.constraints = Collections.synchronizedList(new ArrayList<>());
        // Initialize indexes if null (for backward compatibility)
        try {
            java.lang.reflect.Field field = Table.class.getDeclaredField("indexes");
            field.setAccessible(true);
            if (field.get(this) == null) {
                field.set(this, new ConcurrentHashMap<String, Index>());
            }
        } catch (Exception e) {
            // Should not happen
        }
    }

    /**
     * Gets the name of this table.
     *
     * @return the table name
     */
    public String getName() {
        return name;
    }

    /**
     * Registers a new constraint for this table.
     *
     * @param description the human-readable constraint description
     * @param predicate the predicate that must hold for records
     */
    public void addConstraint(String description, Predicate<Record> predicate) {
        Objects.requireNonNull(description, "Constraint description cannot be null");
        Objects.requireNonNull(predicate, "Constraint predicate cannot be null");
        constraints.add(new Constraint(description, predicate));
    }

    /**
     * Returns the list of constraint descriptions for this table.
     *
     * @return the list of constraint descriptions
     */
    public List<String> getConstraintDescriptions() {
        synchronized (constraints) {
            return constraints.stream()
                    .map(constraint -> constraint.description)
                    .collect(Collectors.toList());
        }
    }

    /**
     * Inserts a new record into the table.
     * If a record with the same ID already exists, it will be replaced.
     *
     * @param record the record to insert
     * @return the previous record associated with the ID, or null if there was no previous record
     */
    public Record insert(Record record) {
        Objects.requireNonNull(record, "Record cannot be null");

        validateConstraints(record);

        // Update columns schema
        synchronized (columnLock) {
            columns.addAll(record.getFields().keySet());
        }

        Record previous = records.put(record.getId(), record);
        if (previous == null) {
            recordCount.incrementAndGet();
        }

        // Update indexes
        for (Index index : indexes.values()) {
            if (previous != null) {
                index.updateRecord(previous, record);
            } else {
                index.addRecord(record);
            }
        }

        return previous;
    }

    /**
     * Inserts a record only if no record with the same ID exists.
     *
     * @param record the record to insert
     * @return true if the record was inserted, false if a record with the same ID already exists
     */
    public boolean insertIfAbsent(Record record) {
        Objects.requireNonNull(record, "Record cannot be null");

        validateConstraints(record);

        // Update columns schema
        synchronized (columnLock) {
            columns.addAll(record.getFields().keySet());
        }

        Record previous = records.putIfAbsent(record.getId(), record);
        if (previous == null) {
            recordCount.incrementAndGet();
            return true;
        }
        return false;
    }

    /**
     * Updates an existing record.
     *
     * @param record the record with updated values
     * @return true if the record was updated, false if no record with the ID exists
     */
    public boolean update(Record record) {
        Objects.requireNonNull(record, "Record cannot be null");

        if (!records.containsKey(record.getId())) {
            return false;
        }

        validateConstraints(record);

        // Update columns schema
        synchronized (columnLock) {
            columns.addAll(record.getFields().keySet());
        }

        records.put(record.getId(), record);
        return true;
    }

    /**
     * Updates a record only if the current value matches the expected value.
     * This provides atomic compare-and-set semantics.
     *
     * @param id the ID of the record to update
     * @param expected the expected current record
     * @param newValue the new record value
     * @return true if the update was successful
     */
    public boolean compareAndSet(String id, Record expected, Record newValue) {
        Objects.requireNonNull(id, "ID cannot be null");
        Objects.requireNonNull(newValue, "New value cannot be null");

        validateConstraints(newValue);

        boolean replaced = records.replace(id, expected, newValue);
        if (replaced) {
            synchronized (columnLock) {
                columns.addAll(newValue.getFields().keySet());
            }
        }
        return replaced;
    }

    /**
     * Updates all records that match the given predicate using provided field updates.
     *
     * @param predicate the predicate to match records for update
     * @param updatedFields the fields to update on matched records
     * @return the number of records updated
     */
    public int updateIf(Predicate<Record> predicate, Map<String, Object> updatedFields) {
        Objects.requireNonNull(predicate, "Predicate cannot be null");
        Objects.requireNonNull(updatedFields, "Updated fields cannot be null");

        Map<String, Record> targets = new LinkedHashMap<>();
        records.forEach((id, record) -> {
            if (predicate.test(record)) {
                targets.put(id, record);
            }
        });

        if (targets.isEmpty()) {
            return 0;
        }

        Map<String, Record> replacements = new LinkedHashMap<>();
        for (Map.Entry<String, Record> entry : targets.entrySet()) {
            Record updatedRecord = entry.getValue().withFields(updatedFields);
            validateConstraints(updatedRecord);
            replacements.put(entry.getKey(), updatedRecord);
        }

        AtomicInteger updatedCount = new AtomicInteger(0);
        replacements.forEach((id, updatedRecord) -> {
            Record original = targets.get(id);
            if (records.replace(id, original, updatedRecord)) {
                updatedCount.incrementAndGet();
                // Update indexes
                for (Index index : indexes.values()) {
                    index.updateRecord(original, updatedRecord);
                }
            }
        });

        if (updatedCount.get() > 0) {
            synchronized (columnLock) {
                columns.addAll(updatedFields.keySet());
            }
        }

        return updatedCount.get();
    }

    /**
     * Deletes a record by ID.
     *
     * @param id the ID of the record to delete
     * @return the deleted record, or null if no record was found
     */
    public Record delete(String id) {
        Objects.requireNonNull(id, "ID cannot be null");

        Record removed = records.remove(id);
        if (removed != null) {
            recordCount.decrementAndGet();
            // Update indexes
            for (Index index : indexes.values()) {
                index.removeRecord(removed);
            }
        }
        return removed;
    }

    /**
     * Deletes all records that match the given predicate.
     *
     * @param predicate the predicate to match records for deletion
     * @return the number of records deleted
     */
    public int deleteIf(Predicate<Record> predicate) {
        Objects.requireNonNull(predicate, "Predicate cannot be null");

        int[] count = {0};
        records.entrySet().removeIf(entry -> {
            if (predicate.test(entry.getValue())) {
                count[0]++;
                // Update indexes
                for (Index index : indexes.values()) {
                    index.removeRecord(entry.getValue());
                }
                return true;
            }
            return false;
        });

        if (count[0] > 0) {
            recordCount.addAndGet(-count[0]);
        }
        return count[0];
    }

    /**
     * Finds a record by ID.
     *
     * @param id the ID of the record to find
     * @return the record, or null if not found
     */
    public Record findById(String id) {
        Objects.requireNonNull(id, "ID cannot be null");
        return records.get(id);
    }

    /**
     * Checks if a record with the given ID exists.
     *
     * @param id the ID to check
     * @return true if a record with the ID exists
     */
    public boolean exists(String id) {
        Objects.requireNonNull(id, "ID cannot be null");
        return records.containsKey(id);
    }

    /**
     * Finds all records that match the given predicate.
     *
     * @param predicate the predicate to match records
     * @return a list of matching records
     */
    public List<Record> find(Predicate<Record> predicate) {
        Objects.requireNonNull(predicate, "Predicate cannot be null");

        return records.values().stream()
                .filter(predicate)
                .collect(Collectors.toList());
    }

    /**
     * Counts all records that match the given predicate.
     *
     * @param predicate the predicate to match records
     * @return the count of matching records
     */
    public long count(Predicate<Record> predicate) {
        Objects.requireNonNull(predicate, "Predicate cannot be null");

        return records.values().stream()
                .filter(predicate)
                .count();
    }

    /**
     * Finds all records in the table.
     * Returns a snapshot of the current state of the table.
     *
     * @return a list of all records
     */
    public List<Record> findAll() {
        return new ArrayList<>(records.values());
    }

    /**
     * Creates an index on the specified field.
     *
     * @param fieldName the name of the field to index
     * @return the created index
     * @throws IllegalArgumentException if index already exists or fieldName is invalid
     */
    public Index createIndex(String fieldName) {
        Objects.requireNonNull(fieldName, "Field name cannot be null");
        String normalizedField = fieldName.trim().toLowerCase();

        if (indexes.containsKey(normalizedField)) {
            throw new IllegalArgumentException("Index already exists on field '" + fieldName + "'");
        }

        Index index = new Index(name, fieldName);
        // Build index from existing records
        index.rebuild(records.values());
        indexes.put(normalizedField, index);
        return index;
    }

    /**
     * Gets an index by field name.
     *
     * @param fieldName the name of the field
     * @return the index, or null if not found
     */
    public Index getIndex(String fieldName) {
        if (fieldName == null) {
            return null;
        }
        return indexes.get(fieldName.trim().toLowerCase());
    }

    /**
     * Checks if an index exists on the specified field.
     *
     * @param fieldName the name of the field
     * @return true if an index exists on the field
     */
    public boolean hasIndex(String fieldName) {
        if (fieldName == null) {
            return false;
        }
        return indexes.containsKey(fieldName.trim().toLowerCase());
    }

    /**
     * Gets all indexes defined on this table.
     *
     * @return a list of all indexes
     */
    public List<Index> getIndexes() {
        return new ArrayList<>(indexes.values());
    }

    /**
     * Removes an index from the specified field.
     *
     * @param fieldName the name of the field
     * @return true if the index was removed, false if it didn't exist
     */
    public boolean removeIndex(String fieldName) {
        if (fieldName == null) {
            return false;
        }
        return indexes.remove(fieldName.trim().toLowerCase()) != null;
    }

    /**
     * Truncates the table by removing all records in a single operation.
     * This is more efficient than deleteIf with a true predicate as it
     * performs a table-level clear operation.
     * Note: This operation also clears all indexes.
     *
     * @return the number of records that were deleted
     */
    public long truncate() {
        long count = recordCount.get();
        records.clear();
        recordCount.set(0);

        // Clear all indexes
        for (Index index : indexes.values()) {
            index.rebuild(java.util.Collections.emptyList());
        }

        return count;
    }

    /**
     * Finds records using an index if available, otherwise falls back to full scan.
     *
     * @param fieldName the field to search on
     * @param value the value to compare
     * @param operator the comparison operator (EQUALS, GREATER_THAN, LESS_THAN, etc.)
     * @return a list of matching records
     */
    public List<Record> findByFieldWithIndex(String fieldName, Object value, TokenType operator) {
        Index index = getIndex(fieldName);
        if (index != null) {
            // Use index for faster lookup
            Set<String> matchingIds = new HashSet<>();
            switch (operator) {
                case EQUALS:
                    matchingIds = index.findByValue(value);
                    break;
                case GREATER_THAN:
                    matchingIds = index.findByValueGreaterThan(value);
                    break;
                case LESS_THAN:
                    matchingIds = index.findByValueLessThan(value);
                    break;
                case GREATER_THAN_OR_EQUAL:
                    matchingIds = index.findByValueGreaterThanOrEqual(value);
                    break;
                case LESS_THAN_OR_EQUAL:
                    matchingIds = index.findByValueLessThanOrEqual(value);
                    break;
                case NOT_EQUAL:
                    matchingIds = index.findByValueNotEqual(value);
                    break;
                default:
                    // Fall back to full scan for unsupported operators
                    return findByField(fieldName, value);
            }
            List<Record> results = new ArrayList<>();
            for (String id : matchingIds) {
                Record record = records.get(id);
                if (record != null) {
                    results.add(record);
                }
            }
            return results;
        } else {
            // Fall back to full scan
            return findByField(fieldName, value);
        }
    }

    /**
     * Finds records where a field equals a specific value.
     *
     * @param fieldName the name of the field
     * @param value the value to match
     * @return a list of matching records
     */
    public List<Record> findByField(String fieldName, Object value) {
        Objects.requireNonNull(fieldName, "Field name cannot be null");

        return records.values().stream()
                .filter(record -> Objects.equals(record.getField(fieldName), value))
                .collect(Collectors.toList());
    }

    /**
     * Finds records where a field value is greater than a specific value.
     * Only works for Comparable values.
     *
     * @param fieldName the name of the field
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a list of matching records
     */
    @SuppressWarnings("unchecked")
    public <T> List<Record> findByFieldGreaterThan(String fieldName, T value) {
        Objects.requireNonNull(fieldName, "Field name cannot be null");
        if (!(value instanceof Comparable)) {
            throw new IllegalArgumentException("Value must be Comparable");
        }

        return records.values().stream()
                .filter(record -> {
                    Object fieldValue = record.getField(fieldName);
                    if (fieldValue instanceof Comparable && fieldValue.getClass().equals(value.getClass())) {
                        return ((Comparable<T>) fieldValue).compareTo(value) > 0;
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    /**
     * Finds records where a field value is less than a specific value.
     * Only works for Comparable values.
     *
     * @param fieldName the name of the field
     * @param value the value to compare against
     * @param <T> the type of the value (must be Comparable)
     * @return a list of matching records
     */
    @SuppressWarnings("unchecked")
    public <T> List<Record> findByFieldLessThan(String fieldName, T value) {
        Objects.requireNonNull(fieldName, "Field name cannot be null");
        if (!(value instanceof Comparable)) {
            throw new IllegalArgumentException("Value must be Comparable");
        }

        return records.values().stream()
                .filter(record -> {
                    Object fieldValue = record.getField(fieldName);
                    if (fieldValue instanceof Comparable && fieldValue.getClass().equals(value.getClass())) {
                        return ((Comparable<T>) fieldValue).compareTo(value) < 0;
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    /**
     * Gets the number of records in this table.
     *
     * @return the record count
     */
    public long count() {
        return recordCount.get();
    }

    /**
     * Checks if the table is empty.
     *
     * @return true if the table has no records
     */
    public boolean isEmpty() {
        return records.isEmpty();
    }

    /**
     * Clears all records from the table.
     */
    public void clear() {
        int size = records.size();
        records.clear();
        recordCount.addAndGet(-size);
    }

    /**
     * Gets the set of column names that have been seen in this table.
     *
     * @return an unmodifiable set of column names
     */
    public Set<String> getColumns() {
        synchronized (columnLock) {
            return Collections.unmodifiableSet(new HashSet<>(columns));
        }
    }

    /**
     * Gets all record IDs in this table.
     *
     * @return a set of all record IDs
     */
    public Set<String> getIds() {
        return new HashSet<>(records.keySet());
    }

    /**
     * Validates the record against all registered constraints.
     *
     * @param record the record to validate
     */
    private void validateConstraints(Record record) {
        String violation = getConstraintViolation(record);
        if (violation != null) {
            throw new IllegalArgumentException("Constraint violation on " + name + ": " + violation);
        }
    }

    /**
     * Checks constraints without throwing, returning the first violation message.
     *
     * @param record the record to validate
     * @return violation description or null if all constraints pass
     */
    private String getConstraintViolation(Record record) {
        synchronized (constraints) {
            for (Constraint constraint : constraints) {
                if (!constraint.predicate.test(record)) {
                    return constraint.description;
                }
            }
        }
        return null;
    }

    /**
     * Checks whether a record satisfies all constraints.
     *
     * @param record the record to validate
     * @return true if all constraints pass
     */
    private boolean constraintsSatisfied(Record record) {
        return getConstraintViolation(record) == null;
    }

    @Override
    public String toString() {
        return "Table{name='" + name + "', recordCount=" + recordCount.get() +
                ", columns=" + getColumns() + '}';
    }

    private static final class Constraint {
        private final String description;
        private final Predicate<Record> predicate;

        private Constraint(String description, Predicate<Record> predicate) {
            this.description = description;
            this.predicate = predicate;
        }
    }
}

