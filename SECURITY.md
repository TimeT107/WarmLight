# 安全说明

## 报告问题

请通过 GitHub 仓库的 Issues 或 Security Advisories 私下报告安全问题，不要在公开 Issue 中贴出可直接利用的细节、密钥或用户数据。

报告时请尽量提供：

- 受影响版本或 commit
- Android 版本与设备型号
- 复现步骤
- 影响范围（例如是否可被局域网内其他设备触发）

## 支持范围

仅对最新 Release 与 `main` 分支提供安全修复。旧版本、第三方修改版不在支持范围内。

## 已知边界

- 内置 Sunshine / Tailscale 安装包为官方未修改版本；其安全问题请同时关注上游发布说明。
- Tailscale 预编译库 `tailscale/libs/libtailscale.aar` 需要随上游更新。
- 文件传输默认面向可信局域网，请勿直接暴露到公网。
- 本项目不包含签名密钥，发布者需自行保管签名材料。
