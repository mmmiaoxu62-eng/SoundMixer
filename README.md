# 音衡（SoundMixer）

面向通用 Android 手机（Android 10 – Android 16）的 **免 Root 各应用独立音量合成器**，基于 **[Shizuku](https://shizuku.rikka.app/)** 特权直连引擎实现，采用 Material 3 动态取色与超低后台内存设计。

> 仓库地址：[https://github.com/mmmiaoxu62-eng/SoundMixer](https://github.com/mmmiaoxu62-eng/SoundMixer) · 安装包下载：[GitHub Releases](https://github.com/mmmiaoxu62-eng/SoundMixer/releases/latest)

---

## 核心功能（v2.3）

- **旗舰级 Material 3 主界面（底部三栏 + 顶栏极简状态胶囊 + 统一 `20dp / 12dp` 圆角）**
  - **Shizuku 就绪自动收起**：连接正常时收成顶栏绿色小胶囊（`● 已就绪`），释放顶部空间；支持 **主界面深浅色与纯黑 OLED 模式**、Tab 淡入过渡与列表补间让位动画。
  - **全界面厚胶囊横向音量推杆**：混音台、系统总音量与应用库均采用厚胶囊滑条，支持自动提取应用图标主色与四分位刻度震动。
  - **Tab 1「混音台」**：
    - 顶部极简 **「悬浮混音栏」一键开关 + 后台电池策略自检**：进入软件自动检测并静默拉活无障碍服务，同时检测电池优化白名单防止后台被杀导致音量键失灵。
    - 可折叠 4 路系统总音量（媒体 / 通话 / 铃声 / 闹钟），与实体音量键实时同步。
    - **一键场景预设**：内置「摸鱼静音」「睡前助眠」「全量恢复」3 套即用模板，并支持一键将当前各应用音量、静音与允许同时发声状态保存为自定义场景。
    - 实时活跃发声应用独立调音（人耳非线性曲线、`-5% / 25% / 50% / 100% / +5%` 快捷档、静音与 `DynamicsProcessing` 原生音频流实验性兜底）。
  - **Tab 2「应用库」**：搜索全部已安装应用（国产 ROM 自动通过 Shizuku `IPackageManager` 兜底拉取），提前预设各应用音量/静音及 **「允许同时发声（禁止抢焦点）」**。
  - **Tab 3「设置」**：
    - 无障碍侧边栏一键开启/拉活、**1:1 可拖动实操预览台**、侧边栏深浅色外观与强调色板、**14 套动态图例滑块画廊**（含全新 **「自定义滑块工坊」**）。
    - **自定义滑块工坊 2.0（DIY + 多方案库）**：
      - **推杆（Thumb）深度自定义**：内置 11 种可动推杆（无 / 3D 旋钮 / 金属推帽 / 胶囊手柄 / 菱形宝石 / 爱心 / 星芒 / 音符 / 软萌猫爪 / 照片圆形头像 / 独立手绘挂件），支持尺寸、配色、发光光晕与按压 Q 弹放大。
      - **5 种填充质感 & 材质开关 + 4 套灵感模板**：纯净渐变 / 动态水波 / 赛博激光 / 分格电平 / 柔光点阵 + 玻璃高光棱边 / 霓虹外发光，并可一键套用「水晶猫爪」「赛博霓虹」「黑金推子」「分格玻璃」。
      - **照片构图增强与手绘画板**：免权限系统相册导入，支持预览框内直接 **单指拖动 + 双指缩放** 居中人物主体、边缘暗角压暗，以及全条平滑笔触手绘叠加。
      - **多方案管理、配方码分享 & 可视化专属滑块**：支持新建、复制、**重命名**与删除多套命名 DIY 方案，支持一键复制/导入隐私安全的 `SM2:` 配方码，切换工坊标签自动保留未保存手绘草稿；在「混音台」或「应用库」中通过 **3 列可视化缩略图网格** 为任意应用绑定专属皮肤或 13 套内置风格。
    - **实时手机轮廓位置预览**（左侧/右侧贴边 + 垂直高度 10%–90%）+ **自动收起时长自定义（`2s / 3s / 4.5s / 6s / 8s`）**。
    - 应用图标自动取色、刻度震动、前台优先模式、从最近任务隐藏（防一键清理误杀）、**GitHub Releases 应用内自动更新**与安全一键重置区。
- **旗舰级透明悬浮侧边栏（13 套风格 + 阻尼物理手感）**
  - **13 套滑块风格**：调音台推子（招牌金属推子帽 + 两侧 dB 刻度）、音衡渐变、液态波浪、iOS 控制中心、原生 Pixel、澎湃 OS、三星 One UI、极细线、点阵胶囊、极简白瓷、冰晶玻璃、律动灯柱、赛博霓虹。
  - **极简「滑块 + 图标」透明悬浮**：移除黑底卡片，贴边轻渐变保障白底页面清晰度；百分比仅在拖动或调节时以等宽滚动数字气泡显现。
  - **物理手感与动画**：支持 **物理音量键长按丝滑连发**（防双发自适应）、按压变宽 6%、0%/100% 边界橡皮筋拉伸回弹、`0/25/50/75/100%` 刻度微震、4 档动态音量图标交叉淡入、按应用图标取主色、多柱体横向滚动边缘渐隐提示、横屏游戏紧凑防遮挡、**侧边栏内一键快捷切换场景**、贴边弹性滑入滑出与 `30ms` 错峰展开。
  - **媒体优先精简逻辑**：未开启「优先调当前应用」时，按音量键仅弹媒体单条，点 `…` 展开全部活跃应用与铃声/闹钟/通话。
- **内置 GitHub Releases 自动更新**
  - 启动静默检测（12 小时节流）+ 设置页手动检测，支持应用内查看更新日志、实时进度下载 APK 并通过 `FileProvider` 一键唤起系统安装器。

---

## 架构概览

- `com.soundmixer.app.shizuku.ShizukuBridge`：Shizuku Direct Binder 直连（`ShizukuBinderWrapper` + `SystemServiceHelper`），直接代理 `IAudioService`、`IAppOpsService`、`IPackageManager` 与 `IPermissionManager`，毫秒级连接且不拉起子进程。
- `com.soundmixer.app.audio.AudioPlaybackReflect`：基于 `HiddenApiBypass` 操控 `PlayerProxy.setVolume()`（含 `IPlayer` 双保险）与 `OP_TAKE_AUDIO_FOCUS`，兼容 Android 10–16。
- `com.soundmixer.app.overlay.VolumeKeyAccessibilityService`：`onKeyEvent` + `VOLUME_CHANGED_ACTION` 双保险监听，透明悬浮窗关闭与主界面切后台时立即释放图标缓存，保持超低常驻内存。
- `com.soundmixer.app.update.GitHubUpdateManager`：零第三方依赖的 GitHub Releases 检查与下载安装器。

---

## 自行编译指南

### 环境要求
- **JDK 17** + **Android SDK Platform 35**（`minSdk 29` / Android 10）
- 手机已安装并激活 **[Shizuku](https://shizuku.rikka.app/)**

### 编译步骤
1. 克隆仓库并在项目根目录执行 `./gradlew assembleRelease`（Windows 中文路径下可直接使用根目录 `build-apk.bat`）。
2. 如需使用自定义正式签名密钥，可在根目录创建本地 `keystore.properties`（已被 `.gitignore` 忽略，不会提交到仓库）：
   ```properties
   storeFile=keystore/soundmixer-release.jks
   storePassword=your_store_password
   keyAlias=soundmixer
   keyPassword=your_key_password
   ```
   若不存在 `keystore.properties`，Gradle 会自动回退为 Debug 签名以便直接本地编译调试。

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
