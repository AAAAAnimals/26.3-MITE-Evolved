# 26.3-MITE-Evolved 0.1.0 — Animal 发布材料

日期：2026-12-05。模组内部 ID 为 `mite`，版本保持 `0.1.0`。

## 本次发布副本的变化

- 移植与维护署名、模组作者元数据统一为 Animal。
- 使用 `LicenseRef-Animal-Noncommercial` 自定义许可；明确禁止出售、转售、兜售及收费捆绑分发 Animal 有权许可的贡献。
- 替换原有占位许可和不符合实际情况的纯净室声明；加入原作、第三方来源及未取得原作明确再分发授权的说明。
- 公开源码为对应玩家净包的干净源码快照；不包含账号、存档、运行日志、测试命令或完整原始 MITE 客户端。

## 验证结果

- 输入为已校验的 E 盘玩家净包；发布副本的全部玩法类、游戏资源及 Mixin 注册均与输入逐字节一致。
- JAR 只修改 `fabric.mod.json` 中的作者、许可、描述以及 `LICENSE_mite`，新增 `THIRD_PARTY_NOTICES.md`。
- 本次发布副本通过 3 项候选专用 Fabric JUnit 离线加载检查，0 失败、0 跳过。
- 完整 RAR5 通过完整性测试、独立列目录和解包逐文件 SHA-256 校验；启动器、依赖及其已有声明保持原字节。
- 公开源码目录未执行全新环境构建；本轮未启动游戏，不标实机通过。

## 成品校验值

| 文件 | SHA-256 |
| --- | --- |
| `26.3-MITE-Evolved.jar` | `9D35A3EF1E58A248550A9B110881408289CECE4407D7581E13EB0F6BE879500D` |
| `26.3-MITE-Evolved.rar` | `E01D21A37EBEA4FE1E963B6D3237811FF4F10680B24B676B4685713FDF5094B8` |

源码 ZIP 的校验值见随附 `SHA256SUMS.txt`。

## 权利状态

README 中的非官方声明和自定义许可不替代原 MITE 或其他第三方权利人的授权。原作明确再分发授权尚未取得；公开材料并不表示这一问题已解决。许可详情见 [LICENSE](LICENSE) 和 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
