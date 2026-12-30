# Audio Fix

[English](README.md)

面向 Minecraft 1.7.10 Forge 的轻量级客户端音频修复 Mod。它保护 SoundManager 异步初始化过程，延迟处理重叠的资源重载，避免重复创建 OpenAL Context。

## 支持环境
Minecraft 1.7.10、Forge 10.13.4.1614、Java 8。已在 Windows Zulu 8u514 上测试。GTNH 和其他整合包尚未验证。

## 安装与使用
从 [Beta 发布页](https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/releases/tag/v0.1.0-beta) 下载 JAR。将 `audiofix-1.7.10-0.1.0-beta.jar` 放入 Minecraft 1.7.10 Forge 实例的 `mods` 文件夹，正常启动客户端即可。无需测试 Mod、Java Agent 或配置。请先移除旧版 Audio Fix / Legacy Audio Fix。

## 已知限制
本项目针对特定初始化竞争。其他 OpenAL、驱动和 Native 故障仍可能发生。尚未完全排除 Native 资源泄漏。此前 Windows 蓝屏的原因仍未确定。其他音频 Coremod 的兼容性尚未验证。

## 构建

使用 Java 8 JDK 和附带的 Gradle 8.7 Wrapper。依赖通过 Minecraft Forge Maven、Minecraft Libraries 和 Maven Central 解析。

Windows 下运行 `gradlew.bat clean test jar`，Unix 下运行 `./gradlew clean test jar`。公开测试包含 27 项。完整 35 项测试需按 [TEST-FIXTURES.md](TEST-FIXTURES.md) 准备合法取得的独立测试文件，再运行 `gradlew.bat fullRegression -PaudioFixFixtureRoot=<目录>`。文件缺失或哈希不符时完整回归任务会失败。源码和 JAR 不包含 Minecraft 类或打包的依赖。

## Bug 根因调查与验证证据

[技术调查报告](docs/BUG-INVESTIGATION.zh-CN.md) · [公开证据索引](docs/evidence/EVIDENCE-INDEX.md) · [实现说明](TECHNICAL.md)

## 许可证

Audio Fix 使用 [MIT 许可证](LICENSE)。第三方依赖保留各自的许可证。

## 问题反馈
请在 https://github.com/WingMoval/Minecraft-1.7.10-forge-Audio-Fix/issues 提交版本、Mod 列表和相关日志。分享前请移除个人信息。
