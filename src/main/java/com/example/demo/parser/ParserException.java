package com.example.demo.parser;


/**
 * Exception thrown when the parser encounters a syntax error.
 */
public class ParserException extends RuntimeException {
    private final int position;
    private final int line;

    /**
     * Creates a new parser exception.
     *
     * @param message the error message
     * @param position the position in the source where the error occurred
     * @param line the line number where the error occurred
     */
    public ParserException(String message, int position, int line) {
        super(message + " at position " + position + " on line " + line);
        this.position = position;
        this.line = line;
    }

    /**
     * Creates a new parser exception with a cause.
     *
     * @param message the error message
     * @param position the position in the source where the error occurred
     * @param line the line number where the error occurred
     * @param cause the underlying cause
     */
    public ParserException(String message, int position, int line, Throwable cause) {
        super(message + " at position " + position + " on line " + line, cause);
        this.position = position;
        this.line = line;
    }

    /**
     * Gets the position where the error occurred.
     *
     * @return the position in the source
     */
    public int getPosition() {
        return position;
    }

    /**
     * Gets the line number where the error occurred.
     *
     * @return the line number
     */
    public int getLine() {
        return line;
    }
}

