package com.example.demo.lexer;


/**
 * Enumeration of all token types for the custom database syntax.
 *
 * Supported commands:
 * - SAVE <entity_type> "name" FIELD_NAME value
 * - FETCH <entity_type> [GIVEN condition]
 * - DELETE <entity_type> [GIVEN condition]
 * - UPDATE <entity_type> SET field=value GIVEN condition
 * - CONSTRAINT <entity_type> <condition>
 * - MIN <entity_type> [GIVEN condition] FIELD <field_name>
 * - MAX <entity_type> [GIVEN condition] FIELD <field_name>
 * - AVG <entity_type> [GIVEN condition] FIELD <field_name>
 * - SUM <entity_type> [GIVEN condition] FIELD <field_name>
 * - CREATE INDEX ON table_name (field_name)
 * - LIST INDEXES
 * - SEED DATABASE <table_name> <field_1> <field_2> ... N
 * - TRUNCATE TABLE <table_name>
 * - HISTORY [<entity_type_plural> <count>] | [<count>]
 */
public enum TokenType {
    // Keywords
    SAVE("SAVE"),
    FETCH("FETCH"),
    COUNT("COUNT"),
    DISTINCT("DISTINCT"),
    DELETE("DELETE"),
    UPDATE("UPDATE"),
    STATS("STATS"),
    CONSTRAINT("CONSTRAINT"),
    MIN("MIN"),
    MAX("MAX"),
    AVG("AVG"),
    SUM("SUM"),
    HISTORY("HISTORY"),
    FIELD("FIELD"),
    SET("SET"),
    GIVEN("GIVEN"),
    AND("AND"),
    OR("OR"),
    CONTAINS("CONTAINS"),
    STARTS_WITH("STARTS_WITH"),
    BACKUP("BACKUP"),
    RESTORE("RESTORE"),
    TO("TO"),
    FROM("FROM"),
    BY("BY"),
    ASC("ASC"),
    DESC("DESC"),
    LIMIT("LIMIT"),
    DEFINE("DEFINE"),
    QUERY("QUERY"),
    AS("AS"),
    RUN("RUN"),
    WITH("WITH"),
    LIST("LIST"),
    DROP("DROP"),
    QUERIES("QUERIES"),
    HELP("HELP"),
    CREATE("CREATE"),
    INDEX("INDEX"),
    INDEXES("INDEXES"),
    ON("ON"),
    SEED("SEED"),
    DATABASE("DATABASE"),
    TRUNCATE("TRUNCATE"),
    TABLE("TABLE"),

    // Transaction commands
    BEGIN("BEGIN"),
    COMMIT("COMMIT"),
    ROLLBACK("ROLLBACK"),

    // Entity types (can be extended)
    SUPPLIER("SUPPLIER"),
    SUPPLIERS("SUPPLIERS"),
    PRODUCT("PRODUCT"),
    PRODUCTS("PRODUCTS"),
    CUSTOMER("CUSTOMER"),
    CUSTOMERS("CUSTOMERS"),
    ORDER("ORDER"),
    ORDERS("ORDERS"),

    // Literals
    STRING("STRING"),
    INTEGER("INTEGER"),
    DECIMAL("DECIMAL"),
    IDENTIFIER("IDENTIFIER"),
    PARAMETER("PARAMETER"),

    // Operators
    GREATER_THAN(">"),
    LESS_THAN("<"),
    EQUALS("="),
    GREATER_THAN_OR_EQUAL(">="),
    LESS_THAN_OR_EQUAL("<="),
    NOT_EQUAL("!="),

    // Delimiters
    COMMA(","),

    // Special
    EOF("EOF"),
    UNKNOWN("UNKNOWN");

    private final String symbol;

    TokenType(String symbol) {
        this.symbol = symbol;
    }

    public String getSymbol() {
        return symbol;
    }

    /**
     * Checks if a string matches a keyword token type.
     *
     * @param text the text to check
     * @return the matching TokenType or null if not a keyword
     */
    public static TokenType getKeyword(String text) {
        if (text == null) {
            return null;
        }
        String upperText = text.toUpperCase();
        for (TokenType type : values()) {
            // Skip non-keyword types
            if (type == STRING || type == INTEGER || type == DECIMAL ||
                    type == IDENTIFIER || type == EOF || type == UNKNOWN ||
                    type == COMMA) {
                continue;
            }
            if (type.getSymbol().equalsIgnoreCase(upperText)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Checks if this token type is an operator.
     *
     * @return true if this is an operator token
     */
    public boolean isOperator() {
        return this == GREATER_THAN || this == LESS_THAN ||
                this == EQUALS || this == GREATER_THAN_OR_EQUAL ||
                this == LESS_THAN_OR_EQUAL || this == NOT_EQUAL ||
                this == CONTAINS || this == STARTS_WITH;
    }

    /**
     * Checks if this token type is a literal value.
     *
     * @return true if this is a literal token
     */
    public boolean isLiteral() {
        return this == STRING || this == INTEGER || this == DECIMAL;
    }

    /**
     * Checks if this token type is a command keyword.
     *
     * @return true if this is a command keyword
     */
    public boolean isCommand() {
        return this == SAVE || this == FETCH || this == COUNT || this == DISTINCT || this == DELETE || this == UPDATE ||
                this == BACKUP || this == RESTORE || this == STATS || this == CONSTRAINT ||
                this == MIN || this == MAX || this == AVG || this == SUM || this == CREATE || this == SEED || this == TRUNCATE || this == HISTORY ||
                this == BEGIN || this == COMMIT || this == ROLLBACK ||
                this == DEFINE || this == RUN || this == LIST || this == DROP || this == QUERY;
    }
}

