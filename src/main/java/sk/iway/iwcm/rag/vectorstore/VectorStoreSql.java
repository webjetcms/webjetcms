package sk.iway.iwcm.rag.vectorstore;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import sk.iway.iwcm.Tools;
import sk.iway.iwcm.rag.service.RagEntityType;

/** JDBC vector text transport and chunk filters for searches using the table alias c. */
final class VectorStoreSql {
    private VectorStoreSql() {
    }

    static void appendFilters(StringBuilder sql, List<Object> params, RagEntityType entityType, Integer domainId,
                              String language, Map<String, Object> options, VectorStoreType backend) {
        if (entityType != null) {
            sql.append(" AND c.entity_type = ?");
            params.add(entityType.name());
        }
        if (domainId != null) {
            sql.append(" AND c.domain_id = ?");
            params.add(domainId);
        }
        if (Tools.isNotEmpty(language)) {
            sql.append(" AND c.language = ?");
            params.add(language);
        }
        if (options == null) return;
        if (entityType == RagEntityType.MARKDOWN) {
            List<?> roots = options.get("sourceRoot") instanceof String root ? List.of(root) :
                options.get("sourceRoots") instanceof List<?> values ? values : null;
            if (roots == null) return;
            sql.append(" AND (1=0");
            for (Object value : roots) {
                if (value instanceof String root) {
                    String pattern = root.replace("!", "!!").replace("%", "!%").replace("_", "!_");
                    if (backend == VectorStoreType.MSSQL) pattern = pattern.replace("[", "![");
                    sql.append(backend == VectorStoreType.MARIADB
                        ? " OR c.source_path LIKE BINARY ? ESCAPE '!'"
                        : " OR c.source_path LIKE ? ESCAPE '!'");
                    params.add(pattern + "/%");
                }
            }
            sql.append(")");
        } else if (entityType == RagEntityType.DOCUMENT) {
            StringJoiner groups = new StringJoiner(" OR ");
            appendGroups(groups, params, "c.root_group_l1", options.get("rootGroupL1"), backend);
            appendGroups(groups, params, "c.root_group_l2", options.get("rootGroupL2"), backend);
            appendGroups(groups, params, "c.root_group_l3", options.get("rootGroupL3"), backend);
            appendGroups(groups, params, "c.group_id", options.get("rootGroups"), backend);
            if (groups.length() > 0) sql.append(" AND (").append(groups).append(")");
        }
    }

    private static void appendGroups(StringJoiner groups, List<Object> params, String column, Object values,
                                     VectorStoreType backend) {
        if (!(values instanceof Collection<?> collection)) return;
        StringJoiner ids = new StringJoiner(", ");
        for (Object value : collection) {
            if (value instanceof Integer id) {
                // SQL Server limits a statement to 2,100 parameters. Group IDs are typed integers.
                if (backend == VectorStoreType.MSSQL) {
                    ids.add(id.toString());
                } else {
                    ids.add("?");
                    params.add(id);
                }
            }
        }
        if (ids.length() > 0) groups.add(column + " IN (" + ids + ")");
    }

    /**
     * Serializes vector components in a JSON array for JDBC text transport.
     *
     * @param embedding vector components in dimension order
     * @return comma-separated vector enclosed in brackets
     */
    static String vectorToString(float[] embedding) {
        StringBuilder result = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) result.append(",");
            result.append(embedding[i]);
        }
        return result.append("]").toString();
    }

    /**
     * Parses a JSON array of vector components.
     *
     * @param vector vector text, possibly null or empty
     * @return parsed components, or an empty array for missing or empty bracket contents
     */
    static float[] parseVector(String vector) {
        if (vector == null || vector.length() < 2) return new float[0];

        String inner = vector.substring(1, vector.length() - 1).trim();
        if (inner.isEmpty()) return new float[0];

        String[] parts = inner.split(",");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = Float.parseFloat(parts[i].trim());
        }
        return result;
    }
}
