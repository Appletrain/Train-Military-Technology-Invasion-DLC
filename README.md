# QiHai — StarRailExpress 附属模组

独立 Fabric 扩展项目，依赖主模组 `starrailexpress`（MC 1.21.1）。

## 环境

- JDK 21
- 与主项目一致的 Minecraft / Fabric Loader

## 首次准备

1. 在**上级**主项目目录构建 StarRailExpress：

```bat
cd ..
gradlew.bat build
```

2. （可选）将 `../build/libs/star_rail_express-*.jar` 复制到 `qihai/libs/`。  
   若不复制，`build.gradle` 会自动尝试使用 `../build/libs` 中的产物。

3. 回到本目录同步 / 构建：

```bat
gradlew.bat genSources
gradlew.bat build
```

## 常用命令

| 命令 | 说明 |
|------|------|
| `gradlew.bat build` | 编译打包 → `build/libs/` |
| `gradlew.bat runClient` | 启动测试客户端 |
| `gradlew.bat runServer` | 启动测试服务端 |
| `gradlew.bat clean` | 清理构建 |

## 目录结构

```
qihai/
├── src/main/java/io/qihai/
│   ├── QihaiMod.java              # 主入口
│   ├── client/QihaiClient.java    # 客户端入口
│   └── register/QihaiRoles.java   # 角色注册占位
├── src/main/resources/
│   ├── fabric.mod.json
│   ├── qihai.mixins.json
│   └── assets/qihai/lang/
└── libs/                          # 放置主模组 JAR（可选）
```

## 开发指引

- 主项目文档：`../docs/创建模组.md`、`../docs/api.md`、`../CreateExtention.md`
- 职业数据优先用 `RoleData` / `SRERole.setRoleData`，**尽量不用 CCA**
- 语言键优先补全 `zh_cn.json`
- **不要引用会执行逻辑的 Wathe 库**（会导致崩溃）

## 下一步

在 `QihaiMod.onInitialize()` 中调用注册逻辑，于 `register/` 下添加角色、事件、物品等。
