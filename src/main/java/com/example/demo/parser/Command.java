package com.example.demo.parser;


import java.util.List;

/**
 * Represents a parsed command in the pipeline DSL.
 */
public sealed interface Command permits
        Command.FromCommand,
        Command.FilterCommand,
        Command.FieldsCommand,
        Command.CountCommand,
        Command.SortCommand,
        Command.LimitCommand,
        Command.DistinctCommand {

    /**
     * FROM command - specifies the source file.
     */
    record FromCommand(String filePath) implements Command {
    }

    /**
     * FILTER command - specifies filtering expression.
     */
    record FilterCommand(Expression expression) implements Command {
    }

    /**
     * FIELDS command - specifies which fields to output.
     */
    record FieldsCommand(List<String> fields) implements Command {
    }

    /**
     * COUNT command - outputs the count of matching records.
     */
    record CountCommand() implements Command {
    }

    /**
     * SORT command - sorts records by a field.
     */
    record SortCommand(String field, SortOrder order) implements Command {
        public enum SortOrder {
            ASC, DESC
        }
    }

    /**
     * LIMIT command - limits the number of output records.
     */
    record LimitCommand(int count) implements Command {
    }

    /**
     * DISTINCT command - removes duplicate records based on specified fields.
     */
    record DistinctCommand(List<String> fields) implements Command {
    }
}
