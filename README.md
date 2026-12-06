# WarmLight

WarmLight 是一个基于 [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) 的安卓串流客户端，适配 Sunshine / NVIDIA GameStream 主机。相比官方 Moonlight，界面使用 Material 3 Expressive（MD3E）重做，并加入了虚拟手柄布局、鼠标模式、陀螺仪控制、内置 Tailscale、本地增强等改动。

> **非官方项目**：与 Moonlight、Sunshine、NVIDIA、Tailscale 官方团队均无关联，也未获得其背书。

## 功能

- Material 3 Expressive 界面：首页、设置、关于、引导、连接中弹层统一 MD3E 风格
- 虚拟手柄：多布局、布局命名、每元素样式、按键/摇杆/WASD/方向键、同功能多键去重
- 鼠标模式：竖屏、隐藏串流画面、陀螺仪鼠标、触控板、可调快捷键网格与区域布局
- 内置 Tailscale：首页左上角开关，支持用 Tailscale 地址发现和连接电脑
- 本地增强：实验性超分/补帧（GL 后处理，可自动回退）
- Windows 触摸模式：点按、拖动、长按右键、三指手势
- 文件传输：内置 WarmLightPC.exe 电脑端助手，支持 HTTP/SMB
- 内置电脑端安装包：Sunshine Windows 安装包、Tailscale Windows 安装包，可在首页长按菜单、引导页、关于页分享

## 构建

环境要求：

- JDK 17 或 21（通过 `JAVA_HOME` 指定，仓库不再硬编码本机路径）
- Android SDK Platform 37（含 Build-Tools 36）
- Android NDK `29.0.14206865`
- Windows / macOS / Linux 均可构建

```bash
./gradlew :app:assembleNonRootDebug
```

Release：

```bash
./gradlew :app:assembleNonRootRelease :app:assembleRootRelease
```

`nonRoot` 适用于 Android 8.0+；`root` 变体仅用于旧设备（maxSdk 26）。Release APK 需要自行用 `apksigner` 或 Android Studio 签名，仓库不包含签名文件。

## 包名

- Release（nonRoot）：`io.github.warmytee.warmlight`
- Debug：`io.github.warmytee.warmlight.debug`
- Root：`io.github.warmytee.warmlight.root`

首次发布前如需改动包名，请一次性改好，之后修改会导致无法覆盖升级。

## 目录说明

- `app/`：Android 应用（Kotlin + Java + JNI）
- `tailscale/`：内置 Tailscale Android 模块（基于 tailscale-android 修改，BSD-3-Clause，见 `tailscale/LICENSE` 与 `tailscale/NOTICE.md`）
- `app/src/main/jni/moonlight-core/`：moonlight-common-c、OpenSSL、Opus 等原生依赖
- `app/src/main/assets/pc/`：内置的电脑端安装包（Sunshine MSI、Tailscale 安装包、WarmLightPC.exe）
- `THIRD_PARTY_NOTICES.md`：第三方组件、版本、许可证与源码地址
- `licenses/`：Apache-2.0、Opus BSD-3 等许可证全文

## 许可证

WarmLight 以 **GPL-3.0** 发布，见 [LICENSE.txt](LICENSE.txt)。发布 APK 时必须同时提供对应版本的完整源码。

第三方组件与内置安装包的许可信息见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。其中：

- Sunshine 为 GPL-3.0，内置的是官方未修改安装包
- Tailscale Android / Windows 客户端为 BSD-3-Clause，保留版权与许可声明
- OpenSSL 为 Apache-2.0，Opus 为 BSD-3-Clause

## 隐私

- 内置 Tailscale 会创建系统 VPN，用于访问你自己的 Tailscale 网络。流量经 Tailscale 端到端加密，不经过本项目作者。
- 串流数据只在手机与你自己的电脑之间传输。
- 文件传输在局域网内通过 HTTP/SMB 直连电脑，不经过第三方服务器。
- 更详细说明见 [PRIVACY.md](PRIVACY.md)。

## 安全

发现问题请通过 GitHub Issues 或仓库中的安全联系方式反馈，不要公开可利用细节。见 [SECURITY.md](SECURITY.md)。

## 致谢

- [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) 与 [moonlight-common-c](https://github.com/moonlight-stream/moonlight-common-c)
- [Sunshine](https://github.com/LizardByte/Sunshine)
- [Tailscale](https://tailscale.com/)
- Jetpack Compose、Material 3、Kotlin 以及所有依赖项目的维护者

---

WarmLight is an unofficial Moonlight Android fork with an MD3E interface, virtual controller layouts, gyro mouse mode, built-in Tailscale, and experimental local enhancement. Licensed under GPL-3.0. Not affiliated with Moonlight, Sunshine, or Tailscale.
