# 隐私说明

WarmLight 不包含广告、统计 SDK 或用户账号系统。

## 收集与使用

- 应用不向作者或第三方服务器上传个人信息。
- 电脑列表、配对信息、设置、虚拟手柄布局均保存在本机。
- 串流数据在手机与你自己的电脑之间直接传输。

## 权限用途

| 权限 | 用途 |
| --- | --- |
| INTERNET / 网络状态 | 局域网发现、串流、文件传输、Tailscale |
| VPN（Tailscale 创建） | 内置 Tailscale 组网，访问你自己的 Tailscale 设备 |
| 存储（旧版 Android） | 保存下载的文件 |
| 摄像头/麦克风（如启用） | 由串流设置决定，用于对应功能 |
| 前台服务 | 保持串流、文件传输和 Tailscale 连接 |

## 内置 Tailscale

启用内置 Tailscale 后，应用会创建系统 VPN。你的网络流量按 Tailscale 的策略加密并转发到你的 Tailscale 网络；本项目作者无法访问这些流量。Tailscale 的隐私政策见 https://tailscale.com/privacy-policy。

## 文件传输

HTTP/SMB 文件传输直接连接你局域网内的电脑，不经过第三方服务器。下载的文件保存在手机本地。

## 日志

调试日志仅保存在本机，除非你主动导出或分享。
