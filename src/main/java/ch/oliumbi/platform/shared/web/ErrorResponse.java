package ch.oliumbi.platform.shared.web;

import java.util.List;
import java.util.Map;

public record ErrorResponse(ErrorBody error) {

    public static ErrorResponse of(
            String code, String message, String requestId, List<FieldError> fields, Map<String, Object> details) {
        return new ErrorResponse(new ErrorBody(
                code, message, requestId, fields == null ? List.of() : fields, details == null ? Map.of() : details));
    }

    public record ErrorBody(
            String code, String message, String requestId, List<FieldError> fields, Map<String, Object> details) {}

    public record FieldError(String path, String code, Map<String, Object> params) {}
}
