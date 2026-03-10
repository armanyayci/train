package com.example.demo.model;


import java.io.Serializable;
import java.util.*;

/**
 * Represents a record (row) in a database table.
 * Each record has a unique ID and a map of field name to value pairs.
 * This class is immutable - all modification operations return a new Record.
 */
public final class Record implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private final Map<String, Object> fields;

    /**
     * Creates a new record with a randomly generated UUID.
     */
    public Record() {
        this.id = UUID.randomUUID().toString();
        this.fields = new HashMap<>();
    }

    /**
     * Creates a new record with the specified ID.
     *
     * @param id the unique identifier for this record
     */
    public Record(String id) {
        this.id = Objects.requireNonNull(id, "Record ID cannot be null");
        this.fields = new HashMap<>();
    }

    /**
     * Creates a new record with the specified ID and fields.
     *
     * @param id the unique identifier for this record
     * @param fields the field name to value mappings
     */
    public Record(String id, Map<String, Object> fields) {
        this.id = Objects.requireNonNull(id, "Record ID cannot be null");
        this.fields = new HashMap<>(Objects.requireNonNull(fields, "Fields cannot be null"));
    }

    /**
     * Private constructor for creating modified copies.
     */
    private Record(String id, Map<String, Object> fields, boolean copy) {
        this.id = id;
        this.fields = copy ? new HashMap<>(fields) : fields;
    }

    /**
     * Gets the unique identifier for this record.
     *
     * @return the record ID
     */
    public String getId() {
        return id;
    }

    /**
     * Gets the value of a field.
     *
     * @param fieldName the name of the field
     * @return the field value, or null if the field doesn't exist
     */
    public Object getField(String fieldName) {
        return fields.get(fieldName);
    }

    /**
     * Gets the value of a field as a specific type.
     *
     * @param fieldName the name of the field
     * @param type the expected type of the field
     * @param <T> the type parameter
     * @return the field value cast to the specified type, or null if not found or wrong type
     */
    @SuppressWarnings("unchecked")
    public <T> T getField(String fieldName, Class<T> type) {
        Object value = fields.get(fieldName);
        if (value != null && type.isInstance(value)) {
            return (T) value;
        }
        return null;
    }

    /**
     * Gets an unmodifiable view of all fields.
     *
     * @return an unmodifiable map of field names to values
     */
    public Map<String, Object> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    /**
     * Checks if a field exists in this record.
     *
     * @param fieldName the name of the field
     * @return true if the field exists
     */
    public boolean hasField(String fieldName) {
        return fields.containsKey(fieldName);
    }

    /**
     * Creates a new record with an additional field.
     *
     * @param fieldName the name of the field to add
     * @param value the value of the field
     * @return a new Record with the field added
     */
    public Record withField(String fieldName, Object value) {
        Record newRecord = new Record(this.id, this.fields, true);
        newRecord.fields.put(fieldName, value);
        return newRecord;
    }

    /**
     * Creates a new record with multiple additional fields.
     *
     * @param newFields the fields to add
     * @return a new Record with the fields added
     */
    public Record withFields(Map<String, Object> newFields) {
        Record newRecord = new Record(this.id, this.fields, true);
        newRecord.fields.putAll(newFields);
        return newRecord;
    }

    /**
     * Creates a new record without a specific field.
     *
     * @param fieldName the name of the field to remove
     * @return a new Record without the specified field
     */
    public Record withoutField(String fieldName) {
        Record newRecord = new Record(this.id, this.fields, true);
        newRecord.fields.remove(fieldName);
        return newRecord;
    }

    /**
     * Gets the number of fields in this record.
     *
     * @return the number of fields
     */
    public int size() {
        return fields.size();
    }

    /**
     * Checks if this record is empty (has no fields).
     *
     * @return true if the record has no fields
     */
    public boolean isEmpty() {
        return fields.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Record record = (Record) o;
        return Objects.equals(id, record.id) &&
                Objects.equals(fields, record.fields);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, fields);
    }

    @Override
    public String toString() {
        return "Record{id='" + id + "', fields=" + fields + '}';
    }

    /**
     * Creates a builder for constructing a new record.
     *
     * @return a new RecordBuilder
     */
    public static RecordBuilder builder() {
        return new RecordBuilder();
    }

    /**
     * Creates a builder initialized with this record's data.
     *
     * @return a new RecordBuilder initialized with this record
     */
    public RecordBuilder toBuilder() {
        return new RecordBuilder(this);
    }

    /**
     * Builder class for constructing Record instances.
     */
    public static class RecordBuilder {
        private String id;
        private final Map<String, Object> fields = new HashMap<>();

        /**
         * Creates a new builder with a random UUID.
         */
        public RecordBuilder() {
            this.id = UUID.randomUUID().toString();
        }

        /**
         * Creates a new builder initialized from an existing record.
         *
         * @param record the record to copy from
         */
        public RecordBuilder(Record record) {
            this.id = record.id;
            this.fields.putAll(record.fields);
        }

        /**
         * Sets the ID for the record.
         *
         * @param id the unique identifier
         * @return this builder
         */
        public RecordBuilder id(String id) {
            this.id = Objects.requireNonNull(id, "ID cannot be null");
            return this;
        }

        /**
         * Adds a field to the record.
         *
         * @param name the field name
         * @param value the field value
         * @return this builder
         */
        public RecordBuilder field(String name, Object value) {
            this.fields.put(name, value);
            return this;
        }

        /**
         * Adds all fields from a map.
         *
         * @param fields the fields to add
         * @return this builder
         */
        public RecordBuilder fields(Map<String, Object> fields) {
            this.fields.putAll(fields);
            return this;
        }

        /**
         * Builds the record.
         *
         * @return a new Record instance
         */
        public Record build() {
            return new Record(id, fields);
        }
    }
}

