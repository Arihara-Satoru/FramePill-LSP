<div align="center">

# 帧忆 · FramePill LSP

**看帧率，轻点一下，留下刚才的十秒。**

[**下载最新版 APK ↓**](https://github.com/Arihara-Satoru/FramePill-LSP/releases/latest)　·　[v0.3 APK](https://github.com/Arihara-Satoru/FramePill-LSP/releases/download/v0.3/FramePill-LSP-v0.3.apk)　·　[版本历史](https://github.com/Arihara-Satoru/FramePill-LSP/releases)

Android 10+　 /　 LSPosed · Vector　 /　 H.264 · MP4

</div>

帧忆在你勾选的应用里显示一个可拖动的帧率胶囊。打开应用就开始循环缓存画面，无需开启整屏共享。精彩操作已经结束也没关系，轻点胶囊就能保存点击前的片段。

## 功能一览

| 功能 | 使用方式 |
| --- | --- |
| 实时帧率 | 胶囊显示当前窗口的估算 FPS。拖动它，避开游戏按键和小地图。 |
| 即时回放 | 轻点一次，保存最近约 10 秒的无声 MP4。只有点击后才写入文件。 |
| 保存反馈 | 胶囊从「保存中」变为「✓ 已保存」。保存期间重复点击不会生成多份视频。 |
| 按应用启用 | 在模块管理器里选择作用域。应用退到后台或切换窗口时会清空缓存。 |

## 安装与首次回放

> **准备工作**　手机需要已启用的 LSPosed 或 Vector 框架。模块没有桌面图标。

1. 打开[最新版下载页](https://github.com/Arihara-Satoru/FramePill-LSP/releases/latest)，在 **Assets** 中选择以 `.apk` 结尾的文件并安装。
2. 进入管理器的 **模块 → 帧忆 LSP**，打开模块开关。
3. 在**作用域**中只勾选需要回放的应用。请勿勾选系统框架或系统界面。
4. 完全退出目标应用并重新打开。看到帧率胶囊后，先让画面运行约 10 秒，再轻点一次。
5. 看到「✓ 已保存」后，打开相册或在文件管理器中进入 `Movies/FramePill/` 查看视频。

## 常见问题

<details>
<summary><strong>打开游戏后没有胶囊怎么办？</strong></summary>

先确认模块已启用，且作用域勾选了当前游戏。保存游戏进度后，彻底结束游戏进程再打开。启动阶段可能需要等待几秒，模块会在画面准备好后开始采集。受保护的窗口会被跳过。

</details>

<details>
<summary><strong>为什么胶囊显示 120 FPS，视频只有 30 FPS？</strong></summary>

胶囊根据应用提交的帧数估算帧率，录制视频则以最高 30 FPS 编码。若无法读取帧数，胶囊显示「— FPS」。录制失败时仍可查看帧率。

</details>

<details>
<summary><strong>为什么片段时长有差异，或者缺少部分游戏界面？</strong></summary>

缓存未满时只能保存已有画面。为保证视频能从关键帧开始播放，缓存充足时片段可能略长于 10 秒。游戏优先采集最大的可见 SurfaceView，独立图层中的界面元素可能不会入镜。当前版本不录制声音。

</details>

## 兼容性与构建

v0.3 在小米 13（Android 17、Vector 2.2）上验证过胶囊显示、帧率读取和视频编码启动。其他设备和游戏的表现可能不同。

<details>
<summary><strong>在 Windows 上构建并运行自检</strong></summary>

准备 PowerShell 7.4+、JDK 17 和 Android SDK。将 `ANDROID_HOME` 指向已安装 Android 35 平台与 Build Tools 36.0.0 的 SDK 目录，在仓库根目录运行

```powershell
pwsh -File ./build.ps1
```

脚本会下载并校验 Xposed API 82，运行帧率与缓存自检，生成并验签 `FramePill-LSP.apk`。

首次构建会生成本地测试密钥 `build/test.jks`。自行构建的 APK 与发布版签名不同，无法直接覆盖安装。请妥善备份自己的密钥，切勿将私钥提交到 Git。

</details>

## 自动发布

向 GitHub 推送新的版本标签（如 `v0.4` 或 `v0.4.1`）后，[FramePill APK](https://github.com/Arihara-Satoru/FramePill-LSP/actions/workflows/release.yml) 会编译、自检、签名、核对 v0.3 签名证书，并将 `FramePill-LSP.apk` 附到对应的 GitHub Release。

每段版本号取 0–999，无前导零。按递增顺序发布，省略补丁号等同于补丁号 0。构建时自动设置 `versionName` 和 `versionCode`（主版本 × 1,000,000 + 次版本 × 1,000 + 补丁号），无需手动修改清单。

手动选择 **Run workflow** 只执行构建和签名验证，不发布。签名依赖仓库密钥 `FRAMEPILL_KEYSTORE_BASE64`，缺失或证书不符时构建会失败。
