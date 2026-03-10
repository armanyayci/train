/**
 * Lexer package for tokenizing the custom database syntax.
 *
 * <h2>Supported Commands</h2>
 * <ul>
 *   <li>SAVE - Insert a new record: {@code SAVE SUPPLIER "name" RATING 5}</li>
 *   <li>FETCH - Query records: {@code FETCH SUPPLIERS GIVEN RATING > 4}</li>
 *   <li>DELETE - Delete records: {@code DELETE SUPPLIER GIVEN ID = 1}</li>
 *   <li>UPDATE - Update records: {@code UPDATE SUPPLIER SET RATING = 4 GIVEN ID = 1}</li>
 * </ul>
 *
 * <h2>Token Types</h2>
 * <ul>
 *   <li>Keywords: SAVE, FETCH, DELETE, UPDATE, SET, GIVEN</li>
 *   <li>Entity types: SUPPLIER, SUPPLIERS, PRODUCT, PRODUCTS, etc.</li>
 *   <li>Literals: STRING (quoted), INTEGER, DECIMAL</li>
 *   <li>Operators: >, <, =, >=, <=, !=</li>
 *   <li>Delimiters: ,</li>
 * </ul>
 *
 * <h2>Usage Example</h2>
 * <pre>{@code
 * Lexer lexer = new Lexer("SAVE SUPPLIER \"Acme Corp\" RATING 5");
 * List<Token> tokens = lexer.tokenize();
 * for (Token token : tokens) {
 *     System.out.println(token);
 * }
 * }</pre>
 */
package com.example.demo.lexer;
