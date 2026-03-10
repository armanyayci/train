package com.example.demo.lexer;


import java.util.Objects;

/**
 * Represents a token produced by the lexer.
 * Each token has a type, a lexeme (the actual text), and optionally a literal value.
 */
public class Token {
    private final TokenType type;
    private final String lexeme;
    private final Object literal;
    private final int position;
    private final int line;

    /**
     * Creates a new token.
     *
     * @param type the type of the token
     * @param lexeme the actual text of the token
     * @param literal the literal value (for STRING, INTEGER, DECIMAL tokens)
     * @param position the position in the source string
     * @param line the line number in the source
     */
    public Token(TokenType type, String lexeme, Object literal, int position, int line) {
        this.type = Objects.requireNonNull(type, "Token type cannot be null");
        this.lexeme = Objects.requireNonNull(lexeme, "Lexeme cannot be null");
        this.literal = literal;
        this.position = position;
        this.line = line;
    }

    /**
     * Creates a token without a literal value.
     *
     * @param type the type of the token
     * @param lexeme the actual text of the token
     * @param position the position in the source string
     * @param line the line number in the source
     */
    public Token(TokenType type, String lexeme, int position, int line) {
        this(type, lexeme, null, position, line);
    }

    public TokenType getType() {
        return type;
    }

    public String getLexeme() {
        return lexeme;
    }

    public Object getLiteral() {
        return literal;
    }

    public int getPosition() {
        return position;
    }

    public int getLine() {
        return line;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Token{type=").append(type);
        sb.append(", lexeme='").append(lexeme).append('\'');
        if (literal != null) {
            sb.append(", literal=").append(literal);
        }
        sb.append(", position=").append(position);
        sb.append(", line=").append(line);
        sb.append('}');
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Token token = (Token) o;
        return position == token.position &&
                line == token.line &&
                type == token.type &&
                Objects.equals(lexeme, token.lexeme) &&
                Objects.equals(literal, token.literal);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, lexeme, literal, position, line);
    }
}

