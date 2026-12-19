# QiHai — StarRailExpress 附属模组

使用 Minecraft 1.21.1、Java 21、Fabric Loader 0.18.2+ 和 Fabric API。角色 API v3 依赖 StarRailExpress 5.1.0 与 Habitrain Core 2.2.0。

## 角色接入

- 11 份角色定义位于 `src/main/resources/data/qihai/sre_roles/`，客户端展示资源位于 `src/main/resources/assets/qihai/sre_roles/`。
- `QihaiRoleExtensionProvider` 通过 `sre:role_bootstrap` 绑定服务端行为，`QihaiRoleClientExtensionProvider` 通过 `sre:role_client_bootstrap` 绑定客户端行为。
- “最后的希望”的换角限制见 `last_hope.json`。检查点通过 `ItemCooldownModifierApi.snapshot` 和 `restore` 保存与恢复实际剩余时间，恢复时不重复应用倍率。
- 训练假人实现 `TransientDummyMarker`，由 `RoleActionContext.spawnTransientDummy` 放入当前服务器的玩家列表。底层引擎跳过存档读写，首次加入时调用 `prepareSpawn` 设置位置。

## 构建

在 Appletrain 根目录运行 `./sync.sh` 和 `./build-all.sh`。Windows PowerShell 对应命令为 `.\sync.ps1` 和 `.\build-all.ps1`。工作区按依赖顺序发布内部 Maven 包，第三方依赖放在 `shared-libs/`。

上游已发布到本地 Maven 后，在 `mods/qihai` 运行以下命令。Windows 使用 `.\gradlew.bat`。

| 命令 | 用途 |
|------|------|
| `./gradlew build --no-daemon` | 编译、测试并把发布包归集到工作区 `dist/` |
| `./gradlew runClient --no-daemon` | 启动测试客户端 |
| `./gradlew runServer --no-daemon` | 启动测试服务端 |
