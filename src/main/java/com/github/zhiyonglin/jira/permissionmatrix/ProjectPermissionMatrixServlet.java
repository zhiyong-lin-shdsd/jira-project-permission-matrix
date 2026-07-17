package com.github.zhiyonglin.jira.permissionmatrix;

import com.atlassian.jira.component.ComponentAccessor;
import com.atlassian.jira.permission.ProjectPermissions;
import com.atlassian.jira.project.Project;
import com.atlassian.jira.project.ProjectManager;
import com.atlassian.jira.security.JiraAuthenticationContext;
import com.atlassian.jira.security.PermissionManager;
import com.atlassian.jira.user.ApplicationUser;
import com.atlassian.jira.util.I18nHelper;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.util.Set;
import java.util.StringJoiner;

import static com.github.zhiyonglin.jira.permissionmatrix.PermissionMatrixModel.PermissionColumn;
import static com.github.zhiyonglin.jira.permissionmatrix.PermissionMatrixModel.PrincipalRow;

public final class ProjectPermissionMatrixServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String RESOURCE_KEY =
            "com.github.zhiyonglin.jira.project-permission-matrix:matrix-resources";
    private static final String ACTIVE_TAB =
            "com.github.zhiyonglin.jira.project-permission-matrix:permission-matrix-item";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setCharacterEncoding("UTF-8");

        JiraAuthenticationContext authenticationContext = ComponentAccessor.getJiraAuthenticationContext();
        I18nHelper i18n = authenticationContext.getI18nHelper();
        ApplicationUser user = authenticationContext.getLoggedInUser();
        if (user == null) {
            renderError(response, HttpServletResponse.SC_UNAUTHORIZED, i18n.getText("ppm.error.login"));
            return;
        }

        String projectKey = trimToNull(request.getParameter("projectKey"));
        if (projectKey == null) {
            renderError(response, HttpServletResponse.SC_BAD_REQUEST, i18n.getText("ppm.error.project.required"));
            return;
        }

        ProjectManager projectManager = ComponentAccessor.getProjectManager();
        Project project = projectManager.getProjectByCurrentKeyIgnoreCase(projectKey);
        if (project == null) {
            renderError(response, HttpServletResponse.SC_NOT_FOUND, i18n.getText("ppm.error.project.notfound"));
            return;
        }

        PermissionManager permissionManager = ComponentAccessor.getPermissionManager();
        if (!permissionManager.hasPermission(ProjectPermissions.ADMINISTER_PROJECTS, project, user)) {
            renderError(response, HttpServletResponse.SC_FORBIDDEN, i18n.getText("ppm.error.forbidden"));
            return;
        }

        PermissionMatrixModel model = new PermissionMatrixService().build(project, i18n);
        if (model == null) {
            renderError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, i18n.getText("ppm.error.scheme"));
            return;
        }

        if ("csv".equalsIgnoreCase(request.getParameter("format"))) {
            renderCsv(response, project, model, i18n);
            return;
        }

        ComponentAccessor.getWebResourceManager().requireResource(RESOURCE_KEY);
        response.setContentType("text/html;charset=UTF-8");
        renderPage(response.getWriter(), project, model, i18n);
    }

    private void renderPage(
            PrintWriter out,
            Project project,
            PermissionMatrixModel model,
            I18nHelper i18n
    ) {
        out.println("<html>");
        out.println("<head>");
        out.println("<title>" + escape(i18n.getText("ppm.page.title")) + "</title>");
        out.println("<meta name=\"decorator\" content=\"admin\"/>");
        out.println("<meta name=\"projectKey\" content=\"" + escape(project.getKey()) + "\"/>");
        out.println("<meta name=\"admin.active.section\" content=\"atl.jira.proj.config\"/>");
        out.println("<meta name=\"admin.active.tab\" content=\"" + ACTIVE_TAB + "\"/>");
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"ppm-page\">");
        renderHeader(out, project, model, i18n);
        renderToolbar(out, project, i18n);
        renderTable(out, model, i18n);
        renderNote(out, i18n);
        out.println("</div>");
        out.println("</body>");
        out.println("</html>");
    }

    private void renderHeader(
            PrintWriter out,
            Project project,
            PermissionMatrixModel model,
            I18nHelper i18n
    ) {
        out.println("<header class=\"ppm-header\">");
        out.println("<div>");
        out.println("<h1>" + escape(i18n.getText("ppm.page.title")) + "</h1>");
        out.println("<p class=\"ppm-subtitle\">" + escape(i18n.getText("ppm.page.description")) + "</p>");
        out.println("<p class=\"ppm-summary\">"
                + escape(i18n.getText("ppm.summary",
                String.valueOf(model.getRows().size()),
                String.valueOf(model.getPermissions().size())))
                + "</p>");
        out.println("</div>");
        out.println("<div class=\"ppm-scheme\"><strong>"
                + escape(i18n.getText("ppm.scheme.label"))
                + ":</strong> "
                + escape(model.getSchemeName())
                + "<br/><span class=\"ppm-category\">"
                + escape(project.getName() + " (" + project.getKey() + ")")
                + "</span></div>");
        out.println("</header>");
    }

    private void renderToolbar(PrintWriter out, Project project, I18nHelper i18n) {
        out.println("<div class=\"ppm-toolbar\">");
        out.println("<input class=\"text\" type=\"search\" id=\"ppm-search\" autocomplete=\"off\" placeholder=\""
                + escape(i18n.getText("ppm.search.placeholder")) + "\"/>");
        out.println("<select class=\"select\" id=\"ppm-type-filter\">");
        option(out, "all", i18n.getText("ppm.type.all"));
        option(out, "user", i18n.getText("ppm.type.user"));
        option(out, "group", i18n.getText("ppm.type.group"));
        option(out, "dynamic", i18n.getText("ppm.type.dynamic"));
        out.println("</select>");
        out.println("<a class=\"aui-button ppm-export\" href=\"?projectKey="
                + urlEncode(project.getKey())
                + "&amp;format=csv\">"
                + escape(i18n.getText("ppm.export.csv"))
                + "</a>");
        out.println("</div>");
    }

    private void renderTable(PrintWriter out, PermissionMatrixModel model, I18nHelper i18n) {
        out.println("<div class=\"ppm-table-wrap\">");
        out.println("<table class=\"aui ppm-table\" id=\"ppm-permission-table\">");
        out.println("<thead><tr>");
        out.println("<th class=\"ppm-principal-column\">" + escape(i18n.getText("ppm.column.principal")) + "</th>");
        out.println("<th class=\"ppm-type-column\">" + escape(i18n.getText("ppm.column.type")) + "</th>");
        for (PermissionColumn permission : model.getPermissions()) {
            out.println("<th><span class=\"ppm-permission-name\">"
                    + escape(permission.getName())
                    + "</span><span class=\"ppm-category\">"
                    + escape(permission.getCategory())
                    + "</span></th>");
        }
        out.println("</tr></thead>");
        out.println("<tbody>");

        for (PrincipalRow row : model.getRows()) {
            renderRow(out, row, model, i18n);
        }

        out.println("</tbody>");
        out.println("</table>");
        out.println("<div class=\"ppm-no-results\" id=\"ppm-no-results\" hidden>"
                + escape(i18n.getText("ppm.no.rows")) + "</div>");
        out.println("</div>");
    }

    private void renderRow(
            PrintWriter out,
            PrincipalRow row,
            PermissionMatrixModel model,
            I18nHelper i18n
    ) {
        String type = typeValue(row.getType());
        String searchText = (row.getName() + " " + row.getDetail()).toLowerCase(i18n.getLocale());
        out.println("<tr data-type=\"" + type + "\" data-search=\"" + escape(searchText) + "\">");
        out.println("<td class=\"ppm-principal-column\">");
        out.println("<div class=\"ppm-principal\">");
        out.println("<span class=\"ppm-avatar " + avatarClass(row.getType()) + "\">"
                + typeInitial(row.getType()) + "</span>");
        out.println("<span><span class=\"ppm-principal-name\">"
                + escape(row.getName())
                + (!row.isActive() ? " <span class=\"aui-lozenge aui-lozenge-subtle\">"
                + escape(i18n.getText("ppm.status.inactive")) + "</span>" : "")
                + "</span>");
        if (!row.getDetail().isEmpty()) {
            out.println("<span class=\"ppm-principal-detail\">" + escape(row.getDetail()) + "</span>");
        }
        out.println("</span></div></td>");
        out.println("<td class=\"ppm-type-column\"><span class=\"ppm-type-badge\">"
                + escape(typeLabel(row.getType(), i18n)) + "</span></td>");

        for (PermissionColumn permission : model.getPermissions()) {
            Set<String> sources = row.getSources(permission.getKey());
            if (sources.isEmpty()) {
                out.println("<td class=\"ppm-empty\">&ndash;</td>");
            } else {
                out.println("<td><span class=\"ppm-check\" title=\""
                        + escape(joinSources(sources))
                        + "\" aria-label=\""
                        + escape(permission.getName() + ": " + joinSources(sources))
                        + "\">&#10003;</span></td>");
            }
        }
        out.println("</tr>");
    }

    private void renderNote(PrintWriter out, I18nHelper i18n) {
        out.println("<div class=\"aui-message aui-message-info ppm-note\">");
        out.println("<p class=\"title\"><strong>" + escape(i18n.getText("ppm.note.title")) + "</strong></p>");
        out.println("<p>" + escape(i18n.getText("ppm.note.body")) + "</p>");
        out.println("</div>");
    }

    private void renderCsv(
            HttpServletResponse response,
            Project project,
            PermissionMatrixModel model,
            I18nHelper i18n
    ) throws IOException {
        String fileProjectKey = project.getKey().replaceAll("[^A-Za-z0-9_-]", "_");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(
                "Content-Disposition",
                "attachment; filename=\"" + fileProjectKey + "-permission-matrix.csv\""
        );

        PrintWriter out = response.getWriter();
        out.write('\uFEFF');
        out.print(csv(i18n.getText("ppm.column.type")));
        out.print(',');
        out.print(csv(i18n.getText("ppm.column.principal")));
        out.print(',');
        out.print(csv(i18n.getText("ppm.csv.detail")));
        out.print(',');
        out.print(csv(i18n.getText("ppm.csv.active")));
        for (PermissionColumn permission : model.getPermissions()) {
            out.print(',');
            out.print(csv(permission.getName() + " [" + permission.getCategory() + "]"));
        }
        out.print("\r\n");

        for (PrincipalRow row : model.getRows()) {
            out.print(csv(typeLabel(row.getType(), i18n)));
            out.print(',');
            out.print(csv(row.getName()));
            out.print(',');
            out.print(csv(row.getDetail()));
            out.print(',');
            out.print(csv(i18n.getText(row.isActive() ? "ppm.csv.yes" : "ppm.csv.no")));
            for (PermissionColumn permission : model.getPermissions()) {
                out.print(',');
                out.print(csv(i18n.getText(
                        row.getSources(permission.getKey()).isEmpty() ? "ppm.csv.no" : "ppm.csv.yes"
                )));
            }
            out.print("\r\n");
        }
    }

    private void renderError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        out.println("<!doctype html><html><head><meta charset=\"UTF-8\"><title>Error</title></head>");
        out.println("<body><h1>" + status + "</h1><p>" + escape(message) + "</p></body></html>");
    }

    private static void option(PrintWriter out, String value, String label) {
        out.println("<option value=\"" + escape(value) + "\">" + escape(label) + "</option>");
    }

    private static String typeValue(PrincipalRow.Type type) {
        return type.name().toLowerCase();
    }

    private static String avatarClass(PrincipalRow.Type type) {
        if (type == PrincipalRow.Type.GROUP) {
            return "ppm-avatar-group";
        }
        if (type == PrincipalRow.Type.DYNAMIC) {
            return "ppm-avatar-dynamic";
        }
        return "";
    }

    private static String typeInitial(PrincipalRow.Type type) {
        if (type == PrincipalRow.Type.GROUP) {
            return "G";
        }
        if (type == PrincipalRow.Type.DYNAMIC) {
            return "D";
        }
        return "U";
    }

    private static String typeLabel(PrincipalRow.Type type, I18nHelper i18n) {
        if (type == PrincipalRow.Type.GROUP) {
            return i18n.getText("ppm.type.group.short");
        }
        if (type == PrincipalRow.Type.DYNAMIC) {
            return i18n.getText("ppm.type.dynamic.short");
        }
        return i18n.getText("ppm.type.user.short");
    }

    private static String joinSources(Set<String> sources) {
        StringJoiner joiner = new StringJoiner("; ");
        for (String source : sources) {
            joiner.add(source);
        }
        return joiner.toString();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException("UTF-8 is not supported", impossible);
        }
    }

    private static String csv(String value) {
        String safeValue = value == null ? "" : value;
        return "\"" + safeValue.replace("\"", "\"\"") + "\"";
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '&':
                    escaped.append("&amp;");
                    break;
                case '<':
                    escaped.append("&lt;");
                    break;
                case '>':
                    escaped.append("&gt;");
                    break;
                case '"':
                    escaped.append("&quot;");
                    break;
                case '\'':
                    escaped.append("&#39;");
                    break;
                default:
                    escaped.append(character);
            }
        }
        return escaped.toString();
    }
}
