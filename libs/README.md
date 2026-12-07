# libs/

将主模组构建产物放入本目录，例如：

```
star_rail_express-4.3.0.jar
```

获取方式：在上级 StarRailExpress 根目录执行

```
./gradlew build
```

产物位于 `../build/libs/star_rail_express-<version>.jar`（不要带 `-sources` 后缀）。

若上级已构建，`build.gradle` 也会自动从 `../build/libs` 解析，无需手动复制。

**不要**把会执行逻辑的完整 Wathe 当作依赖引用；需要时使用主项目 `libs/wathe-1.3.2.jar` 空壳。

## Habitrain Core（角色扩展 API v2）

运行时需加载 Habitrain Core。编译期：

1. 优先：将 `habitrain_core-*.jar` 放入本目录（或设 `HABITRAIN_CORE_JAR`）；
2. 否则使用 `src/main/java/com/habitrain/...` 最小 API 桩（`jar` 任务会排除，不打进发布包）。

角色通过 `fabric.mod.json` 注册：

- `habitrain:role_extensions` → common（ADD / hooks / state / …）
- `habitrain:role_client_extensions` → client（直觉 / 名牌 / HUD / …）

