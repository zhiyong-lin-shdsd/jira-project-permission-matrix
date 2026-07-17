package com.github.zhiyonglin.jira.permissionmatrix;

import com.atlassian.jira.component.ComponentAccessor;
import com.atlassian.jira.permission.ProjectPermissions;
import com.atlassian.jira.plugin.webfragment.conditions.AbstractJiraCondition;
import com.atlassian.jira.plugin.webfragment.model.JiraHelper;
import com.atlassian.jira.project.Project;
import com.atlassian.jira.user.ApplicationUser;

public final class ProjectAdminCondition extends AbstractJiraCondition {
    @Override
    public boolean shouldDisplay(ApplicationUser user, JiraHelper jiraHelper) {
        Project project = jiraHelper == null ? null : jiraHelper.getProjectObject();
        return user != null
                && project != null
                && ComponentAccessor.getPermissionManager()
                .hasPermission(ProjectPermissions.ADMINISTER_PROJECTS, project, user);
    }
}
