package com.example.demo.parser;

/**
 * Represents a filter expression in the DSL.
 */
public sealed interface Expression permits Expression.Comparison, Expression.And, Expression.Or, Expression.Not {

    /**
     * Comparison expression: field = value, field != value, etc.
     */
    record Comparison(String field, Operator op, Value value) implements Expression {
        public enum Operator {
            EQ("="), NE("!="), LT("<"), GT(">"), LE("<="), GE(">="), LIKE("LIKE");

            private final String symbol;

            Operator(String symbol) {
                this.symbol = symbol;
            }

            public String symbol() {
                return symbol;
            }

            public static Operator fromSymbol(String symbol) {
                for (Operator op : values()) {
                    if (op.symbol.equalsIgnoreCase(symbol)) {
                        return op;
                    }
                }
                throw new IllegalArgumentException("Unknown operator: " + symbol);
            }
        }
    }

    /**
     * Logical AND expression.
     */
    record And(Expression left, Expression right) implements Expression {
    }

    /**
     * Logical OR expression.
     */
    record Or(Expression left, Expression right) implements Expression {
    }

    /**
     * Logical NOT expression.
     */
    record Not(Expression expr) implements Expression {
    }

    /**
     * Value in a comparison (string, number, or boolean).
     */
    sealed interface Value permits Value.StringValue, Value.NumberValue, Value.BooleanValue {
        record StringValue(String value) implements Value {
        }

        record NumberValue(double value) implements Value {
        }

        record BooleanValue(boolean value) implements Value {
        }
    }
}
