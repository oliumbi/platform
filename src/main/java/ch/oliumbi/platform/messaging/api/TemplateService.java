package ch.oliumbi.platform.messaging.api;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class TemplateService {

    private static final Pattern KEY = Pattern.compile("^[a-z0-9]+(?:[.-][a-z0-9]+)*@v[0-9]+$");
    private static final Pattern VARIABLE = Pattern.compile("\\{\\{([a-zA-Z0-9_.-]+)}}");

    public String render(String key, Map<String, ?> values) {
        if (!KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid template key: " + key);
        }
        var resource = new ClassPathResource("templates/" + key + ".txt");
        if (!resource.exists()) {
            throw new IllegalStateException("Template not found: " + key);
        }
        try {
            var template = resource.getContentAsString(StandardCharsets.UTF_8);
            var matcher = VARIABLE.matcher(template);
            var result = new StringBuilder();
            while (matcher.find()) {
                var name = matcher.group(1);
                if (!values.containsKey(name)) {
                    throw new IllegalStateException("Missing template value '" + name + "' for " + key);
                }
                matcher.appendReplacement(result, Matcher.quoteReplacement(String.valueOf(values.get(name))));
            }
            matcher.appendTail(result);
            return result.toString();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read template " + key, exception);
        }
    }
}
