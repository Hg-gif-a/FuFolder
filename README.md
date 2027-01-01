<p align="center">
  <img src="app/src/main/res/drawable-xxxhdpi/ic_launcher.png" width="96" alt="FuFolder icon">
</p>

<h1 align="center">FuFolder</h1>

<p align="center">ColorOS / OnePlus 桌面背景自定义 LSPosed 模块</p>

**English** · FuFolder is an LSPosed module that customizes the background of folders,
app cards, home-screen widgets and the bottom dock on ColorOS 16
(`com.android.launcher`), without modifying the system APK. It supports solid colors,
gradients, cropped images, nine-patch images, opacity, rounded corners, strokes and
padding. Root and LSPosed are required. Tested on OnePlus 12 / ColorOS 16.4.5.

---

## 简介

FuFolder（原 FolderStyle）是一个面向 ColorOS 16 系统桌面的 LSPosed 模块。它通过 Hook
桌面进程，把文件夹、应用卡片、小组件和底部 Dock 栏的背景替换成你自己设置的颜色、渐变、
图片或点九图，不需要修改系统 APK。

> 需要已 root 的设备（Magisk / KernelSU / APatch）和 LSPosed / 兼容框架。
> 模块只作用于系统桌面进程，不修改其他应用；不申请网络权限。

## 功能

- **小文件夹**：替换桌面关闭状态的小文件夹背景。
- **大文件夹**：支持九宫格、四宫格、突出首应用三种排版，以及 3×1 / 1×3 长条和
  “其他/兜底”分类。对应系统中的 2×1 / 1×2 格文件夹。
- **应用卡片**：替换 `LauncherCardView` / `USCardContainerView` 的底板以及卡片内部
  面积较大的纯色、渐变、圆角背景。
- **桌面小组件（实验性）**：替换 `LauncherAppWidgetHostView` 的底层背景；小组件内容
  透明时可见，内容不透明时会被盖住。
- **底部 Dock 栏**：替换 ColorOS 16 `OplusHotseat` 底部 Dock 栏的背景；需要桌面本身
  存在底部 Dock 栏。Dock 的显隐透明度动画会继续作用在自定义背景上。
- **自定义**：纯色、双色渐变（角度可调）、图片（裁剪 / 拉伸 / 适应）、Android
  **点九图（.9.png）**、不透明度、圆角、描边颜色与宽度、内边距。
- **预设**：跟随系统、纯白、半透明白、磨砂白、深色、完全透明、玻璃描边、多种渐变等。
- **完整替换**：只要不是“跟随系统”，自定义背景会替换系统原背景（包括系统模糊 /
  半透明底色），不再垫在自定义背景下面；选“完全透明”时只透出壁纸。
- 每个分类独立配置，可把当前样式一键复制到全部大文件夹分类。修改自动保存，并通过
  ContentProvider 通知桌面立即刷新。

## 安装

1. 从 GitHub **Releases** 下载 `FuFolder-*.apk`。
2. 安装到设备。
3. 打开 LSPosed 管理器，启用模块 **FuFolder**。
4. 作用域勾选 **系统桌面 / OplusLauncher**（包名 `com.android.launcher`）。
5. 重启系统桌面（模块 App 右上角有“重启桌面”菜单，也可以手动重启手机）。
6. 打开桌面，选择分类并设置样式。

## 使用说明

### 分类

模块设置页从上到下提供：

- 小文件夹
- 大文件夹 · 九宫格
- 大文件夹 · 四宫格
- 大文件夹 · 突出首应用
- 大文件夹 · 3×1 长条
- 大文件夹 · 1×3 长条
- 大文件夹 · 其他/兜底
- 应用卡片
- 底部 Dock 栏
- 桌面小组件（实验性）

“跟随系统”会恢复对应目标原本的外观；其他背景方式都会完整替换系统背景。

### 点九图

在“自定义图片”下选择 `.9.png`：

- 文件名以 `.9.png` 结尾时会自动勾选“使用安卓点九图（.9.png）”，也可以手动勾选。
- 支持带 1px 黑边标记的源 `.9.png`，也支持 APK 编译后的 `.9.png`（`npTc` 块）。
- 点九图按固定角 + 可拉伸区域绘制，图片缩放选项对它不生效。

### 底部 Dock 栏

在分类里选择 **底部 Dock 栏** 后设置背景：

- 非“跟随系统”时，会完整替换系统 Dock 栏背景（含系统模糊 / 半透明底色）。
- 选“完全透明”时 Dock 栏只透出壁纸。
- 针对 ColorOS 16 的 `OplusHotseat`，替换的是 `mShortcutsAndWidgets` 的背景。
- 如果系统桌面当前没有显示底部 Dock 栏，需要先用相应方式（例如设备上的 Oshin 解锁）
  让 Dock 栏显示出来；本模块不提供解锁功能。

## 兼容性

- 目标环境：OnePlus 12 / ColorOS 16.4.5 / Android 16 / 系统桌面
  `com.android.launcher`。
- 模块通过 Hook ColorOS 桌面私有类和字段实现，系统桌面更新后类名或方法可能变化。
- 应用卡片和小组件只能修改其底层背景；应用自己用 `onDraw` 或图片绘制的图案不会被替换。
- 模块不修改系统 APK；使用 root / LSPosed 有风险，请先了解如何恢复和备份。

更详细的 Hook 点和兼容性记录见 [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md)。

## 构建

依赖：

- JDK 17+
- Android SDK：platform `android-34` 和 Build-Tools
- 仓库内已提供 Xposed API 82（`libs/api-82.jar`）

```bash
export ANDROID_HOME="$HOME/Android/Sdk"   # 或设置 ANDROID_SDK_ROOT
# 如尚未安装 platform / build-tools：
# sdkmanager "platforms;android-34" "build-tools;36.0.0"
./build.sh
```

产物为 `build/FuFolder.apk`。构建脚本会：

- 优先使用 `ANDROID_HOME` 下最新的稳定版 Build-Tools；
- 从 `AndroidManifest.xml` 读取版本号和版本名；
- 缺少调试签名密钥时自动生成 `~/.android/debug.keystore`；
- 输出调试签名的 APK，适合本地测试。

可用环境变量覆盖 SDK 路径和工具：`ANDROID_JAR`、`BUILD_TOOLS_DIR`、`AAPT2`、`D8_JAR`、
`APKSIGNER`、`KEYSTORE`。GitHub Actions 也会自动构建并上传 APK 产物。

## 项目结构

```
app/src/main/java/com/dsh/folderstyle/
  ModuleEntry.java          LSPosed 入口
  FolderHooks.java          文件夹背景 Hook
  CardHooks.java            应用卡片 Hook
  DockHooks.java            底部 Dock 栏 Hook
  StyleRenderer.java        颜色 / 渐变 / 图片 / 点九图绘制
  NinePatchRegistry.java    点九图解析与缓存
  DockBackgroundDrawable.java Dock 背景包装 Drawable
  PreviewView.java          应用内预览
  MainActivity.java         设置界面
build.sh                    构建脚本
libs/api-82.jar             Xposed API（Apache-2.0）
docs/COMPATIBILITY.md       兼容性与 Hook 点记录
```

## 反馈问题

请优先使用 GitHub Issues，并在提交时附上：

- 设备型号、Android 版本、ColorOS 版本
- 系统桌面 APK 版本（例如 16.4.5）
- LSPosed 版本、模块版本
- 复现步骤、期望结果和实际结果
- LSPosed 日志中包含 `FolderStyle` 的部分（请先移除个人信息）

反馈模板见 [.github/ISSUE_TEMPLATE](.github/ISSUE_TEMPLATE)。参与开发请阅读
[CONTRIBUTING.md](CONTRIBUTING.md)。

## 更新记录

版本历史和详细改动见 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

本项目基于 **GNU General Public License v3.0** 开源，详见 [LICENSE](LICENSE)。

Copyright (C) 2027 FuFolder contributors.

- Xposed API 82 的许可证为 Apache License 2.0，见
  [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) 和
  [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。
- 本项目与 OnePlus、OPPO、ColorOS、LSPosed 官方无关联。
