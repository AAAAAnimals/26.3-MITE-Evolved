# 26.3-MITE-Evolved

**移植与维护：Animal** · Minecraft Java 26.3 · Fabric · 模组版本 0.1.0

> 源码状态：`main` 已包含截至 2026-12-14 的公开源码更新（性能优化与本体修复）。Releases 中现有的最新附件仍是此前的 `v0.1.0-links.1` 成品；源码更新明细见 [SOURCE_UPDATES.md](SOURCE_UPDATES.md)。

## 非官方移植声明

本项目由 Animal 基于个人兴趣制作，旨在将 Minecraft 1.6.4 时期 MITE 的玩法移植至 Minecraft 26.3。

本项目并非 MITE 原作者发布或认可的官方版本，与原作者不存在隶属或合作关系。目前未取得原作者对本移植项目及相关原作内容再分发的明确授权。

原 MITE 的名称、原始代码、贴图、音效及其他原作内容，其相关权利仍归原权利人所有。本项目不主张拥有这些内容的权利。

Animal 的贡献包括现代版本适配、新增实现、兼容修复及维护工作。对于 Animal 拥有权利的原创部分，其使用与分发权限以本仓库的 [LICENSE](LICENSE) 为准；这些条款不适用于原 MITE 或其他第三方内容。

本项目出于个人兴趣维护，免费提供，不代表 Mojang、Microsoft 或 MITE 原作者的立场。

原作来源、第三方内容及其权利状态见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。相关权利人可通过本仓库的 Issues 联系 Animal 处理权利问题；请勿在公开 Issues 中提交个人敏感资料。

上述声明不代替原权利人的授权，公开源码或免费提供成品也不表示已取得原作内容的再分发许可。

## 禁止出售、兜售与收费捆绑分发

**在 Animal 有权许可的贡献范围内，未经 Animal 另行明确书面许可，禁止出售、转售、兜售本模组及其修改版本，也禁止将其作为收费整合包、付费下载、付费会员资源或其他收费分发内容的一部分。不得以“整理费”“打包费”“下载费”等名义变相收取获取本模组的费用。**

完整条款及适用边界见 [LICENSE](LICENSE)。本项目采用自定义非商业分发许可，公开源码不等于采用 MIT、GPL 或其他开放源代码许可证。

## 下载与运行

成品见本仓库的 **Releases**：

- `26.3-MITE-Evolved.jar`：供已有 Fabric 实例的玩家安装。
- `26.3-MITE-Evolved.rar`：包含预配置版本、依赖、启动器及启动说明的完整玩家包。

需要 Minecraft Java 26.3、64 位 Java 25、Fabric Loader 0.19.5 或兼容版本，以及对应的 Fabric API。完整玩家包保留 Fabric API 0.161.0+26.3。

独立安装时，将 JAR 放入对应实例的 `mods` 目录，并确认同一实例仅有一个 MITE 本体。使用完整包时，将其解压到新的可写目录，按包内 `README.txt` 操作。首次启动需要联网下载原版游戏与资源，并使用合法拥有 Minecraft Java 的账号。

更换模组前请备份存档。不要直接覆盖其他整合包或已有存档目录。

## 源码与验证范围

本仓库的 `main` 提供截至 2026-12-14 的公开移植源码快照：在 `v0.1.0-links.1` 对应公开源码的基础上，同步了 12 月 13 日的性能优化、12 月 14 日的本体修复与药水残留修复。开发调试探针、测试入口及工作区运行资料不包含在公开材料中。更新明细见 [SOURCE_UPDATES.md](SOURCE_UPDATES.md)，构建说明见 [BUILDING.md](BUILDING.md)。

现有 `v0.1.0-links.1` Release 的成品仍是 12 月 5 日发布副本；本次只更新 `main` 源码，没有创建新标签或替换 Release 附件。既有成品的作者、许可和验证边界见 [RELEASE_NOTES.md](RELEASE_NOTES.md)。

离线检查不等同于实机玩法验证。本次 GitHub 源码更新未在公开源码目录重新构建，也未启动游戏；原维护流程的验证记录见 [SOURCE_UPDATES.md](SOURCE_UPDATES.md)。

## 模组菜单链接

本次链接修订副本已在 JAR 元数据中加入以下入口，可供 Mod Menu 识别：

- 源码：https://github.com/AAAAAnimals/26.3-MITE-Evolved
- 网站：https://github.com/AAAAAnimals/26.3-MITE-Evolved
- 问题反馈：https://github.com/AAAAAnimals/26.3-MITE-Evolved/issues
