package cake.web.exception;

import javax.servlet.http.HttpServletRequest;

import tools.jackson.core.JacksonException;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * A bad request body remains an IllegalArgumentException for HttpDataHandle callers.
 * The mapper can report it separately without echoing Jackson's input values.
 */
public final class JsonBodyException extends IllegalArgumentException {
    private final String path;
    private final String method;
    private final String field;

    private JsonBodyException(HttpServletRequest request, String field, String detail, JacksonException cause) {
        super(detail, cause);
        this.path = request.getRequestURI();
        this.method = request.getMethod();
        this.field = field;
    }

    public static JsonBodyException malformed(HttpServletRequest request, JacksonException cause) {
        TokenStreamLocation location = cause.getLocation();
        String detail = "Invalid JSON syntax";
        if (location != null && location.getLineNr() > 0) {
            detail += " at line " + location.getLineNr() + ", column " + location.getColumnNr();
        }
        return new JsonBodyException(request, null, detail, cause);
    }

    public static JsonBodyException missingKey(HttpServletRequest request, String key) {
        return new JsonBodyException(request, key, "Expected a JSON object under '" + key + "'", null);
    }

    public static JsonBodyException invalidValue(HttpServletRequest request, MismatchedInputException cause) {
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference part : cause.getPath()) {
            if (part.getIndex() >= 0) {
                field.append('[').append(part.getIndex()).append(']');
            } else if (part.getPropertyName() != null) {
                if (!field.isEmpty()) {
                    field.append('.');
                }
                field.append(part.getPropertyName());
            }
        }
        return new JsonBodyException(request, field.isEmpty() ? null : field.toString(),
                expectedValue(cause.getTargetType()), cause);
    }

    private static String expectedValue(Class<?> type) {
        if (type == String.class) {
            return "Expected a string";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "Expected a boolean";
        }
        if (type != null && (Number.class.isAssignableFrom(type)
                || (type.isPrimitive() && type != char.class && type != void.class))) {
            return "Expected a number";
        }
        return "Value does not match the expected type";
    }

    public String getPath() {
        return path;
    }

    public String getMethod() {
        return method;
    }

    public String getField() {
        return field;
    }
}
