package com.devopshub.catalog.importer;

import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.Lifecycle;
import com.devopshub.common.error.DevOpsHubException;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses a Backstage-flavoured descriptor:
 * <pre>
 * apiVersion: devopshub/v1
 * kind: Component
 * metadata: { name, description, tags: [] }
 * spec: { type: service|library|website|data-pipeline, lifecycle: experimental|production|deprecated,
 *         techStack: [], dependsOn: [slug] }
 * </pre>
 * Uses SnakeYAML's safe constructor so arbitrary classes can never be instantiated from remote YAML.
 */
@Component
public class CatalogInfoParser {

    public CatalogInfo parse(String yaml) {
        Object root;
        try {
            LoaderOptions options = new LoaderOptions();
            options.setMaxAliasesForCollections(10);
            options.setAllowDuplicateKeys(false);
            root = new Yaml(new SafeConstructor(options)).load(yaml);
        } catch (RuntimeException ex) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_INVALID", "catalog-info.yaml is not valid YAML");
        }
        if (!(root instanceof Map<?, ?> doc)) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_INVALID", "catalog-info.yaml must be a YAML mapping");
        }
        Map<?, ?> metadata = map(doc.get("metadata"));
        Map<?, ?> spec = map(doc.get("spec"));
        String kindValue = string(doc.get("kind"));
        if (kindValue != null && !"component".equalsIgnoreCase(kindValue)) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_UNSUPPORTED_KIND", "Only 'kind: Component' can be imported");
        }
        String name = string(metadata.get("name"));
        if (name == null || name.isBlank()) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_INVALID", "metadata.name is required");
        }
        return new CatalogInfo(
                name.trim(),
                truncate(string(metadata.get("description")), 500),
                kind(string(spec.get("type"))),
                lifecycle(string(spec.get("lifecycle"))),
                strings(metadata.get("tags")),
                strings(spec.get("techStack")),
                strings(spec.get("dependsOn")));
    }

    private static ComponentKind kind(String value) {
        if (value == null) {
            return ComponentKind.SERVICE;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "service" -> ComponentKind.SERVICE;
            case "library" -> ComponentKind.LIBRARY;
            case "website" -> ComponentKind.WEBSITE;
            case "data-pipeline", "data_pipeline" -> ComponentKind.DATA_PIPELINE;
            default -> throw DevOpsHubException.badRequest("CATALOG_INFO_INVALID", "Unknown spec.type '" + value + "'");
        };
    }

    private static Lifecycle lifecycle(String value) {
        if (value == null) {
            return Lifecycle.EXPERIMENTAL;
        }
        try {
            return Lifecycle.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_INVALID", "Unknown spec.lifecycle '" + value + "'");
        }
    }

    private static Map<?, ?> map(Object value) {
        return value instanceof Map<?, ?> m ? m : Map.of();
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static List<String> strings(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().filter(v -> v != null).map(String::valueOf).map(String::trim)
                    .filter(s -> !s.isEmpty()).limit(20).toList();
        }
        return List.of();
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
