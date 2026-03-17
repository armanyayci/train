package com.example.demo.engine;


import com.example.demo.parser.Expression;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Evaluates filter expressions against JSON records.
 */
public class ExpressionEvaluator {

    /**
     * Evaluate an expression against a JSON record.
     */
    public boolean evaluate(Expression expr, JsonNode record) {
        return switch (expr) {
            case Expression.Comparison cmp -> evaluateComparison(cmp, record);
            case Expression.And and -> evaluateAnd(and, record);
            case Expression.Or or -> evaluateOr(or, record);
            case Expression.Not not -> evaluateNot(not, record);
        };
    }

    private boolean evaluateComparison(Expression.Comparison cmp, JsonNode record) {
        JsonNode fieldNode = record.get(cmp.field());

        if (fieldNode == null || fieldNode.isNull()) {
            // Field doesn't exist - only match for != comparisons
            return switch (cmp.op()) {
                case NE -> true;
                default -> false;
            };
        }

        return switch (cmp.value()) {
            case Expression.Value.StringValue sv -> evaluateStringComparison(fieldNode, cmp.op(), sv.value());
            case Expression.Value.NumberValue nv -> evaluateNumberComparison(fieldNode, cmp.op(), nv.value());
            case Expression.Value.BooleanValue bv -> evaluateBooleanComparison(fieldNode, cmp.op(), bv.value());
        };
    }

    private boolean evaluateStringComparison(JsonNode fieldNode, Expression.Comparison.Operator op, String value) {
        String fieldValue = extractStringValue(fieldNode);
        if (fieldValue == null) {
            return op == Expression.Comparison.Operator.NE;
        }

        int cmp = fieldValue.compareTo(value);
        return switch (op) {
            case EQ -> fieldValue.equals(value);
            case NE -> !fieldValue.equals(value);
            case LT -> cmp < 0;
            case GT -> cmp > 0;
            case LE -> cmp <= 0;
            case GE -> cmp >= 0;
            case LIKE -> matchesLike(fieldValue, value);
        };
    }

    /**
     * Matches a string against a LIKE pattern.
     * % matches any sequence of characters (including empty).
     * _ matches any single character.
     */
    private boolean matchesLike(String text, String pattern) {
        // Convert SQL LIKE pattern to regex
        StringBuilder regex = new StringBuilder();
        regex.append("^");
        for (char c : pattern.toCharArray()) {
            switch (c) {
                case '%' -> regex.append(".*");
                case '_' -> regex.append(".");
                case '\\' -> regex.append("\\\\");
                case '.', '^', '$', '*', '+', '?', '[', ']', '(', ')', '{', '}', '|' -> {
                    regex.append("\\");
                    regex.append(c);
                }
                default -> regex.append(c);
            }
        }
        regex.append("$");
        return text.matches(regex.toString());
    }

    private boolean evaluateNumberComparison(JsonNode fieldNode, Expression.Comparison.Operator op, double value) {
        Double fieldValue = extractNumberValue(fieldNode);
        if (fieldValue == null) {
            return op == Expression.Comparison.Operator.NE;
        }

        int cmp = Double.compare(fieldValue, value);
        return switch (op) {
            case EQ -> cmp == 0;
            case NE -> cmp != 0;
            case LT -> cmp < 0;
            case GT -> cmp > 0;
            case LE -> cmp <= 0;
            case GE -> cmp >= 0;
            case LIKE -> throw new IllegalArgumentException("Cannot use LIKE with numeric values");
        };
    }

    private boolean evaluateBooleanComparison(JsonNode fieldNode, Expression.Comparison.Operator op, boolean value) {
        Boolean fieldValue = extractBooleanValue(fieldNode);
        if (fieldValue == null) {
            return op == Expression.Comparison.Operator.NE;
        }

        boolean eq = fieldValue == value;
        return switch (op) {
            case EQ -> eq;
            case NE -> !eq;
            case LIKE -> throw new IllegalArgumentException("Cannot use LIKE with boolean values");
            default -> throw new IllegalArgumentException("Cannot use <, >, <=, >= with boolean values");
        };
    }

    private boolean evaluateAnd(Expression.And and, JsonNode record) {
        return evaluate(and.left(), record) && evaluate(and.right(), record);
    }

    private boolean evaluateOr(Expression.Or or, JsonNode record) {
        return evaluate(or.left(), record) || evaluate(or.right(), record);
    }

    private boolean evaluateNot(Expression.Not not, JsonNode record) {
        return !evaluate(not.expr(), record);
    }

    private String extractStringValue(JsonNode node) {
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isNumber()) {
            return node.numberValue().toString();
        }
        if (node.isBoolean()) {
            return Boolean.toString(node.asBoolean());
        }
        return null;
    }

    private Double extractNumberValue(JsonNode node) {
        if (node.isNumber()) {
            return node.doubleValue();
        }
        if (node.isTextual()) {
            try {
                return Double.parseDouble(node.asText());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private Boolean extractBooleanValue(JsonNode node) {
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isTextual()) {
            String text = node.asText().toLowerCase();
            return switch (text) {
                case "true" -> true;
                case "false" -> false;
                default -> null;
            };
        }
        return null;
    }
}
