package com.github.zhiyonglin.jira.permissionmatrix;

import com.atlassian.crowd.embedded.api.Group;
import com.atlassian.jira.application.ApplicationRoleManager;
import com.atlassian.jira.component.ComponentAccessor;
import com.atlassian.jira.permission.PermissionSchemeEntry;
import com.atlassian.jira.permission.PermissionSchemeManager;
import com.atlassian.jira.permission.ProjectPermission;
import com.atlassian.jira.project.Project;
import com.atlassian.jira.scheme.Scheme;
import com.atlassian.jira.security.PermissionManager;
import com.atlassian.jira.security.groups.GroupManager;
import com.atlassian.jira.security.roles.ProjectRole;
import com.atlassian.jira.security.roles.ProjectRoleActor;
import com.atlassian.jira.security.roles.ProjectRoleActors;
import com.atlassian.jira.security.roles.ProjectRoleManager;
import com.atlassian.jira.security.roles.RoleActor;
import com.atlassian.jira.user.ApplicationUser;
import com.atlassian.jira.user.util.UserManager;
import com.atlassian.jira.util.I18nHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.github.zhiyonglin.jira.permissionmatrix.PermissionMatrixModel.PermissionColumn;
import static com.github.zhiyonglin.jira.permissionmatrix.PermissionMatrixModel.PrincipalRow;

final class PermissionMatrixService {
    private static final String TYPE_GROUP = "group";
    private static final String TYPE_USER = "user";
    private static final String TYPE_PROJECT_ROLE = "projectrole";
    private static final String TYPE_REPORTER = "reporter";
    private static final String TYPE_PROJECT_LEAD = "lead";
    private static final String TYPE_ASSIGNEE = "assignee";
    private static final String TYPE_USER_CUSTOM_FIELD = "userCF";
    private static final String TYPE_GROUP_CUSTOM_FIELD = "groupCF";
    private static final String TYPE_REPORTER_CREATE = "reportercreate";
    private static final String TYPE_ASSIGNEE_ASSIGNABLE = "assigneeassignable";
    private static final String TYPE_APPLICATION_ROLE = "applicationRole";

    private final PermissionManager permissionManager;
    private final PermissionSchemeManager permissionSchemeManager;
    private final ProjectRoleManager projectRoleManager;
    private final UserManager userManager;
    private final GroupManager groupManager;
    private final ApplicationRoleManager applicationRoleManager;

    PermissionMatrixService() {
        this(
                ComponentAccessor.getPermissionManager(),
                ComponentAccessor.getPermissionSchemeManager(),
                ComponentAccessor.getComponent(ProjectRoleManager.class),
                ComponentAccessor.getUserManager(),
                ComponentAccessor.getGroupManager(),
                ComponentAccessor.getComponent(ApplicationRoleManager.class)
        );
    }

    PermissionMatrixService(
            PermissionManager permissionManager,
            PermissionSchemeManager permissionSchemeManager,
            ProjectRoleManager projectRoleManager,
            UserManager userManager,
            GroupManager groupManager,
            ApplicationRoleManager applicationRoleManager
    ) {
        this.permissionManager = permissionManager;
        this.permissionSchemeManager = permissionSchemeManager;
        this.projectRoleManager = projectRoleManager;
        this.userManager = userManager;
        this.groupManager = groupManager;
        this.applicationRoleManager = applicationRoleManager;
    }

    PermissionMatrixModel build(Project project, I18nHelper i18n) {
        Long schemeId = permissionSchemeManager.getSchemeIdFor(project);
        if (schemeId == null) {
            return null;
        }

        Scheme scheme = permissionSchemeManager.getSchemeObject(schemeId);
        if (scheme == null) {
            return null;
        }

        List<PermissionColumn> columns = buildPermissionColumns(i18n);
        Map<String, PrincipalRow> rows = new LinkedHashMap<>();

        for (PermissionColumn column : columns) {
            Collection<PermissionSchemeEntry> entries =
                    permissionSchemeManager.getPermissionSchemeEntries(schemeId, permissionKey(column));
            for (PermissionSchemeEntry entry : entries) {
                addEntry(rows, project, column.getKey(), entry, i18n);
            }
        }

        List<PrincipalRow> sortedRows = new ArrayList<>(rows.values());
        sortedRows.sort(Comparator
                .comparing((PrincipalRow row) -> row.getType().ordinal())
                .thenComparing(PrincipalRow::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(PrincipalRow::getId));

        return new PermissionMatrixModel(scheme.getName(), columns, sortedRows);
    }

    private List<PermissionColumn> buildPermissionColumns(I18nHelper i18n) {
        List<PermissionColumn> columns = new ArrayList<>();
        for (ProjectPermission permission : permissionManager.getAllProjectPermissions()) {
            String categoryKey = "ppm.category." + permission.getCategory().name();
            columns.add(new PermissionColumn(
                    permission.getKey(),
                    i18n.getText(permission.getNameI18nKey()),
                    i18n.getText(categoryKey),
                    permission.getCategory().ordinal()
            ));
        }
        columns.sort(Comparator
                .comparingInt(PermissionColumn::getCategoryOrder)
                .thenComparing(PermissionColumn::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(PermissionColumn::getKey));
        return columns;
    }

    private com.atlassian.jira.security.plugin.ProjectPermissionKey permissionKey(PermissionColumn column) {
        return new com.atlassian.jira.security.plugin.ProjectPermissionKey(column.getKey());
    }

    private void addEntry(
            Map<String, PrincipalRow> rows,
            Project project,
            String permissionKey,
            PermissionSchemeEntry entry,
            I18nHelper i18n
    ) {
        String type = entry.getType();
        String parameter = entry.getParameter();

        if (TYPE_USER.equals(type)) {
            addUser(rows, parameter, permissionKey, i18n.getText("ppm.source.direct.user"), i18n);
        } else if (TYPE_GROUP.equals(type) && hasText(parameter)) {
            addGroup(rows, parameter, permissionKey, i18n.getText("ppm.source.direct.group"), i18n);
        } else if (TYPE_GROUP.equals(type)) {
            addDynamic(rows, "public", i18n.getText("ppm.source.public"), "", permissionKey,
                    i18n.getText("ppm.source.public"));
        } else if (TYPE_PROJECT_ROLE.equals(type)) {
            addProjectRole(rows, project, parameter, permissionKey, i18n);
        } else if (TYPE_PROJECT_LEAD.equals(type)) {
            ApplicationUser lead = project.getProjectLead();
            if (lead != null) {
                addUser(rows, lead, permissionKey, i18n.getText("ppm.source.project.lead"));
            }
        } else if (TYPE_APPLICATION_ROLE.equals(type)) {
            addApplicationRole(rows, permissionKey, i18n);
        } else if (TYPE_REPORTER.equals(type)) {
            addDynamic(rows, TYPE_REPORTER, i18n.getText("ppm.source.reporter"), "", permissionKey,
                    i18n.getText("ppm.source.reporter"));
        } else if (TYPE_ASSIGNEE.equals(type)) {
            addDynamic(rows, TYPE_ASSIGNEE, i18n.getText("ppm.source.assignee"), "", permissionKey,
                    i18n.getText("ppm.source.assignee"));
        } else if (TYPE_USER_CUSTOM_FIELD.equals(type)) {
            String label = i18n.getText("ppm.source.usercf", safe(parameter));
            addDynamic(rows, TYPE_USER_CUSTOM_FIELD + ":" + safe(parameter), label, safe(parameter), permissionKey, label);
        } else if (TYPE_GROUP_CUSTOM_FIELD.equals(type)) {
            String label = i18n.getText("ppm.source.groupcf", safe(parameter));
            addDynamic(rows, TYPE_GROUP_CUSTOM_FIELD + ":" + safe(parameter), label, safe(parameter), permissionKey, label);
        } else if (TYPE_REPORTER_CREATE.equals(type)) {
            String label = i18n.getText("ppm.source.reportercreate");
            addDynamic(rows, TYPE_REPORTER_CREATE, label, "", permissionKey, label);
        } else if (TYPE_ASSIGNEE_ASSIGNABLE.equals(type)) {
            String label = i18n.getText("ppm.source.assigneeassignable");
            addDynamic(rows, TYPE_ASSIGNEE_ASSIGNABLE, label, "", permissionKey, label);
        } else {
            String descriptor = type + (hasText(parameter) ? ": " + parameter : "");
            String label = i18n.getText("ppm.source.unknown", descriptor);
            addDynamic(rows, "unknown:" + descriptor, label, descriptor, permissionKey, label);
        }
    }

    private void addProjectRole(
            Map<String, PrincipalRow> rows,
            Project project,
            String parameter,
            String permissionKey,
            I18nHelper i18n
    ) {
        Long roleId = parseLong(parameter);
        ProjectRole role = roleId == null ? null : projectRoleManager.getProjectRole(roleId);
        if (role == null) {
            return;
        }

        String source = i18n.getText("ppm.source.project.role", role.getName());
        ProjectRoleActors actors = projectRoleManager.getProjectRoleActors(role, project);
        if (actors == null) {
            return;
        }

        for (RoleActor actor : actors.getRoleActors()) {
            if (ProjectRoleActor.USER_ROLE_ACTOR_TYPE.equals(actor.getType())) {
                addUser(rows, actor.getParameter(), permissionKey, source, i18n);
            } else if (ProjectRoleActor.GROUP_ROLE_ACTOR_TYPE.equals(actor.getType())) {
                addGroup(rows, actor.getParameter(), permissionKey, source, i18n);
                addUsersInGroup(rows, actor.getParameter(), permissionKey, source);
            } else {
                Set<ApplicationUser> users = actor.getUsers();
                for (ApplicationUser user : users) {
                    addUser(rows, user, permissionKey, source);
                }
            }
        }
    }

    private void addApplicationRole(
            Map<String, PrincipalRow> rows,
            String permissionKey,
            I18nHelper i18n
    ) {
        String source = i18n.getText("ppm.source.application.licensed");
        for (ApplicationUser user : userManager.getAllApplicationUsers()) {
            if (user.isActive() && applicationRoleManager.hasAnyRole(user)) {
                addUser(rows, user, permissionKey, source);
            }
        }
    }

    private void addUsersInGroup(
            Map<String, PrincipalRow> rows,
            String groupName,
            String permissionKey,
            String source
    ) {
        if (!hasText(groupName)) {
            return;
        }
        Group group = groupManager.getGroup(groupName);
        if (group == null) {
            return;
        }
        for (ApplicationUser user : groupManager.getUsersInGroup(group)) {
            if (user.isActive()) {
                addUser(rows, user, permissionKey, source);
            }
        }
    }

    private void addUser(
            Map<String, PrincipalRow> rows,
            String userIdentifier,
            String permissionKey,
            String source,
            I18nHelper i18n
    ) {
        ApplicationUser user = null;
        if (hasText(userIdentifier)) {
            user = userManager.getUserByKey(userIdentifier);
            if (user == null) {
                user = userManager.getUserByName(userIdentifier);
            }
        }

        if (user != null) {
            addUser(rows, user, permissionKey, source);
        } else {
            String identifier = safe(userIdentifier);
            PrincipalRow row = rows.computeIfAbsent(
                    "USER:" + identifier.toLowerCase(Locale.ROOT),
                    ignored -> new PrincipalRow(
                            "USER:" + identifier,
                            PrincipalRow.Type.USER,
                            i18n.getText("ppm.deleted.user", identifier),
                            identifier,
                            false
                    )
            );
            row.grant(permissionKey, source);
        }
    }

    private void addUser(
            Map<String, PrincipalRow> rows,
            ApplicationUser user,
            String permissionKey,
            String source
    ) {
        String id = "USER:" + user.getKey();
        PrincipalRow row = rows.computeIfAbsent(
                id,
                ignored -> new PrincipalRow(
                        id,
                        PrincipalRow.Type.USER,
                        user.getDisplayName(),
                        user.getUsername(),
                        user.isActive()
                )
        );
        row.grant(permissionKey, source);
    }

    private void addGroup(
            Map<String, PrincipalRow> rows,
            String groupName,
            String permissionKey,
            String source,
            I18nHelper i18n
    ) {
        Group group = hasText(groupName) ? groupManager.getGroup(groupName) : null;
        if (group != null) {
            addGroup(rows, group, permissionKey, source);
        } else {
            String identifier = safe(groupName);
            String id = "GROUP:" + identifier.toLowerCase(Locale.ROOT);
            PrincipalRow row = rows.computeIfAbsent(
                    id,
                    ignored -> new PrincipalRow(
                            id,
                            PrincipalRow.Type.GROUP,
                            i18n.getText("ppm.deleted.group", identifier),
                            identifier,
                            false
                    )
            );
            row.grant(permissionKey, source);
        }
    }

    private void addGroup(
            Map<String, PrincipalRow> rows,
            Group group,
            String permissionKey,
            String source
    ) {
        String id = "GROUP:" + group.getName().toLowerCase(Locale.ROOT);
        PrincipalRow row = rows.computeIfAbsent(
                id,
                ignored -> new PrincipalRow(
                        id,
                        PrincipalRow.Type.GROUP,
                        group.getName(),
                        "",
                        true
                )
        );
        row.grant(permissionKey, source);
    }

    private void addDynamic(
            Map<String, PrincipalRow> rows,
            String idSuffix,
            String name,
            String detail,
            String permissionKey,
            String source
    ) {
        String id = "DYNAMIC:" + idSuffix;
        PrincipalRow row = rows.computeIfAbsent(
                id,
                ignored -> new PrincipalRow(id, PrincipalRow.Type.DYNAMIC, name, detail, true)
        );
        row.grant(permissionKey, source);
    }

    private static Long parseLong(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
