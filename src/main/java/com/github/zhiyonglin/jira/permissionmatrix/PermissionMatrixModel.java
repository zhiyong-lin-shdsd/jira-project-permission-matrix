package com.github.zhiyonglin.jira.permissionmatrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PermissionMatrixModel {
    private final String schemeName;
    private final List<PermissionColumn> permissions;
    private final List<PrincipalRow> rows;

    PermissionMatrixModel(String schemeName, List<PermissionColumn> permissions, List<PrincipalRow> rows) {
        this.schemeName = schemeName;
        this.permissions = Collections.unmodifiableList(new ArrayList<>(permissions));
        this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
    }

    String getSchemeName() {
        return schemeName;
    }

    List<PermissionColumn> getPermissions() {
        return permissions;
    }

    List<PrincipalRow> getRows() {
        return rows;
    }

    static final class PermissionColumn {
        private final String key;
        private final String name;
        private final String category;
        private final int categoryOrder;

        PermissionColumn(String key, String name, String category, int categoryOrder) {
            this.key = key;
            this.name = name;
            this.category = category;
            this.categoryOrder = categoryOrder;
        }

        String getKey() {
            return key;
        }

        String getName() {
            return name;
        }

        String getCategory() {
            return category;
        }

        int getCategoryOrder() {
            return categoryOrder;
        }
    }

    static final class PrincipalRow {
        enum Type {
            USER,
            GROUP,
            DYNAMIC
        }

        private final String id;
        private final Type type;
        private final String name;
        private final String detail;
        private final boolean active;
        private final Map<String, Set<String>> grants = new LinkedHashMap<>();

        PrincipalRow(String id, Type type, String name, String detail, boolean active) {
            this.id = id;
            this.type = type;
            this.name = name;
            this.detail = detail;
            this.active = active;
        }

        void grant(String permissionKey, String source) {
            grants.computeIfAbsent(permissionKey, ignored -> new LinkedHashSet<>()).add(source);
        }

        String getId() {
            return id;
        }

        Type getType() {
            return type;
        }

        String getName() {
            return name;
        }

        String getDetail() {
            return detail;
        }

        boolean isActive() {
            return active;
        }

        Set<String> getSources(String permissionKey) {
            Set<String> sources = grants.get(permissionKey);
            return sources == null ? Collections.emptySet() : sources;
        }
    }
}
