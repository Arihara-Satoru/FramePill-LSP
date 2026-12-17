# 帧忆 LSP

在 LSPosed 或 Vector 中启用模块，勾选目标应用后完全重启该应用。不要勾选系统框架。拖动胶囊调整位置，轻点将最近约 10 秒的无声视频保存到 Movies/FramePill。切换窗口或应用进入后台时会清空缓存。

游戏优先采集最大的可见 SurfaceView，分层绘制的界面可能不会全部入镜。帧率按应用提交的帧数估算。模块跳过受保护的窗口。

## 构建与自检

Windows 下使用 PowerShell 7.4+、JDK 17 和 Android SDK。将 ANDROID_HOME 指向含 Android 35 平台和 Build Tools 36.0.0 的 SDK 目录。

运行 `pwsh -File ./build.ps1`。脚本下载并校验 Xposed API 82，执行帧率和缓存自检，生成并验签 FramePill-LSP.apk。

首次构建会在 build/test.jks 生成本地测试密钥。覆盖安装需沿用原签名，请在构建前放好原密钥并单独备份。不要将密钥提交到 Git。
