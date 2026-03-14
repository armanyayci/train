package com.example.demo.storage;


import java.io.*;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A thread-safe database that manages multiple tables.
 * This class provides a central registry for all tables in the database.
 */
public class Database implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String name;
    private ConcurrentHashMap<String, Table> tables;
    private final AtomicLong commandsExecuted = new AtomicLong(0);
    private final java.util.Deque<CommandHistoryEntry> commandHistory = new java.util.ArrayDeque<>();
    private Long lastBackupTimestamp = null;
    private final Transaction transaction = new Transaction();
    private final Map<String, NamedQuery> namedQueries = new ConcurrentHashMap<>();
    private final AutoBackupScheduler autoBackupScheduler = new AutoBackupScheduler(this);

    /**
     * Creates a new database with the specified name.
     *
     * @param name the name of the database
     */
    public Database(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Database name cannot be null or empty");
        }
        this.name = name;
        this.tables = new ConcurrentHashMap<>();
    }

    // ==================== Auto Backup Methods ====================

    /**
     * Starts the automatic backup scheduler.
     * Backups are created every 30 seconds in the auto_backups directory.
     * Auto-backup files older than 30 minutes are automatically deleted.
     */
    public void startAutoBackup() {
        autoBackupScheduler.start();
    }

    /**
     * Stops the automatic backup scheduler.
     */
    public void stopAutoBackup() {
        autoBackupScheduler.stop();
    }

    /**
     * Checks if automatic backup is running.
     *
     * @return true if auto backup is enabled
     */
    public boolean isAutoBackupRunning() {
        return autoBackupScheduler.isRunning();
    }

    /**
     * Backs up the database to a file.
     *
     * @param fileName the name of the file to save to
     * @throws IOException if an I/O error occurs
     */
    public void backup(String fileName) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(fileName))) {
            oos.writeObject(this.tables);
            this.lastBackupTimestamp = System.currentTimeMillis();
        }
    }

    /**
     * Increments the total count of commands executed.
     */
    public void incrementCommandsExecuted() {
        commandsExecuted.incrementAndGet();
    }

    /**
     * Gets the total count of commands executed.
     *
     * @return the command count
     */
    public long getCommandsExecuted() {
        return commandsExecuted.get();
    }

    /**
     * Gets the timestamp of the last successful backup.
     *
     * @return the last backup timestamp, or null if no backup has been performed
     */
    public Long getLastBackupTimestamp() {
        return lastBackupTimestamp;
    }

    /**
     * Records a command into history for debugging and support.
     *
     * @param command the raw command string
     */
    public void recordCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            return;
        }
        String trimmed = command.trim();
        String upper = trimmed.toUpperCase();
        String entityType = parseEntityTypeFromCommand(upper, trimmed);

        synchronized (commandHistory) {
            commandHistory.addFirst(new CommandHistoryEntry(trimmed, entityType));
            while (commandHistory.size() > 200) {
                commandHistory.removeLast();
            }
        }
    }

    /**
     * Returns the recent command history, optionally filtered by entity type.
     *
     * @param entityType the entity type to filter on (case-insensitive), or null for all
     * @param count the maximum number of entries to return
     * @return the list of history entries, most recent first
     */
    public java.util.List<CommandHistoryEntry> getCommandHistory(String entityType, int count) {
        int limit = Math.max(0, count);
        String normalized = entityType != null ? entityType.trim().toUpperCase() : null;
        java.util.List<CommandHistoryEntry> results = new java.util.ArrayList<>();

        synchronized (commandHistory) {
            for (CommandHistoryEntry entry : commandHistory) {
                if (results.size() >= limit) {
                    break;
                }
                if (normalized == null || normalized.isEmpty()) {
                    results.add(entry);
                } else if (entry.entityType != null && entry.entityType.equalsIgnoreCase(normalized)) {
                    results.add(entry);
                }
            }
        }
        return results;
    }

    /**
     * Restores the database from a backup file.
     *
     * @param fileName the name of the file to load from
     * @throws IOException if an I/O error occurs
     * @throws ClassNotFoundException if the class of a serialized object cannot be found
     */
    @SuppressWarnings("unchecked")
    public void restore(String fileName) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(fileName))) {
            this.tables = (ConcurrentHashMap<String, Table>) ois.readObject();
        }
    }

    /**
     * Gets the name of this database.
     *
     * @return the database name
     */
    public String getName() {
        return name;
    }

    /**
     * Creates a new table with the specified name.
     *
     * @param tableName the name of the table to create
     * @return the created table
     * @throws IllegalStateException if a table with the same name already exists
     */
    public Table createTable(String tableName) {
        Objects.requireNonNull(tableName, "Table name cannot be null");

        Table table = new Table(tableName);
        Table existing = tables.putIfAbsent(tableName.toLowerCase(), table);

        if (existing != null) {
            throw new IllegalStateException("Table '" + tableName + "' already exists");
        }

        return table;
    }

    /**
     * Gets a table by name (case-insensitive).
     *
     * @param tableName the name of the table
     * @return the table, or null if not found
     */
    public Table getTable(String tableName) {
        Objects.requireNonNull(tableName, "Table name cannot be null");
        return tables.get(tableName.toLowerCase());
    }

    /**
     * Gets a table by name, creating it if it doesn't exist.
     *
     * @param tableName the name of the table
     * @return the existing or newly created table
     */
    public Table getOrCreateTable(String tableName) {
        Objects.requireNonNull(tableName, "Table name cannot be null");

        return tables.computeIfAbsent(tableName.toLowerCase(), name -> new Table(name));
    }

    /**
     * Drops a table by name.
     *
     * @param tableName the name of the table to drop
     * @return true if the table was dropped, false if it didn't exist
     */
    public boolean dropTable(String tableName) {
        Objects.requireNonNull(tableName, "Table name cannot be null");
        return tables.remove(tableName.toLowerCase()) != null;
    }

    /**
     * Checks if a table exists.
     *
     * @param tableName the name of the table
     * @return true if the table exists
     */
    public boolean hasTable(String tableName) {
        Objects.requireNonNull(tableName, "Table name cannot be null");
        return tables.containsKey(tableName.toLowerCase());
    }

    /**
     * Gets all table names in this database.
     *
     * @return a set of table names
     */
    public java.util.Set<String> getTableNames() {
        return Collections.unmodifiableSet(tables.keySet());
    }

    /**
     * Gets all tables in this database.
     *
     * @return an unmodifiable map of table names to tables
     */
    public Map<String, Table> getTables() {
        return Collections.unmodifiableMap(new java.util.HashMap<>(tables));
    }

    /**
     * Gets the number of tables in this database.
     *
     * @return the table count
     */
    public int getTableCount() {
        return tables.size();
    }

    /**
     * Clears all tables from this database.
     */
    public void clear() {
        tables.clear();
    }

    private String parseEntityTypeFromCommand(String upperCommand, String originalCommand) {
        String trimmedUpper = upperCommand.trim();
        if (trimmedUpper.isEmpty()) {
            return null;
        }
        String[] tokens = trimmedUpper.split("\\s+");
        if (tokens.length < 2) {
            return null;
        }

        String command = tokens[0];
        if (command.equals("HISTORY") || command.equals("STATS") || command.equals("BACKUP") || command.equals("RESTORE")) {
            return null;
        }

        String entityToken = tokens[1];
        if (entityToken.equals("TO") || entityToken.equals("FROM")) {
            return null;
        }

        return entityToken;
    }

    public static final class CommandHistoryEntry {
        private final String command;
        private final String entityType;

        private CommandHistoryEntry(String command, String entityType) {
            this.command = command;
            this.entityType = entityType;
        }

        public String getCommand() {
            return command;
        }

        public String getEntityType() {
            return entityType;
        }
    }

    @Override
    public String toString() {
        return "Database{name='" + name + "', tableCount=" + tables.size() + '}';
    }

    // ==================== Transaction Methods ====================

    /**
     * Begins a new transaction.
     *
     * @throws IllegalStateException if a transaction is already active
     */
    public void beginTransaction() {
        transaction.begin();
    }

    /**
     * Commits the current transaction, applying all buffered operations.
     *
     * @return the number of operations committed
     * @throws IllegalStateException if no transaction is active
     */
    public int commitTransaction() {
        return transaction.commit(this);
    }

    /**
     * Rolls back the current transaction, discarding all buffered operations.
     *
     * @return the number of operations discarded
     * @throws IllegalStateException if no transaction is active
     */
    public int rollbackTransaction() {
        return transaction.rollback();
    }

    /**
     * Checks if a transaction is currently active.
     *
     * @return true if a transaction is active
     */
    public boolean isTransactionActive() {
        return transaction.isActive();
    }

    /**
     * Gets the transaction manager for this database.
     *
     * @return the transaction instance
     */
    public Transaction getTransaction() {
        return transaction;
    }

    // ==================== Named Query Methods ====================

    /**
     * Registers or updates a named query.
     *
     * @param name the query name
     * @param query the query string to store
     */
    public void defineQuery(String name, String query) {
        Objects.requireNonNull(name, "Query name cannot be null");
        Objects.requireNonNull(query, "Query string cannot be null");
        String trimmedName = name.trim();
        String trimmedQuery = query.trim();
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("Query name cannot be empty");
        }
        if (trimmedQuery.isEmpty()) {
            throw new IllegalArgumentException("Query string cannot be empty");
        }
        namedQueries.put(trimmedName.toUpperCase(), new NamedQuery(trimmedQuery));
    }

    /**
     * Checks if a named query exists.
     *
     * @param name the query name
     * @return true if the query exists
     */
    public boolean hasQuery(String name) {
        if (name == null) {
            return false;
        }
        return namedQueries.containsKey(name.trim().toUpperCase());
    }

    /**
     * Retrieves a named query by name.
     *
     * @param name the query name
     * @return the query string or null if not found
     */
    public String getQuery(String name) {
        if (name == null) {
            return null;
        }
        NamedQuery query = namedQueries.get(name.trim().toUpperCase());
        return query != null ? query.getQueryString() : null;
    }

    /**
     * Retrieves a named query object by name.
     *
     * @param name the query name
     * @return the NamedQuery object or null if not found
     */
    public NamedQuery getNamedQuery(String name) {
        if (name == null) {
            return null;
        }
        return namedQueries.get(name.trim().toUpperCase());
    }

    /**
     * Removes a named query from the registry.
     *
     * @param name the query name
     * @return true if the query was removed
     */
    public boolean removeQuery(String name) {
        if (name == null) {
            return false;
        }
        return namedQueries.remove(name.trim().toUpperCase()) != null;
    }

    /**
     * Returns all named queries.
     *
     * @return an unmodifiable map of query names to query strings
     */
    public Map<String, String> getNamedQueries() {
        Map<String, String> result = new java.util.HashMap<>();
        for (Map.Entry<String, NamedQuery> entry : namedQueries.entrySet()) {
            result.put(entry.getKey(), entry.getValue().getQueryString());
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Returns all named queries with their full NamedQuery objects.
     *
     * @return an unmodifiable map of query names to NamedQuery objects
     */
    public Map<String, NamedQuery> getNamedQueriesMap() {
        return Collections.unmodifiableMap(new java.util.HashMap<>(namedQueries));
    }
}

