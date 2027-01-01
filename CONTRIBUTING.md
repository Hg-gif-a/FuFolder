# Contributing

感谢你愿意改进 FuFolder。

## 开发环境

- JDK 17+
- Android SDK：platform `android-34` 和任意稳定版 Build-Tools
- 可用的 ColorOS 16 设备 + LSPosed（用于真机测试）

构建：

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./build.sh
```

构建产物为 `build/FuFolder.apk`。Xposed API 已放在 `libs/api-82.jar`，无需额外下载。

## 提交改动

1. 从 `main` 创建分支。
2. 保持改动聚焦，不要提交构建产物、密钥、系统 APK 或反编译的完整系统源码。
3. 本地构建通过后，在 ColorOS 桌面上至少验证一次目标分类；涉及 Hook 的改动要
   确认关闭状态和动画状态都能正常工作。
4. 提交 Pull Request，说明设备、ColorOS / 桌面版本、改动点和验证步骤。

提交贡献即表示同意按本项目的 GPL-3.0 许可证发布该贡献。

## 代码约定

- 模块主体是 Java，尽量不引入新的第三方依赖。
- Hook 私有类 / 方法时必须做存在性判断和异常捕获，避免影响桌面正常启动。
- 读取配置和加载图片时注意缓存，不要在每帧绘制中做重 IO。
- 不要硬编码个人设备路径；构建工具路径通过环境变量或标准 SDK 目录读取。
- 调试日志统一使用 `FolderStyle:` 前缀，便于在 LSPosed 日志中筛选。

## 报告问题

请使用 GitHub Issues 的 Bug 模板，附上设备型号、ColorOS 版本、桌面 APK 版本、
复现步骤和过滤后的 LSPosed 日志。提交前请移除位置、账号和壁纸等个人信息。
