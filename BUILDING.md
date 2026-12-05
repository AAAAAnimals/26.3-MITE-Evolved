# 源码与构建说明

## 源码范围

本仓库是 26.3-MITE-Evolved 0.1.0 玩家版本的公开源码快照，包含 `src/main` 和 `src/client`。源码由对应成品的移植工程及已校验的玩家源码覆盖层导出；保留正常玩法，去除开发专用探针、诊断入口、测试命令和测试场景。未包含游戏运行目录、存档、账号、缓存、原始 MITE JAR 或反编译参考目录。

作者和许可元数据已更新为 Animal 和 `LicenseRef-Animal-Noncommercial`，原来的占位作者及不符合实际情况的纯净室声明已在发布副本中替换。

## 环境

- 64 位 JDK 25。
- Gradle Wrapper：9.7.1。
- Fabric Loom：1.18.3。
- Minecraft Java：26.3。
- Fabric Loader：0.19.5。
- Fabric API：0.161.0+26.3。

首次构建需要联网获取 Gradle、Minecraft 开发依赖和 Fabric 依赖。Wrapper 保留原有下载地址和依赖版本。

在 Windows PowerShell 中进入仓库根目录后，构建命令为：

```powershell
.\gradlew.bat --no-daemon --max-workers=2 -Dorg.gradle.parallel=false build
```

Linux 或 macOS：

```sh
sh ./gradlew --no-daemon --max-workers=2 -Dorg.gradle.parallel=false build
```

默认构建文件名为 `build/libs/mite-0.1.0.jar`，对外发布名为 `26.3-MITE-Evolved.jar`。构建及分发前仍需确认原作和第三方内容的相关权利，本文件不授予第三方内容的使用或再分发权。

## 验证边界

公开目录的 Gradle 配置已整理为独立工程配置，不引用维护者电脑上的私有路径、内部测试工具或归档门禁。内部正式工程的构建入口、基线和检查未被本次导出修改；公开配置不能作为绕过正式工程检查的入口。

**本次没有在该公开源码目录执行构建或启动游戏，因此不声称已经验证全新环境构建成功，也不保证从源码生成的 JAR 与 Release 成品逐字节相同。**

本次发布副本来自已完成基线、净包静态检查和离线加载检查的玩家成品，随后仅调整作者、许可、描述及随包声明；玩法类、游戏资源和 Mixin 注册与输入成品逐字节一致。本次发布副本也已通过 3 项候选专用 Fabric JUnit 离线加载检查；未进行游戏启动或实机玩法验证。详细范围见 [RELEASE_NOTES.md](RELEASE_NOTES.md)。
