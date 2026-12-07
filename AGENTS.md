# AGENTS.md — QiHai（启海）

## 项目概要

Fabric 1.21.1 附属模组，扩展星穹列车 / StarRailExpress（SRE）。  
mod id：`qihai`；包根：`io.qihai`；资源根：`src/main/resources/assets/qihai/`。

主要方向：安德森阵营（员工 / 潜伏 / 猎鹰）、最后的希望、更老的设陷者、管理面板、训练场假人、自定义枪械与道具。

工作前必读（上级主仓）：

- `../ai_doc.md`
- `../CLAUDE.md`
- `../docs/*.md`（API 可能过时，**以代码为准**）
- `../docs/角色开发指南.md`、`../docs/创建模组.md`、`../CreateExtention.md`

文件内 AI 提示词与注释必须遵守，不可忽略。

## 构建 & 运行

Windows（本仓自带 wrapper）：

```bat
gradlew.bat build
gradlew.bat runClient
gradlew.bat clean
```

推荐环境：

- JDK 21（例如 `JAVA_HOME=C:\Users\24138\.jdks\temurin-21`）
- 本地 Gradle 缓存：`GRADLE_USER_HOME=C:\Users\24138\.gradle`（避免沙箱空缓存）
- 在 **`qihai/`** 目录构建；根工程可能因外网/Modrinth 解析失败

交付约定：

- `remapJar` 产物名当前为 `qihai3.3.5.jar`（见 `build.gradle` `archiveFileName`）
- `stripModDepends`：最终 jar 内 `fabric.mod.json` **不得**含 `depends` / `suggests` / `recommends` / `breaks` / `conflicts`
- **不要擅自改** `gradle.properties` 中的 `mod_version`；版本号由人工改
- 尽量不引入新依赖；若必须引入，用在线坐标下载，不要直接丢 JAR 进仓（`libs/` 已有本地依赖除外）

首次准备：上级主仓先 `gradlew.bat build`，可选将 `../build/libs/star_rail_express-*.jar` 放到 `qihai/libs/`。

## 重要架构

- **一个 mod ID**：`qihai`
- **入口**：`QihaiMod`（main）→ `QihaiClient`（client）→ `QihaiVoiceChatPlugin`（voicechat）
- **角色注册（Habitrain v2）**：
  - `habitrain:role_extensions` → `QihaiRoleExtensionProvider`
  - `habitrain:role_client_extensions` → `QihaiRoleClientExtensionProvider`
  - 处理器集中在 `register/QihaiRoles.register()`（事件、技能、胜负拦截等）
- **包结构（概要）**：
  - `role/` — 职业与胜负 / 刷新逻辑（`anderson*`、`lasthope/`、`oldertrapper/`、`falcon/`、`goc/`、`merchant/`）
  - `modifier/` — 修饰符（如「最后的希望？」）
  - `content/` — 物品、实体、管理面板、GUI
  - `network/` — CustomPacketPayload（约 55 个）
  - `client/` — HUD、按键、渲染、客户端命令
  - `register/` — 物品 / 实体 / 声音 / 角色处理器入口
  - `mixin/`、`mixin/client/` — 尽量少用；优先 Event / API
- **职业数据**：优先 `SRERole.setRoleData(...)` + `RoleData` / `SimpleRoleData`  
  获取：`RoleData.getNullable(Class, player)` / `getOptional(...)`  
  **尽量不用 CCA**；冷却推荐 `level.getGameTime() + duration`，重大变更再同步（勿每 tick 狂 sync）
- **语言**：翻译键；优先补全 `assets/qihai/lang/zh_cn.json`（及 intro 相关命名空间）
- **禁止**：引用会执行逻辑的 Wathe 库（会导致崩溃）

## 核心玩法约定（当前实现）

### 更老的设陷者（杀手）

- 标准杀手商店；储存充能上限 3 / 开局 3 / 30s 回 1；场上数量无限、可重叠
- **单个陷阱最多影响一人**（范围内取最近）；触发后销毁；可连锁叠次数
- 非杀手踩中：本局第 1/2/3+ 次 → 5/15/25 秒控制
- 死亡不清除陷阱；对局开始/结束清场
- 刷新概率：`enableChance=10000`（万分之，100%）

### 安德森员工（中立独立胜）

- EggRole 彩蛋池；`enableChance=10000`；另有人数门槛（`NATURAL_SPAWN_MIN_PLAYERS`）
- 结算见 `AndersonEmployeeWinHandler`：仅自己存活或 TIME 且无更高优先级存活胜者 → `customWinnerWin`
- 员工存活时挡 `KILLERS` / `PASSENGERS`
- 文案中的「仅剩安德森单位 / 单位同胜」与代码仍有落差时，**以代码为准**，改设计需先明确再改 Handler

### 最后的希望（中立）

- 希望/救赎时刻内杀光其他人 → 独立胜；结算文 `game.win.star.last_hope`
- 存活时 `LastHopeWinBlockHandler` 拦截他人胜利；仅 `last_hope` 自定义胜可 `stopGame`

## 按键与 UI

- 优先复用已有按键；不要动态注册按键常量
- 避免与现有模组 / 原版冲突；冷门功能用冷门键（如小键盘）
- UI 可不绑键，可用客户端命令；注册参考主仓 `SREClientCommand.java`，本仓客户端命令在 `QihaiClientCommands`

## Mixin / 修改边界

- 尽量用 API 与 Event，少改 SRE / Habitrain 源码
- 实在需要 mixin 时：范围尽量小，并告知用户自行鉴定
- **不要随意修改别人的代码 / 现有无关内容**

## 网络 payload（按域归类）

| 域 | 方向倾向 | 代表 |
|----|----------|------|
| 管理面板 / 假人 | C2S + S2C | `AdminPanel*Payload`、`AdminPanelDummy*` |
| 安德森 / 猎鹰 | 多为 S2C | `AndersonLurkingDisguiseSyncS2C`、`Falcon*Scan*`、`FalconRemoteLinkRespondC2S` |
| 最后的希望 | S2C / C2S | `LastHopeCountdown/Arrive/Redemption`、`DawnRayShoot`、`LightEndStayShoot` |
| 枪械 | C2S / S2C | `SemiAutoPistol*`、`MechanicalRifle*`、`SemiAutoRifle*`、`WeaponHealthSyncS2C` |
| 训练场 | S2C | `TrainingGroundEditSyncS2C` |

新 payload：Fabric `CustomPacketPayload` + `StreamCodec`；在 `QihaiMod` / 客户端侧成对注册。

## 相关路径

| 路径 | 说明 |
|------|------|
| 本项目（可改） | `daima/qihai` |
| SRE 主仓 | `daima/`（`io.wifi.starrailexpress` 等，默认少动） |
| Habitrain Core 参照 | `daima/StarRail-Express-Further-modifications`（默认仅参照） |
| 抽奖补齐参照 | `daima/More-miscellaneous-modifications-for-the-Train`（默认仅参照） |

## Agent 行为摘要

1. 先读 `ai_doc.md` / `CLAUDE.md` / 相关 `docs`，再写代码  
2. RoleData 优先，CCA 慎用；语言先 `zh_cn`  
3. 不擅自 bump 版本号；发布 jar 去 depends  
4. 不发明未要求的机制；胜负/刷新以现有 Handler 与用户最新说明为准  
5. 用户未要求则不 `git commit` / 不改无关文件  
