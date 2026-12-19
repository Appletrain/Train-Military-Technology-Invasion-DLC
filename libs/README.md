# libs/

SRE 和 Core 由 Gradle 从 Maven 解析，无需将主模组 JAR 复制到本目录。工作区使用 `./build-all.sh` 或 `.\build-all.ps1` 按依赖顺序构建。Wathe 等第三方编译依赖由工作区同步到 `shared-libs/`。

## V3 角色接入

角色使用 SRE 5.1.0 的 `:api`、`:role-api` 和 Core 2.2.0 的 `:api` 编译。运行时使用完整模组。角色文件位于 `data/qihai/sre_roles/` 和 `assets/qihai/sre_roles/`。

- `sre:role_bootstrap` 通过 `QihaiRoleExtensionProvider` 绑定行为。
- `sre:role_client_bootstrap` 通过 `QihaiRoleClientExtensionProvider` 绑定直觉与名牌。
