package com.example.demo.lexer;


import java.util.ArrayList;
import java.util.List;

/**
 * A custom lexer that tokenizes the proprietary database syntax.
 *
 * Supported syntax examples:
 * - SAVE SUPPLIER "Acme Corp" RATING 5
 * - FETCH SUPPLIERS GIVEN RATING > 4
 * - DELETE SUPPLIER GIVEN ID = 1
 * - UPDATE SUPPLIER SET RATING = 4 GIVEN ID = 1
 */
public class Lexer {
    private final String source;
    private final List<Token> tokens;
    private int start = 0;
    private int current = 0;
    private int line = 1;

    /**
     * Creates a new lexer for the given source string.
     *
     * @param source the source string to tokenize
     */
    public Lexer(String source) {
        if (source == null) {
            throw new IllegalArgumentException("Source string cannot be null");
        }
        this.source = source;
        this.tokens = new ArrayList<>();
    }

    /**
     * Tokenizes the source string and returns a list of tokens.
     *
     * @return the list of tokens
     */
    public List<Token> tokenize() {
        while (!isAtEnd()) {
            start = current;
            scanToken();
        }
        tokens.add(new Token(TokenType.EOF, "", current, line));
        return new ArrayList<>(tokens);
    }

    /**
     * Scans the next token from the source.
     */
    private void scanToken() {
        char c = advance();

        switch (c) {
            // Whitespace
            case ' ':
            case '\r':
            case '\t':
                // Ignore whitespace
                break;
            case '\n':
                line++;
                break;

            // Operators and delimiters
            case ',':
                addToken(TokenType.COMMA);
                break;
            case '=':
                addToken(TokenType.EQUALS);
                break;
            case '!':
                if (match('=')) {
                    addToken(TokenType.NOT_EQUAL);
                } else {
                    addToken(TokenType.UNKNOWN);
                }
                break;
            case '<':
                if (match('=')) {
                    addToken(TokenType.LESS_THAN_OR_EQUAL);
                } else {
                    addToken(TokenType.LESS_THAN);
                }
                break;
            case '>':
                if (match('=')) {
                    addToken(TokenType.GREATER_THAN_OR_EQUAL);
                } else {
                    addToken(TokenType.GREATER_THAN);
                }
                break;

            // String literals
            case '"':
                string();
                break;

            // Parameter placeholder (e.g., :min_rating)
            case ':':
                parameter();
                break;

            default:
                if (isDigit(c)) {
                    number();
                } else if (isAlpha(c)) {
                    identifier();
                } else {
                    addToken(TokenType.UNKNOWN);
                }
                break;
        }
    }

    /**
     * Scans a string literal enclosed in double quotes.
     */
    private void string() {
        while (peek() != '"' && !isAtEnd()) {
            if (peek() == '\n') {
                line++;
            }
            advance();
        }

        if (isAtEnd()) {
            // Unterminated string - add as unknown token
            addToken(TokenType.UNKNOWN);
            return;
        }

        // Closing quote
        advance();

        // Get the string value without quotes
        String value = source.substring(start + 1, current - 1);
        addToken(TokenType.STRING, value);
    }

    /**
     * Scans a number literal (integer or decimal).
     */
    private void number() {
        while (isDigit(peek())) {
            advance();
        }

        // Look for decimal part
        if (peek() == '.' && isDigit(peekNext())) {
            // Consume the decimal point
            advance();

            while (isDigit(peek())) {
                advance();
            }

            // Parse as decimal
            String value = source.substring(start, current);
            addToken(TokenType.DECIMAL, Double.parseDouble(value));
        } else {
            // Parse as integer
            String value = source.substring(start, current);
            addToken(TokenType.INTEGER, Long.parseLong(value));
        }
    }

    /**
     * Scans an identifier or keyword.
     */
    private void identifier() {
        while (isAlphaNumeric(peek())) {
            advance();
        }

        String text = source.substring(start, current);

        // Check if it's a keyword
        TokenType type = TokenType.getKeyword(text);
        if (type != null) {
            addToken(type);
        } else {
            addToken(TokenType.IDENTIFIER);
        }
    }

    /**
     * Scans a parameter placeholder (e.g., :min_rating).
     * The colon has already been consumed.
     */
    private void parameter() {
        // Consume the identifier after the colon
        if (!isAlpha(peek())) {
            // Not a valid parameter - treat as unknown
            addToken(TokenType.UNKNOWN);
            return;
        }

        while (isAlphaNumeric(peek())) {
            advance();
        }

        // Get the parameter name (without the colon)
        String paramName = source.substring(start + 1, current);
        addToken(TokenType.PARAMETER, paramName);
    }

    /**
     * Checks if the current character matches the expected character.
     * If it matches, consumes the character.
     *
     * @param expected the expected character
     * @return true if the character matches
     */
    private boolean match(char expected) {
        if (isAtEnd()) {
            return false;
        }
        if (source.charAt(current) != expected) {
            return false;
        }
        current++;
        return true;
    }

    /**
     * Returns the current character without consuming it.
     *
     * @return the current character, or '\0' if at end
     */
    private char peek() {
        if (isAtEnd()) {
            return '\0';
        }
        return source.charAt(current);
    }

    /**
     * Returns the next character without consuming it.
     *
     * @return the next character, or '\0' if at end
     */
    private char peekNext() {
        if (current + 1 >= source.length()) {
            return '\0';
        }
        return source.charAt(current + 1);
    }

    /**
     * Consumes and returns the current character.
     *
     * @return the current character
     */
    private char advance() {
        return source.charAt(current++);
    }

    /**
     * Checks if we've reached the end of the source.
     *
     * @return true if at end
     */
    private boolean isAtEnd() {
        return current >= source.length();
    }

    /**
     * Checks if a character is a digit.
     *
     * @param c the character to check
     * @return true if the character is a digit
     */
    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /**
     * Checks if a character is an alphabetic character or underscore.
     *
     * @param c the character to check
     * @return true if the character is alphabetic or underscore
     */
    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z') ||
                (c >= 'A' && c <= 'Z') ||
                c == '_';
    }

    /**
     * Checks if a character is alphanumeric or underscore.
     *
     * @param c the character to check
     * @return true if the character is alphanumeric or underscore
     */
    private boolean isAlphaNumeric(char c) {
        return isAlpha(c) || isDigit(c);
    }

    /**
     * Adds a token without a literal value.
     *
     * @param type the type of the token
     */
    private void addToken(TokenType type) {
        addToken(type, null);
    }

    /**
     * Adds a token with a literal value.
     *
     * @param type the type of the token
     * @param literal the literal value
     */
    private void addToken(TokenType type, Object literal) {
        String text = source.substring(start, current);
        tokens.add(new Token(type, text, literal, start, line));
    }

    /**
     * Creates a new lexer for the given source string.
     * This is a convenience factory method.
     *
     * @param source the source string to tokenize
     * @return a new Lexer instance
     */
    public static Lexer from(String source) {
        return new Lexer(source);
    }
}

