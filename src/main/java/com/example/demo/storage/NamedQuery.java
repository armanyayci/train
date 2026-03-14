package com.example.demo.storage;


import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Represents a named query with its SQL string and required parameters.
 * Parameters are identified by the :param_name syntax.
 */
public class NamedQuery {
    private static final Pattern PARAMETER_PATTERN = Pattern.compile(":([a-zA-Z_][a-zA-Z0-9_]*)");

    private final String queryString;
    private final Set<String> requiredParameters;

    /**
     * Creates a new named query by extracting parameters from the query string.
     *
     * @param queryString the query string with parameter placeholders
     */
    public NamedQuery(String queryString) {
        if (queryString == null) {
            throw new IllegalArgumentException("Query string cannot be null");
        }
        this.queryString = queryString.trim();
        this.requiredParameters = extractParameters(this.queryString);
    }

    /**
     * Extracts parameter names from the query string.
     * Parameters follow the pattern :param_name
     *
     * @param query the query string to parse
     * @return a set of required parameter names (without the colon prefix)
     */
    private static Set<String> extractParameters(String query) {
        Set<String> params = new TreeSet<>();
        Matcher matcher = PARAMETER_PATTERN.matcher(query);
        while (matcher.find()) {
            params.add(matcher.group(1));
        }
        return Collections.unmodifiableSet(params);
    }

    /**
     * Gets the query string with parameter placeholders.
     *
     * @return the query string
     */
    public String getQueryString() {
        return queryString;
    }

    /**
     * Gets the set of required parameter names for this query.
     *
     * @return an unmodifiable set of parameter names
     */
    public Set<String> getRequiredParameters() {
        return requiredParameters;
    }

    /**
     * Checks if this query has any parameters.
     *
     * @return true if the query has parameters
     */
    public boolean hasParameters() {
        return !requiredParameters.isEmpty();
    }

    /**
     * Validates that the provided parameters match the required parameters.
     *
     * @param providedParams the set of provided parameter names
     * @return a ValidationResult indicating success or listing the issues
     */
    public ValidationResult validateParameters(Set<String> providedParams) {
        Set<String> missing = new TreeSet<>();
        Set<String> unknown = new TreeSet<>();

        // Check for missing required parameters
        for (String required : requiredParameters) {
            if (!providedParams.contains(required)) {
                missing.add(required);
            }
        }

        // Check for unknown parameters
        for (String provided : providedParams) {
            if (!requiredParameters.contains(provided)) {
                unknown.add(provided);
            }
        }

        if (missing.isEmpty() && unknown.isEmpty()) {
            return ValidationResult.success();
        }
        return ValidationResult.failure(missing, unknown);
    }

    /**
     * Represents the result of parameter validation.
     */
    public static class ValidationResult {
        private final boolean valid;
        private final Set<String> missingParameters;
        private final Set<String> unknownParameters;

        private ValidationResult(boolean valid, Set<String> missing, Set<String> unknown) {
            this.valid = valid;
            this.missingParameters = missing != null ? Collections.unmodifiableSet(missing) : Collections.emptySet();
            this.unknownParameters = unknown != null ? Collections.unmodifiableSet(unknown) : Collections.emptySet();
        }

        public static ValidationResult success() {
            return new ValidationResult(true, null, null);
        }

        public static ValidationResult failure(Set<String> missing, Set<String> unknown) {
            return new ValidationResult(false, missing, unknown);
        }

        public boolean isValid() {
            return valid;
        }

        public Set<String> getMissingParameters() {
            return missingParameters;
        }

        public Set<String> getUnknownParameters() {
            return unknownParameters;
        }

        /**
         * Gets a human-readable error message describing the validation issues.
         *
         * @return the error message, or empty string if valid
         */
        public String getErrorMessage() {
            if (valid) {
                return "";
            }

            StringBuilder sb = new StringBuilder();
            if (!missingParameters.isEmpty()) {
                sb.append("Missing required parameter(s): ").append(String.join(", ", missingParameters));
            }
            if (!unknownParameters.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append("; ");
                }
                sb.append("Unknown parameter(s): ").append(String.join(", ", unknownParameters));
            }
            return sb.toString();
        }
    }
}

