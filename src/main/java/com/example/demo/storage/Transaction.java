package com.example.demo.storage;


import com.example.demo.model.Record;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Represents a transaction that buffers database operations until committed.
 * Supports SAVE, UPDATE, and DELETE operations that are only applied on COMMIT
 * or discarded on ROLLBACK.
 */
public class Transaction {
    private final List<TransactionOperation> operations = new ArrayList<>();
    private boolean active = false;

    /**
     * Represents a single operation within a transaction.
     */
    public sealed interface TransactionOperation {
        String tableName();
    }

    /**
     * Represents a SAVE operation within a transaction.
     */
    public record SaveOperation(String tableName, Record record) implements TransactionOperation {}

    /**
     * Represents an UPDATE operation within a transaction.
     */
    public record UpdateOperation(String tableName, Predicate<Record> predicate,
                                  Map<String, Object> updatedFields) implements TransactionOperation {}

    /**
     * Represents a DELETE operation within a transaction.
     */
    public record DeleteOperation(String tableName, Predicate<Record> predicate) implements TransactionOperation {}

    /**
     * Starts a new transaction.
     *
     * @throws IllegalStateException if a transaction is already active
     */
    public void begin() {
        if (active) {
            throw new IllegalStateException("Transaction already active");
        }
        active = true;
        operations.clear();
    }

    /**
     * Checks if a transaction is currently active.
     *
     * @return true if a transaction is active
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Buffers a SAVE operation for the current transaction.
     *
     * @param tableName the name of the table
     * @param record the record to save
     * @throws IllegalStateException if no transaction is active
     */
    public void bufferSave(String tableName, Record record) {
        if (!active) {
            throw new IllegalStateException("No active transaction");
        }
        operations.add(new SaveOperation(tableName, record));
    }

    /**
     * Buffers an UPDATE operation for the current transaction.
     *
     * @param tableName the name of the table
     * @param predicate the predicate to match records
     * @param updatedFields the fields to update
     * @throws IllegalStateException if no transaction is active
     */
    public void bufferUpdate(String tableName, Predicate<Record> predicate, Map<String, Object> updatedFields) {
        if (!active) {
            throw new IllegalStateException("No active transaction");
        }
        operations.add(new UpdateOperation(tableName, predicate, updatedFields));
    }

    /**
     * Buffers a DELETE operation for the current transaction.
     *
     * @param tableName the name of the table
     * @param predicate the predicate to match records
     * @throws IllegalStateException if no transaction is active
     */
    public void bufferDelete(String tableName, Predicate<Record> predicate) {
        if (!active) {
            throw new IllegalStateException("No active transaction");
        }
        operations.add(new DeleteOperation(tableName, predicate));
    }

    /**
     * Commits all buffered operations to the database.
     *
     * @param database the database to apply operations to
     * @return the number of operations committed
     * @throws IllegalStateException if no transaction is active
     */
    public int commit(Database database) {
        if (!active) {
            throw new IllegalStateException("No active transaction to commit");
        }

        int count = 0;
        for (TransactionOperation op : operations) {
            Table table = database.getOrCreateTable(op.tableName());
            if (op instanceof SaveOperation saveOp) {
                table.insert(saveOp.record());
                count++;
            } else if (op instanceof UpdateOperation updateOp) {
                int updated = table.updateIf(updateOp.predicate(), updateOp.updatedFields());
                count += updated;
            } else if (op instanceof DeleteOperation deleteOp) {
                int deleted = table.deleteIf(deleteOp.predicate());
                count += deleted;
            }
        }

        active = false;
        operations.clear();
        return count;
    }

    /**
     * Rolls back the transaction, discarding all buffered operations.
     *
     * @return the number of operations discarded
     * @throws IllegalStateException if no transaction is active
     */
    public int rollback() {
        if (!active) {
            throw new IllegalStateException("No active transaction to rollback");
        }

        int count = operations.size();
        active = false;
        operations.clear();
        return count;
    }

    /**
     * Gets the number of buffered operations.
     *
     * @return the count of buffered operations
     */
    public int getBufferedOperationCount() {
        return operations.size();
    }
}

