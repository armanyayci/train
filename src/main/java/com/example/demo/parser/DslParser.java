package com.example.demo.parser;


import java.util.ArrayList;
import java.util.List;

/**
 * Parser for the pipeline DSL.
 * Supports syntax: FROM file | FILTER expr | FIELDS f1,f2,...
 */
public class DslParser {

    private String input;
    private int pos;

    /**
     * Parse a complete query string into a list of commands.
     */
    public List<Command> parse(String query) {
        this.input = query.trim();
        this.pos = 0;

        List<Command> commands = new ArrayList<>();

        while (pos < input.length()) {
            skipWhitespace();
            if (pos >= input.length()) break;

            Command cmd = parseCommand();
            commands.add(cmd);

            skipWhitespace();
            if (matchChar('|')) {
                continue;
            }
        }

        return commands;
    }

    private Command parseCommand() {
        String keyword = parseIdentifier();

        return switch (keyword.toUpperCase()) {
            case "FROM" -> parseFrom();
            case "FILTER" -> parseFilter();
            case "FIELDS" -> parseFields();
            case "COUNT" -> parseCount();
            case "SORT" -> parseSort();
            case "LIMIT" -> parseLimit();
            case "DISTINCT" -> parseDistinct();
            default -> throw new ParseException("Unknown command: " + keyword + " at position " + pos);
        };
    }

    private Command.FromCommand parseFrom() {
        skipWhitespace();
        String filePath = parseStringOrIdentifier();
        return new Command.FromCommand(filePath);
    }

    private Command.FilterCommand parseFilter() {
        skipWhitespace();
        Expression expr = parseExpression();
        return new Command.FilterCommand(expr);
    }

    private Command.FieldsCommand parseFields() {
        skipWhitespace();
        List<String> fields = new ArrayList<>();

        while (true) {
            skipWhitespace();
            String field = parseIdentifier();
            fields.add(field);

            skipWhitespace();
            if (!matchChar(',')) {
                break;
            }
        }

        return new Command.FieldsCommand(fields);
    }

    private Command.CountCommand parseCount() {
        // COUNT takes no arguments
        return new Command.CountCommand();
    }

    private Command.SortCommand parseSort() {
        skipWhitespace();
        String field = parseIdentifier();

        skipWhitespace();
        Command.SortCommand.SortOrder order = Command.SortCommand.SortOrder.ASC;

        if (matchKeyword("ASC")) {
            order = Command.SortCommand.SortOrder.ASC;
        } else if (matchKeyword("DESC")) {
            order = Command.SortCommand.SortOrder.DESC;
        }

        return new Command.SortCommand(field, order);
    }

    private Command.LimitCommand parseLimit() {
        skipWhitespace();
        int count = parsePositiveInt();
        return new Command.LimitCommand(count);
    }

    private Command.DistinctCommand parseDistinct() {
        skipWhitespace();
        List<String> fields = new ArrayList<>();

        while (true) {
            skipWhitespace();
            String field = parseIdentifier();
            fields.add(field);

            skipWhitespace();
            if (!matchChar(',')) {
                break;
            }
        }

        return new Command.DistinctCommand(fields);
    }

    private int parsePositiveInt() {
        int start = pos;

        boolean hasDigits = false;
        while (pos < input.length() && isDigit(input.charAt(pos))) {
            pos++;
            hasDigits = true;
        }

        if (!hasDigits) {
            throw new ParseException("Expected positive integer at position " + pos);
        }

        String numStr = input.substring(start, pos);
        try {
            return Integer.parseInt(numStr);
        } catch (NumberFormatException e) {
            throw new ParseException("Invalid integer: " + numStr);
        }
    }

    private Expression parseExpression() {
        return parseOrExpression();
    }

    private Expression parseOrExpression() {
        Expression left = parseAndExpression();

        while (true) {
            skipWhitespace();
            if (matchKeyword("OR")) {
                Expression right = parseAndExpression();
                left = new Expression.Or(left, right);
            } else {
                break;
            }
        }

        return left;
    }

    private Expression parseAndExpression() {
        Expression left = parseNotExpression();

        while (true) {
            skipWhitespace();
            if (matchKeyword("AND")) {
                Expression right = parseNotExpression();
                left = new Expression.And(left, right);
            } else {
                break;
            }
        }

        return left;
    }

    private Expression parseNotExpression() {
        skipWhitespace();
        if (matchKeyword("NOT")) {
            Expression expr = parseNotExpression();
            return new Expression.Not(expr);
        }
        return parsePrimaryExpression();
    }

    private Expression parsePrimaryExpression() {
        skipWhitespace();

        if (matchChar('(')) {
            Expression expr = parseExpression();
            skipWhitespace();
            if (!matchChar(')')) {
                throw new ParseException("Expected ')' at position " + pos);
            }
            return expr;
        }

        return parseComparison();
    }

    private Expression.Comparison parseComparison() {
        skipWhitespace();
        String field = parseIdentifier();

        skipWhitespace();
        String opStr = parseOperator();
        Expression.Comparison.Operator op = Expression.Comparison.Operator.fromSymbol(opStr);

        skipWhitespace();
        Expression.Value value = parseValue();

        return new Expression.Comparison(field, op, value);
    }

    private String parseOperator() {
        skipWhitespace();
        int start = pos;

        if (matchChar('=')) {
            return "=";
        }
        if (matchChar('!')) {
            if (matchChar('=')) {
                return "!=";
            }
            throw new ParseException("Expected '=' after '!' at position " + pos);
        }
        if (matchChar('<')) {
            if (matchChar('=')) {
                return "<=";
            }
            return "<";
        }
        if (matchChar('>')) {
            if (matchChar('=')) {
                return ">=";
            }
            return ">";
        }

        // Check for LIKE keyword
        if (matchKeyword("LIKE")) {
            return "LIKE";
        }

        throw new ParseException("Expected operator at position " + pos);
    }

    private Expression.Value parseValue() {
        skipWhitespace();

        if (peekChar() == '"' || peekChar() == '\'') {
            String str = parseQuotedString();
            return new Expression.Value.StringValue(str);
        }

        if (matchKeyword("true")) {
            return new Expression.Value.BooleanValue(true);
        }
        if (matchKeyword("false")) {
            return new Expression.Value.BooleanValue(false);
        }

        return parseNumberValue();
    }

    private Expression.Value parseNumberValue() {
        skipWhitespace();
        int start = pos;

        if (matchChar('-')) {
            // negative number
        }

        boolean hasDigits = false;
        while (isDigit(peekChar())) {
            pos++;
            hasDigits = true;
        }

        if (matchChar('.')) {
            while (isDigit(peekChar())) {
                pos++;
                hasDigits = true;
            }
        }

        if (!hasDigits) {
            throw new ParseException("Expected number at position " + pos);
        }

        String numStr = input.substring(start, pos);
        try {
            double value = Double.parseDouble(numStr);
            return new Expression.Value.NumberValue(value);
        } catch (NumberFormatException e) {
            throw new ParseException("Invalid number: " + numStr);
        }
    }

    private String parseIdentifier() {
        skipWhitespace();
        int start = pos;

        while (pos < input.length() && (isIdentifierChar(input.charAt(pos)))) {
            pos++;
        }

        if (start == pos) {
            throw new ParseException("Expected identifier at position " + pos);
        }

        return input.substring(start, pos);
    }

    private String parseStringOrIdentifier() {
        skipWhitespace();
        if (peekChar() == '"' || peekChar() == '\'') {
            return parseQuotedString();
        }
        return parseIdentifier();
    }

    private String parseQuotedString() {
        skipWhitespace();
        char quote = input.charAt(pos);
        if (quote != '"' && quote != '\'') {
            throw new ParseException("Expected quote at position " + pos);
        }
        pos++;

        StringBuilder sb = new StringBuilder();
        while (pos < input.length() && input.charAt(pos) != quote) {
            if (input.charAt(pos) == '\\' && pos + 1 < input.length()) {
                pos++;
                char escaped = input.charAt(pos);
                sb.append(switch (escaped) {
                    case 'n' -> '\n';
                    case 't' -> '\t';
                    case 'r' -> '\r';
                    case '\\' -> '\\';
                    case '"' -> '"';
                    case '\'' -> '\'';
                    default -> escaped;
                });
            } else {
                sb.append(input.charAt(pos));
            }
            pos++;
        }

        if (pos >= input.length()) {
            throw new ParseException("Unterminated string starting at position " + (pos - 1));
        }
        pos++; // consume closing quote

        return sb.toString();
    }

    private boolean matchKeyword(String keyword) {
        skipWhitespace();
        int len = keyword.length();
        if (pos + len > input.length()) {
            return false;
        }
        String substr = input.substring(pos, pos + len);
        if (!substr.equalsIgnoreCase(keyword)) {
            return false;
        }
        // Make sure it's a complete word
        if (pos + len < input.length() && isIdentifierChar(input.charAt(pos + len))) {
            return false;
        }
        pos += len;
        return true;
    }

    private boolean matchChar(char c) {
        skipWhitespace();
        if (pos < input.length() && input.charAt(pos) == c) {
            pos++;
            return true;
        }
        return false;
    }

    private char peekChar() {
        skipWhitespace();
        if (pos < input.length()) {
            return input.charAt(pos);
        }
        return '\0';
    }

    private void skipWhitespace() {
        while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
            pos++;
        }
    }

    private boolean isIdentifierChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.';
    }

    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    public static class ParseException extends RuntimeException {
        public ParseException(String message) {
            super(message);
        }
    }
}
