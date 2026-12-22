# GBK / UTF-8 乱码转换器

把中文转成 GBK/UTF-8 乱码，也能把乱码还原回中文的 Android 小工具，带悬浮窗。

## 功能

- 自动 / 乱码 / 还原：自动判断输入是正常中文还是乱码并转换
- 无损模式、深度模式（双层转换）、风格切换（经典 GBK / 拉丁 ISO-8859-1）
- 悬浮窗：液态玻璃面板，可拖动，长按输入框粘贴、长按输出框复制
- 双风格界面：iOS 液态玻璃（Glasmio）/ Material 3，设置里切换
- 状态行显示无法还原的字符数

## 免责声明

本软件完全由 AI 制作。本软件免费提供，按「现状」交付，不作任何明示或默示担保。乱码转换可能造成个别字符丢失或无法还原，重要内容请自行备份。因使用本软件产生的任何损失或纠纷，由使用者自行承担，开发者不承担责任。请勿将本软件用于违法违规用途。

## 隐私说明

全部本地运行，不联网、不收集、不上传任何数据，输入内容只在你的手机里处理。App 只申请悬浮窗权限（SYSTEM_ALERT_WINDOW），没有网络权限。

## 构建

需要 JDK 21、Gradle 9.6.0、Android SDK（platforms;android-37.2）。

```bash
gradle assembleRelease
```

产物在 `app/build/outputs/apk/release/`。也可以直接用仓库的 GitHub Actions 构建（push 或手动触发，APK 在 artifact 里）。

要求 Android 12（API 31）以上，arm64。

## 作者

- AMXDD
- 奶蛙（Muse）

## 致谢

- [Glasmio](https://github.com/NEORUAA/Glasmio)（Apache-2.0）：液态玻璃 UI
- Jetpack Compose / Material 3

## 协议

MIT + NO CLAUDE（MITNC-1.0），见 [LICENSE](LICENSE)。
