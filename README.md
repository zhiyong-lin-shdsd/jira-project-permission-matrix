# Jira Project Permission Matrix

用于 Jira Data Center 的项目权限矩阵插件。插件在项目设置中提供统一的权限视图，帮助项目管理员快速查看用户、用户组及动态主体在当前项目权限方案中的授权情况。

## 兼容性

| 项目 | 版本 |
| --- | --- |
| Jira Data Center | 9.12.0 |
| Atlassian Maven Plugin Suite (AMPS) | 8.16.2 |
| 构建 JDK | Java 17 |
| 插件字节码 | Java 8 |
| 当前插件版本 | 1.2.2 |

## 功能

- 在 **项目设置 → 权限 → 权限矩阵** 中显示插件入口。
- 按“主体 × 项目权限”生成权限矩阵。
- 支持按名称或标识搜索主体。
- 支持按用户、用户组和动态主体过滤。
- 支持中英文界面。
- 仅允许具有“管理项目”权限的用户访问。
- 支持导出带 UTF-8 BOM 的 CSV，方便使用 Excel 打开中文内容。
- CSV 中的权限值仅输出 `Yes` 或 `No`。

## 权限解析规则

插件读取项目当前使用的权限方案，并按照以下方式展示授权结果：

| 权限主体 | 展示方式 |
| --- | --- |
| 直接用户 | 显示用户行及其直接权限 |
| 直接用户组 | 显示用户组行，不自动展开组内用户 |
| 项目角色中的用户 | 将角色权限合并到对应用户行 |
| 项目角色中的用户组 | 显示用户组行，并将角色权限合并到组内有效用户行 |
| 项目负责人 | 将权限合并到项目负责人的用户行 |
| 应用程序访问权 | 将权限合并到拥有至少一个 Jira 应用许可的有效用户行 |
| 报告人、经办人、自定义字段、公开访问等 | 显示为动态主体 |

项目角色本身不会作为单独的主体行显示。

“动态主体”表示权限需要根据具体问题的上下文实时确定。例如，“报告人”权限只有当前问题的报告人才会获得，不能预先映射到某个固定用户。

## CSV 导出

点击页面上的 **导出 CSV** 按钮即可下载当前项目的完整权限矩阵。

CSV 包含以下内容：

- 主体类型
- 主体名称
- 用户名、用户组名或动态主体标识
- 是否有效
- 所有项目权限列，每列的值为 `Yes` 或 `No`

CSV 文件使用 UTF-8 编码并包含 BOM，可直接使用 Microsoft Excel 打开。

## 构建

### 环境要求

- JDK 17
- Maven
- 可访问 Atlassian Maven 仓库

在项目根目录执行：

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 \
PATH=/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH \
mvn clean package
```

构建完成后，插件安装包位于：

```text
target/project-permission-matrix-1.2.2.jar
```

## 安装

1. 使用 Jira 系统管理员账号登录。
2. 进入 **管理应用 → 管理应用**。
3. 点击 **上传应用**。
4. 选择 `project-permission-matrix-1.2.2.jar` 并完成安装。
5. 进入任意项目的 **项目设置 → 权限 → 权限矩阵**。

升级插件时，可以直接上传新版本 JAR，不需要先删除旧版本。

## 项目结构

```text
src/main/java/com/github/zhiyonglin/jira/permissionmatrix/
├── PermissionMatrixModel.java
├── PermissionMatrixService.java
├── ProjectAdminCondition.java
└── ProjectPermissionMatrixServlet.java

src/main/resources/
├── META-INF/spring/plugin-context.xml
├── css/permission-matrix.css
├── js/permission-matrix.js
├── atlassian-plugin.xml
├── project-permission-matrix.properties
└── project-permission-matrix_zh_CN.properties
```

核心组件：

- `PermissionMatrixService`：读取权限方案并解析用户、用户组、项目角色和动态主体。
- `PermissionMatrixModel`：定义权限列、主体行和授权来源模型。
- `ProjectPermissionMatrixServlet`：输出权限矩阵页面和 CSV 文件。
- `ProjectAdminCondition`：控制项目设置菜单入口仅对项目管理员显示。
- `atlassian-plugin.xml`：定义插件模块、Web Resource、菜单和 Servlet。

## 注意事项

- 矩阵反映权限方案中的授权关系，不替代 Jira 针对具体问题执行的最终权限检查。
- 动态主体的实际权限取决于具体问题的报告人、经办人或自定义字段值。
- “应用程序访问权”按照用户是否拥有至少一个 Jira 应用许可进行展示。
- 本插件面向 Jira Data Center 9.12.0；用于其他 Jira 版本前应重新构建并完成兼容性测试。
